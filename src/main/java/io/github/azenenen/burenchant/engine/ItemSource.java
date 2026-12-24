package io.github.azenenen.burenchant.engine;

import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** An item whose enchantments may activate. {@code slot} is {@code null} if it is not equipped. */
public record ItemSource(EquipmentSlot slot, ItemStack item) {
}
