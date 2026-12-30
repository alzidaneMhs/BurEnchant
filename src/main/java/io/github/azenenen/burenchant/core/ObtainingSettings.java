package io.github.azenenen.burenchant.core;

import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.definition.Rarity;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.NamespacedKey;

/**
 * The {@code obtaining} section of {@code config.yml}. Chances are in percent.
 *
 * @param enabled       sources that are switched on for the whole server
 * @param lootChances   chances for single loot tables; a key ending in {@code *} covers all that start with it
 * @param rarityWeights how often each rarity is chosen compared to the others
 * @param vanillaRules  whether rarities also decide where the game's own enchantments are found
 * @param vanilla       rarities of the game's own enchantments by full name; all others are common
 */
public record ObtainingSettings(Set<ObtainSource> enabled, double lootChance, Map<String, Double> lootChances,
                                double tradeChance, int minPrice, int maxPrice, double tableChance,
                                Map<Rarity, Integer> rarityWeights, boolean vanillaRules,
                                Map<String, Rarity> vanilla) {

    private static final String CHESTS = "chests/";
    /** Used when the section is missing, as in a file from before it existed. The same as in the included file. */
    private static final Map<String, Double> DEFAULT_LOOT_CHANCES = Map.ofEntries(
            Map.entry("chests/stronghold_library", 30.0), Map.entry("chests/end_city_treasure", 25.0),
            Map.entry("chests/ancient_city", 25.0), Map.entry("chests/bastion_treasure", 25.0),
            Map.entry("chests/woodland_mansion", 20.0), Map.entry("chests/village/*", 3.0),
            Map.entry("chests/spawn_bonus_chest", 0.0), Map.entry("chests/jungle_temple_dispenser", 0.0));
    private static final int[] DEFAULT_WEIGHTS = {50, 28, 14, 6, 2};
    private static final Map<Rarity, List<String>> DEFAULT_VANILLA = Map.of(
            Rarity.RARE, List.of("unbreaking", "fire_aspect", "sweeping_edge", "thorns", "depth_strider",
                    "frost_walker", "flame", "piercing", "quick_charge", "riptide", "luck_of_the_sea"),
            Rarity.EPIC, List.of("fortune", "looting", "silk_touch", "soul_speed", "multishot", "channeling",
                    "breach"),
            Rarity.SAINT, List.of("infinity", "swift_sneak", "wind_burst"),
            Rarity.SUPREME, List.of("mending"));

    public ObtainingSettings {
        enabled = Set.copyOf(enabled);
        lootChances = Map.copyOf(lootChances);
        vanilla = Map.copyOf(vanilla);
        rarityWeights = Collections.unmodifiableMap(new EnumMap<>(rarityWeights));
    }

    static ObtainingSettings parse(TreeReader root) {
        Set<ObtainSource> enabled = EnumSet.noneOf(ObtainSource.class);
        TreeReader looting = source(root, ObtainSource.LOOTING, enabled);
        double lootChance = looting.number("chance", 8, 0, 100);
        Map<String, Double> lootChances = new LinkedHashMap<>();
        if (looting.raw("chances") == null) {
            lootChances.putAll(DEFAULT_LOOT_CHANCES);
        } else {
            TreeReader chances = looting.section("chances");
            for (String table : chances.keys()) {
                lootChances.put(withoutMinecraft(table), chances.number(table, 0, 0, 100));
            }
        }
        looting.finish();

        TreeReader trading = source(root, ObtainSource.TRADING, enabled);
        double tradeChance = trading.number("chance", 30, 0, 100);
        int minPrice = trading.integer("min-price", 8, 1, 64);
        int maxPrice = trading.integer("max-price", 64, 1, 64);
        if (minPrice > maxPrice) {
            trading.error("min-price", "must not be higher than max-price");
        }
        trading.finish();

        TreeReader table = source(root, ObtainSource.ENCHANTING_TABLE, enabled);
        double tableChance = table.number("chance", 35, 0, 100);
        table.finish();

        TreeReader weightReader = root.section("rarity-weights");
        Map<Rarity, Integer> weights = new EnumMap<>(Rarity.class);
        for (Rarity rarity : Rarity.values()) {
            weights.put(rarity, weightReader.integer(rarity.name(), DEFAULT_WEIGHTS[rarity.ordinal()], 0, 1000));
        }
        weightReader.finish();

        TreeReader vanillaReader = root.section("vanilla");
        boolean vanillaRules = vanillaReader.bool("enabled", true);
        Map<String, Rarity> vanilla = readVanilla(vanillaReader);
        vanillaReader.finish();
        root.finish();
        return new ObtainingSettings(enabled, lootChance, lootChances, tradeChance, minPrice, maxPrice, tableChance,
                weights, vanillaRules, vanilla);
    }

    private static Map<String, Rarity> readVanilla(TreeReader reader) {
        Map<String, Rarity> result = new HashMap<>();
        if (reader.raw("rarities") == null) {
            DEFAULT_VANILLA.forEach((rarity, names) -> names.forEach(name ->
                    result.put(NamespacedKey.minecraft(name).toString(), rarity)));
            return result;
        }
        TreeReader rarities = reader.section("rarities");
        for (Rarity rarity : Rarity.values()) {
            for (String name : rarities.texts(rarity.name())) {
                NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
                if (key == null) {
                    rarities.error(rarity.name(), "'" + name + "' is not the name of an enchantment");
                } else if (result.put(key.toString(), rarity) != null) {
                    rarities.error(rarity.name(), "'" + name + "' is listed twice");
                }
            }
        }
        rarities.finish();
        return result;
    }

    private static TreeReader source(TreeReader root, ObtainSource source, Set<ObtainSource> enabled) {
        TreeReader reader = root.section(source.key());
        if (reader.bool("enabled", true)) {
            enabled.add(source);
        }
        return reader;
    }

    /** The rarity of one of the game's own enchantments, or of one from a data pack. */
    public Rarity vanillaRarity(NamespacedKey enchantment) {
        return vanilla.getOrDefault(enchantment.toString(), Rarity.COMMON);
    }

    /** Whether players can get the enchantment there: the server, its file and its rarity have to allow it. */
    public boolean allows(ObtainSource source, EnchantmentDefinition definition) {
        return enabled.contains(source) && definition.enabled() && definition.sources().contains(source)
                && definition.rarity().sources().contains(source)
                && rarityWeights.get(definition.rarity()) > 0;
    }

    /** The exact name wins, then the longest one with a {@code *}, then the general chance. */
    public double lootChance(NamespacedKey table) {
        String name = withoutMinecraft(table.toString());
        Double exact = lootChances.get(name);
        if (exact != null) {
            return exact;
        }
        String best = null;
        for (String pattern : lootChances.keySet()) {
            if (pattern.endsWith("*") && name.startsWith(pattern.substring(0, pattern.length() - 1))
                    && (best == null || pattern.length() > best.length())) {
                best = pattern;
            }
        }
        if (best != null) {
            return lootChances.get(best);
        }
        // Vanilla also fills pots and dispensers this way. Data packs name their chests as they like.
        return name.startsWith(CHESTS) || !table.getNamespace().equals(NamespacedKey.MINECRAFT) ? lootChance : 0;
    }

    private static String withoutMinecraft(String table) {
        String prefix = NamespacedKey.MINECRAFT + ":";
        return table.startsWith(prefix) ? table.substring(prefix.length()) : table;
    }
}
