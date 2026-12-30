package io.github.azenenen.burenchant.condition;

import static io.github.azenenen.burenchant.engine.ContextKey.BLOCK;
import static io.github.azenenen.burenchant.engine.ContextKey.TARGET;

import io.github.azenenen.burenchant.definition.Binding;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.definition.Parameter;
import io.github.azenenen.burenchant.effect.SoulCounters;
import io.github.azenenen.burenchant.engine.ConditionType;
import io.github.azenenen.burenchant.engine.ConditionType.Evaluator;
import io.github.azenenen.burenchant.engine.ContextKey;
import io.github.azenenen.burenchant.engine.TypeRegistry;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

/** Built-in conditions. */
public final class Conditions {

    private static final Set<ContextKey> NOTHING = Set.of();
    private static final Parameter EXPECTED = Parameter.bool("expected", true);
    private static final List<Parameter> HEALTH = List.of(
            Parameter.number("value", null, 0, 2048),
            Parameter.choice("unit", "HEALTH", "HEALTH", "PERCENT"));

    /** Names from the definitions, because looking one up in the game is slow. */
    private static final Map<String, Material> MATERIALS = new ConcurrentHashMap<>();

    private final TypeRegistry<ConditionType> registry;

    private Conditions(TypeRegistry<ConditionType> registry) {
        this.registry = registry;
    }

    public static void register(TypeRegistry<ConditionType> registry) {
        new Conditions(registry).registerAll();
    }

    private void registerAll() {
        add("target_is_player", "The target is a player", Set.of(TARGET), List.of(),
                (activation, settings) -> activation.context().target() instanceof Player);
        add("target_is_mob", "The target is a mob", Set.of(TARGET), List.of(),
                (activation, settings) -> activation.context().target() instanceof Mob);
        add("target_is_undead", "The target is undead", Set.of(TARGET), List.of(), (activation, settings) ->
                isUndead(activation.context().target().getType()));
        add("target_is_boss", "The target is one of the listed entity types", Set.of(TARGET),
                List.of(Parameter.list("entity-types", List.of("ENDER_DRAGON", "WITHER", "WARDEN", "ELDER_GUARDIAN"),
                        Conditions::isEntityType)),
                (activation, settings) -> settings.list("entity-types").stream()
                        .anyMatch(activation.context().target().getType().name()::equalsIgnoreCase));
        add("target_health_below", "The target has less health", Set.of(TARGET), HEALTH, (activation, settings) ->
                health(activation.context().target(), settings) < settings.number("value", activation.level()));
        add("target_health_above", "The target has more health", Set.of(TARGET), HEALTH, (activation, settings) ->
                health(activation.context().target(), settings) > settings.number("value", activation.level()));

        add("player_health_below", "You have less health", NOTHING, HEALTH, (activation, settings) ->
                health(activation.context().player(), settings) < settings.number("value", activation.level()));
        add("player_health_above", "You have more health", NOTHING, HEALTH, (activation, settings) ->
                health(activation.context().player(), settings) > settings.number("value", activation.level()));
        add("experience_level_at_least", "You have this many experience levels", NOTHING,
                List.of(Parameter.integer("level", null, 1, 10000)), (activation, settings) ->
                        activation.context().player().getLevel() >= settings.integer("level", activation.level()));
        addState("player_is_sneaking", "Whether you are sneaking", Player::isSneaking);
        addState("player_is_sprinting", "Whether you are sprinting", Player::isSprinting);
        addState("player_is_on_ground", "Whether you stand on the ground", Conditions::isOnGround);
        addState("player_is_in_water", "Whether you are in water", Player::isInWater);

        add("world_equals", "You are in one of the worlds", NOTHING,
                List.of(Parameter.list("worlds", null, text -> !text.isBlank())),
                (activation, settings) -> settings.list("worlds")
                        .contains(activation.context().player().getWorld().getName()));
        add("biome_equals", "You are in one of the biomes", NOTHING,
                List.of(Parameter.list("biomes", null, Key::parseable)), (activation, settings) -> {
                    // Read through Keyed: Biome changed from an enum to an interface in 1.21.3.
                    Keyed biome = activation.context().player().getLocation().getBlock().getBiome();
                    return settings.list("biomes").stream()
                            .anyMatch(name -> Key.key(name.toLowerCase(Locale.ROOT)).equals(biome.key()));
                });
        add("time_range", "The world time is in the range; it may pass midnight", NOTHING,
                List.of(Parameter.integer("start", null, 0, 24000), Parameter.integer("end", null, 0, 24000)),
                (activation, settings) -> {
                    long time = activation.context().player().getWorld().getTime();
                    int start = settings.integer("start", activation.level());
                    int end = settings.integer("end", activation.level());
                    return start <= end ? time >= start && time <= end : time >= start || time <= end;
                });
        add("weather_equals", "The world has this weather", NOTHING,
                List.of(Parameter.choice("weather", null, "CLEAR", "RAIN", "THUNDER")), (activation, settings) ->
                        weather(activation.context().player().getWorld()).equals(settings.text("weather")));

        add("item_type_equals", "The enchanted item is one of the materials", NOTHING,
                List.of(Parameter.list("materials", null, Conditions::isMaterial)), (activation, settings) ->
                        contains(settings.list("materials"), activation.source().item().getType()));
        add("enchantment_level_at_least", "The item also has another BurEnchant enchantment", NOTHING,
                List.of(Parameter.text("id", null, Conditions::isEnchantmentId),
                        Parameter.integer("level", 1, 1, 100)),
                (activation, settings) -> activation.itemEnchantments()
                        .getOrDefault(EnchantmentId.parse(settings.text("id")), 0)
                        >= settings.integer("level", activation.level()));
        add("block_type_equals", "The block is one of the materials", Set.of(BLOCK),
                List.of(Parameter.list("materials", null, Conditions::isBlock)), (activation, settings) ->
                        contains(settings.list("materials"), activation.context().blockData().getMaterial()));
        add("crop_is_mature", "The block is a fully grown crop", Set.of(BLOCK), List.of(), (activation, settings) ->
                activation.context().blockData() instanceof Ageable crop && crop.getAge() == crop.getMaximumAge());
        add("souls_at_least", "You collected this many souls", NOTHING,
                List.of(Parameter.text("counter", "souls", SoulCounters::isValidName),
                        Parameter.integer("amount", null, 1, 1_000_000)),
                (activation, settings) -> SoulCounters.get(activation.context().player(), settings.text("counter"))
                        >= settings.integer("amount", activation.level()));
    }

    private void add(String id, String description, Set<ContextKey> needs, List<Parameter> parameters,
                     Evaluator evaluator) {
        registry.register(new ConditionType(id, description, needs, parameters, evaluator));
    }

    private void addState(String id, String description, Predicate<Player> state) {
        add(id, description, NOTHING, List.of(EXPECTED), (activation, settings) ->
                state.test(activation.context().player()) == settings.bool("expected"));
    }

    public static boolean isMaterial(String name) {
        Material material = Material.matchMaterial(name);
        return material != null && !material.name().startsWith("LEGACY_");
    }

    /** A material, or a group of blocks from the game data such as {@code #logs}. */
    public static boolean isBlock(String name) {
        return name.startsWith("#") ? NamespacedKey.fromString(name.substring(1)) != null : isMaterial(name);
    }

    private static boolean isEntityType(String name) {
        try {
            EntityType.valueOf(name.toUpperCase(Locale.ROOT));
            return true;
        } catch (IllegalArgumentException unknown) {
            return false;
        }
    }

    private static boolean isEnchantmentId(String text) {
        try {
            EnchantmentId.parse(text);
            return true;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    public static boolean contains(List<String> names, Material material) {
        for (String name : names) {
            if (name.startsWith("#") ? isInGroup(name.substring(1), material)
                    : MATERIALS.computeIfAbsent(name, Material::matchMaterial) == material) {
                return true;
            }
        }
        return false;
    }

    /** Uses the tag from the game data, so that blocks of newer versions are covered. */
    private static boolean isInGroup(String name, Material material) {
        Tag<Material> group = Bukkit.getTag(Tag.REGISTRY_BLOCKS, NamespacedKey.fromString(name), Material.class);
        return group != null && group.isTagged(material);
    }

    @SuppressWarnings("deprecation") // The attribute constant was renamed in 1.21.3; this works everywhere.
    private static double health(LivingEntity entity, Binding settings) {
        return settings.text("unit").equals("PERCENT")
                ? entity.getHealth() / entity.getMaxHealth() * 100
                : entity.getHealth();
    }

    /** Uses the tag from the game data, so new mobs and data packs are covered. */
    private static boolean isUndead(EntityType type) {
        Tag<EntityType> undead =
                Bukkit.getTag(Tag.REGISTRY_ENTITY_TYPES, NamespacedKey.minecraft("undead"), EntityType.class);
        return undead != null && undead.isTagged(type);
    }

    @SuppressWarnings("deprecation") // Reported by the client; good enough for a gameplay condition.
    private static boolean isOnGround(Player player) {
        return player.isOnGround();
    }

    private static String weather(World world) {
        if (!world.hasStorm()) {
            return "CLEAR";
        }
        return world.isThundering() ? "THUNDER" : "RAIN";
    }
}
