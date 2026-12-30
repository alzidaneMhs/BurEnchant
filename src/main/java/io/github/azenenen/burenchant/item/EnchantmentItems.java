package io.github.azenenen.burenchant.item;

import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.definition.Rarity;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.pack.ResourcePack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Puts enchantments on items and books. Methods return changed copies and leave their input alone. */
public final class EnchantmentItems {

    /** Marks the lore lines this plugin owns. Players do not see it. */
    private static final String LORE_MARK = "burenchant:lore";

    public enum Problem { NONE, DISABLED, WRONG_ITEM, STACKED, CONFLICT, SECOND_SUPREME, NO_IMPROVEMENT, LEVEL_OUT_OF_RANGE }

    /**
     * @param item    the changed copy, or {@code null} if there is a problem
     * @param blocker the enchantment that is in the way, if one is
     */
    public record Result(ItemStack item, Problem problem, EnchantmentDefinition blocker) {
        public boolean success() {
            return problem == Problem.NONE;
        }

        private static Result failed(Problem problem) {
            return new Result(null, problem, null);
        }
    }

    private final EnchantmentRegistry registry;

    public EnchantmentItems(EnchantmentRegistry registry) {
        this.registry = registry;
    }

    public static boolean isBook(ItemStack item) {
        return item != null && item.getType() == Material.ENCHANTED_BOOK
                && !ItemEnchantments.read(item).levels().isEmpty();
    }

    public ItemStack createBook(EnchantmentDefinition definition, int level) {
        return withLevels(new ItemStack(Material.ENCHANTED_BOOK), Map.of(definition.id(), level));
    }

    /** Sets an exact level, for administrators. Compatibility and conflicts still apply. */
    public Result apply(ItemStack item, EnchantmentDefinition definition, int level) {
        if (level < 1 || level > definition.maxLevel()) {
            return Result.failed(Problem.LEVEL_OUT_OF_RANGE);
        }
        return put(item, definition, level);
    }

    /**
     * Adds an enchantment the way an anvil does: two equal levels become the next one, otherwise
     * the higher level wins.
     */
    public Result merge(ItemStack item, EnchantmentDefinition definition, int added) {
        int level = Math.min(added, definition.maxLevel());
        int current = ItemEnchantments.read(item).levels().getOrDefault(definition.id(), 0);
        int merged = current == level ? Math.min(level + 1, definition.maxLevel()) : Math.max(current, level);
        return merged <= current ? Result.failed(Problem.NO_IMPROVEMENT) : put(item, definition, merged);
    }

    /** Returns empty if the item does not have the enchantment. */
    public Optional<ItemStack> remove(ItemStack item, EnchantmentId id) {
        Map<EnchantmentId, Integer> levels = new TreeMap<>(ItemEnchantments.read(item).levels());
        return levels.remove(id) == null ? Optional.empty() : Optional.of(withLevels(item, levels));
    }

    private Result put(ItemStack item, EnchantmentDefinition definition, int level) {
        boolean book = item.getType() == Material.ENCHANTED_BOOK;
        if (!definition.enabled()) {
            return Result.failed(Problem.DISABLED);
        }
        if (!book && !definition.targets().contains(item.getType())) {
            return Result.failed(Problem.WRONG_ITEM);
        }
        if (item.getAmount() != 1) {
            return Result.failed(Problem.STACKED);
        }
        Map<EnchantmentId, Integer> levels = new TreeMap<>(ItemEnchantments.read(item).levels());
        for (EnchantmentId present : levels.keySet()) {
            Optional<EnchantmentDefinition> other = registry.snapshot().definition(present);
            if (present.equals(definition.id()) || other.isEmpty()) {
                continue;
            }
            if (definition.rarity() == Rarity.SUPREME && other.get().rarity() == Rarity.SUPREME) {
                return new Result(null, Problem.SECOND_SUPREME, other.get());
            }
            if (other.get().conflictsWith(definition)) {
                return new Result(null, Problem.CONFLICT, other.get());
            }
        }
        levels.put(definition.id(), level);
        return new Result(withLevels(item, levels), Problem.NONE, null);
    }

    private ItemStack withLevels(ItemStack original, Map<EnchantmentId, Integer> levels) {
        ItemStack item = original.clone();
        ItemMeta meta = item.getItemMeta();
        ItemEnchantments.write(meta, levels, item.getType() == Material.ENCHANTED_BOOK);

        List<Component> lore = new ArrayList<>();
        levels.forEach((id, level) -> lore.add(loreLine(id, level)));
        if (meta.lore() != null) {
            meta.lore().stream().filter(line -> !LORE_MARK.equals(line.insertion())).forEach(lore::add);
        }
        meta.lore(lore.isEmpty() ? null : lore);
        meta.setEnchantmentGlintOverride(levels.isEmpty() ? null : Boolean.TRUE);
        if (item.getType() == Material.ENCHANTED_BOOK) {
            ResourcePack.setModel(meta, levels.keySet().stream()
                    .flatMap(id -> registry.snapshot().definition(id).stream()).map(EnchantmentDefinition::rarity)
                    .max(Comparator.naturalOrder()).map(ResourcePack::bookModel).orElse(null));
        }
        item.setItemMeta(meta);
        return item;
    }

    private Component loreLine(EnchantmentId id, int level) {
        Component line = registry.snapshot().definition(id)
                .map(definition -> Text.item(definition.displayName())
                        .colorIfAbsent(definition.rarity().color())
                        .append(Component.text(definition.maxLevel() == 1 ? "" : " " + Text.level(level))))
                .orElseGet(() -> Text.plainItem(id + " " + Text.level(level), NamedTextColor.DARK_GRAY));
        return line.insertion(LORE_MARK);
    }
}
