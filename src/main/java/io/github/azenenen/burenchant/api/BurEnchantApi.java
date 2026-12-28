package io.github.azenenen.burenchant.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

/**
 * Access for other plugins. Obtain it with
 * {@code Bukkit.getServicesManager().load(BurEnchantApi.class)}. Call it on the main thread.
 */
public interface BurEnchantApi {

    /** All loaded enchantments, including those that are turned off. */
    Collection<EnchantmentInfo> enchantments();

    Optional<EnchantmentInfo> enchantment(NamespacedKey id);

    /** Enchantments stored on the item with their levels. Never {@code null}. */
    Map<NamespacedKey, Integer> enchantmentsOn(ItemStack item);

    /**
     * Puts an enchantment on a copy of the item.
     *
     * @return the copy, or empty if the enchantment is unknown, turned off, does not fit, conflicts,
     *         or the level is out of range
     */
    Optional<ItemStack> apply(ItemStack item, NamespacedKey id, int level);

    /** Removes an enchantment from a copy of the item, or returns empty if the item does not have it. */
    Optional<ItemStack> remove(ItemStack item, NamespacedKey id);

    /** Creates an enchanted book, or returns empty if the enchantment is unknown or the level out of range. */
    Optional<ItemStack> createBook(NamespacedKey id, int level);

    /**
     * Whether the effects of an enchantment are running right now. Events fired in the meantime, such
     * as damage or broken blocks, come from the enchantment and not directly from the player.
     */
    boolean isActivating();
}
