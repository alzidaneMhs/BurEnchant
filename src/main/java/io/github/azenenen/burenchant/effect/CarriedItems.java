package io.github.azenenen.burenchant.effect;

import io.github.azenenen.burenchant.definition.EnchantmentId;
import java.util.Arrays;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseArmorEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Knows which drops of a mob are items it was given, such as a stack a zombie picked up or the chest of a donkey.
 * Multiplying those would let players duplicate everything they own.
 */
public final class CarriedItems implements Listener {

    private static final NamespacedKey GIVEN = new NamespacedKey(EnchantmentId.DEFAULT_NAMESPACE, "given_items");

    /** Remembered on the mob, in case it no longer holds the item when its drops are decided. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        remember(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDispense(BlockDispenseArmorEvent event) {
        remember(event.getTargetEntity());
    }

    private static void remember(LivingEntity entity) {
        if (!(entity instanceof Player)) {
            entity.getPersistentDataContainer().set(GIVEN, PersistentDataType.BOOLEAN, true);
        }
    }

    static boolean contains(LivingEntity mob, ItemStack drop) {
        if (mob.getPersistentDataContainer().has(GIVEN)) {
            return true;
        }
        if (mob instanceof InventoryHolder holder
                && Arrays.stream(holder.getInventory().getContents()).anyMatch(drop::isSimilar)) {
            return true;
        }
        EntityEquipment equipment = mob.getEquipment();
        return equipment != null && Arrays.stream(EquipmentSlot.values()).filter(mob::canUseEquipmentSlot)
                .anyMatch(slot -> drop.isSimilar(equipment.getItem(slot)));
    }
}
