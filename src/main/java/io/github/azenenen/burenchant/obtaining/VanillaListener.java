package io.github.azenenen.burenchant.obtaining;

import io.github.azenenen.burenchant.core.ConfigurationService;
import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.entity.Item;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.PiglinBarterEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * Keeps the game's own enchantments out of places that their rarity does not allow. Chests and
 * villagers are handled in {@link ObtainingListener}.
 */
public final class VanillaListener implements Listener {

    private static final String VAULT_EVENT = "org.bukkit.event.block.BlockDispenseLootEvent";

    private final VanillaEnchantments vanilla;

    /** @param random numbers from 0 (included) to 1 (excluded) */
    public VanillaListener(ConfigurationService configuration, EnchantmentRegistry registry, DoubleSupplier random) {
        this.vanilla = new VanillaEnchantments(new BookSource(configuration, registry, random));
    }

    /** Vaults and trial spawners count as chests. Their event does not exist in the oldest supported versions. */
    public void registerVaults(Plugin plugin) {
        try {
            Class<? extends Event> type = Class.forName(VAULT_EVENT).asSubclass(Event.class);
            Method read = type.getMethod("getDispensedLoot");
            Method write = type.getMethod("setDispensedLoot", List.class);
            plugin.getServer().getPluginManager().registerEvent(type, this, EventPriority.NORMAL, (listener, event) -> {
                if (type.isInstance(event)) {
                    try {
                        List<?> loot = (List<?>) read.invoke(event);
                        write.invoke(event, loot.stream().map(ItemStack.class::cast)
                                .map(item -> vanilla.filter(item, ObtainSource.LOOTING)).toList());
                    } catch (ReflectiveOperationException exception) {
                        throw new IllegalStateException(exception);
                    }
                }
            }, plugin, true);
        } catch (ReflectiveOperationException missing) {
            plugin.getLogger().info("This server version does not tell plugins about vault loot."
                    + " Rarities do not apply there.");
        }
    }

    /** Replaces the hint of an offer that the rarity does not allow, so that the player sees what comes. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTableOffer(PrepareItemEnchantEvent event) {
        EnchantmentOffer[] offers = event.getOffers();
        for (int i = 0; i < offers.length; i++) {
            EnchantmentOffer offer = offers[i];
            if (offer == null || vanilla.allowed(ObtainSource.ENCHANTING_TABLE, offer.getEnchantment())) {
                continue;
            }
            List<Enchantment> choices = vanilla.tableChoices(event.getItem(), offer.getCost());
            if (choices.isEmpty()) {
                offers[i] = null;
                continue;
            }
            // The seed only changes after enchanting, so taking the item out does not give a new offer.
            Enchantment choice =
                    choices.get(Math.floorMod(event.getEnchanter().getEnchantmentSeed() + i, choices.size()));
            int level = 1;
            while (level < choice.getMaxLevel() && choice.getMinModifiedCost(level + 1) <= offer.getCost()) {
                level++;
            }
            offer.setEnchantment(choice);
            offer.setEnchantmentLevel(level);
        }
    }

    /** Removes what the rarity does not allow and makes sure that the player gets what the offer showed. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTableResult(EnchantItemEvent event) {
        Map<Enchantment, Integer> added = event.getEnchantsToAdd();
        Enchantment shown = event.getEnchantmentHint();
        boolean removed = added.keySet().removeIf(enchantment ->
                !vanilla.allowed(ObtainSource.ENCHANTING_TABLE, enchantment));
        if (removed && !added.containsKey(shown) && vanilla.allowed(ObtainSource.ENCHANTING_TABLE, shown)) {
            added.keySet().removeIf(shown::conflictsWith);
            added.put(shown, event.getLevelHint());
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.CAUGHT_FISH && event.getCaught() instanceof Item caught) {
            ItemStack item = caught.getItemStack();
            ItemStack filtered = vanilla.filter(item, null);
            if (filtered != item) {
                caught.setItemStack(filtered);
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBarter(PiglinBarterEvent event) {
        event.getOutcome().replaceAll(item -> vanilla.filter(item, null));
    }

    /** Mobs may drop what they spawn with. Reasons that could involve items of a player are left out. */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        switch (event.getSpawnReason()) {
            case NATURAL, SPAWNER, TRIAL_SPAWNER, REINFORCEMENTS, PATROL, RAID, JOCKEY -> { }
            default -> {
                return;
            }
        }
        EntityEquipment equipment = event.getEntity().getEquipment();
        if (!vanilla.active() || equipment == null) {
            return;
        }
        filter(equipment, equipment.getItemInMainHand(), EquipmentSlot.HAND);
        filter(equipment, equipment.getItemInOffHand(), EquipmentSlot.OFF_HAND);
        filter(equipment, equipment.getHelmet(), EquipmentSlot.HEAD);
        filter(equipment, equipment.getChestplate(), EquipmentSlot.CHEST);
        filter(equipment, equipment.getLeggings(), EquipmentSlot.LEGS);
        filter(equipment, equipment.getBoots(), EquipmentSlot.FEET);
    }

    private void filter(EntityEquipment equipment, ItemStack item, EquipmentSlot slot) {
        ItemStack filtered = vanilla.filter(item, null);
        if (filtered != item) {
            equipment.setItem(slot, filtered, true);
        }
    }
}
