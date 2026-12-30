package io.github.azenenen.burenchant.obtaining;

import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.definition.Rarity;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Applies the rarities to the game's own enchantments. A source of {@code null} stands for every place
 * without a rule of its own, such as fishing; only rarities that are found everywhere may come from there.
 */
final class VanillaEnchantments {

    private final BookSource source;

    VanillaEnchantments(BookSource source) {
        this.source = source;
    }

    boolean active() {
        return source.settings().vanillaRules();
    }

    Rarity rarity(Enchantment enchantment) {
        return source.settings().vanillaRarity(enchantment.getKey());
    }

    boolean allowed(ObtainSource place, Enchantment enchantment) {
        return !active() || (place == null
                ? rarity(enchantment).sources().size() == ObtainSource.values().length
                : rarity(enchantment).sources().contains(place));
    }

    /**
     * Removes what may not be found at the place. A book that would be left empty gets another
     * enchantment. Returns the same item if nothing has to change.
     */
    ItemStack filter(ItemStack item, ObtainSource place) {
        if (!active() || item == null || !item.hasItemMeta()) {
            return item;
        }
        ItemMeta meta = item.getItemMeta();
        boolean book = meta instanceof EnchantmentStorageMeta;
        Map<Enchantment, Integer> present =
                meta instanceof EnchantmentStorageMeta stored ? stored.getStoredEnchants() : meta.getEnchants();
        List<Enchantment> forbidden = present.keySet().stream()
                .filter(enchantment -> !allowed(place, enchantment)).toList();
        if (forbidden.isEmpty()) {
            return item;
        }
        if (book && forbidden.size() == present.size()) {
            return pick(place, enchantment -> !enchantment.isCursed())
                    .map(other -> book(other, source.level(other.getMaxLevel())))
                    .orElseGet(() -> new ItemStack(Material.BOOK));
        }
        for (Enchantment enchantment : forbidden) {
            if (meta instanceof EnchantmentStorageMeta stored) {
                stored.removeStoredEnchant(enchantment);
            } else {
                meta.removeEnchant(enchantment);
            }
        }
        ItemStack changed = item.clone();
        changed.setItemMeta(meta);
        return changed;
    }

    /** Picks by rarity. Enchantments of data packs are only given out if villagers may trade them. */
    Optional<Enchantment> pick(ObtainSource place, Predicate<Enchantment> filter) {
        return source.choose(RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).stream()
                .filter(enchantment -> enchantment.getKey().getNamespace().equals(NamespacedKey.MINECRAFT)
                        || enchantment.isTradeable())
                .filter(enchantment -> allowed(place, enchantment))
                .filter(filter).toList(), this::rarity);
    }

    /** What the enchanting table may offer for the item at this cost, in a fixed order. */
    List<Enchantment> tableChoices(ItemStack item, int cost) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).stream()
                .filter(enchantment -> enchantment.isDiscoverable())
                .filter(enchantment -> item.getType() == Material.BOOK || enchantment.canEnchantItem(item))
                .filter(enchantment -> enchantment.getMinModifiedCost(1) <= cost)
                .filter(enchantment -> allowed(ObtainSource.ENCHANTING_TABLE, enchantment))
                .toList();
    }

    static ItemStack book(Enchantment enchantment, int level) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        book.editMeta(EnchantmentStorageMeta.class, meta -> meta.addStoredEnchant(enchantment, level, true));
        return book;
    }
}
