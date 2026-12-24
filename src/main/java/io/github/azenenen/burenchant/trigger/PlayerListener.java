package io.github.azenenen.burenchant.trigger;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import io.github.azenenen.burenchant.engine.EnchantmentEngine;
import io.github.azenenen.burenchant.engine.ItemSource;
import io.github.azenenen.burenchant.engine.TriggerContext;
import java.util.Iterator;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Turns movement, survival and item events into triggers. */
public final class PlayerListener implements Listener {

    private final EnchantmentEngine engine;

    public PlayerListener(EnchantmentEngine engine) {
        this.engine = engine;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        fire(Triggers.PLAYER_JUMP, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking()) {
            fire(Triggers.PLAYER_SNEAK, event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSprint(PlayerToggleSprintEvent event) {
        if (event.isSprinting()) {
            fire(Triggers.PLAYER_SPRINT, event.getPlayer());
        }
    }

    /** Clicking air counts as cancelled in this event, so only an explicit denial is respected. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction().isRightClick() && event.getHand() == EquipmentSlot.HAND
                && event.useItemInHand() != Event.Result.DENY) {
            fire(Triggers.PLAYER_INTERACT, event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        fire(Triggers.PLAYER_DEATH, event.getPlayer());
        if (event.getKeepInventory() || !engine.isUsed(Triggers.ITEM_DEATH_DROP)) {
            return;
        }
        Iterator<ItemStack> drops = event.getDrops().iterator();
        while (drops.hasNext()) {
            ItemStack item = drops.next();
            TriggerContext context =
                    new TriggerContext(Triggers.ITEM_DEATH_DROP, event.getPlayer()).withItemLoss();
            engine.fire(context, List.of(new ItemSource(null, item)));
            if (context.itemKept()) {
                drops.remove();
                event.getItemsToKeep().add(item);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        fire(Triggers.PLAYER_RESPAWN, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent event) {
        if (event.getEntity() instanceof Player player) {
            fire(Triggers.PLAYER_REGAIN_HEALTH, player);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && event.getFoodLevel() < player.getFoodLevel()) {
            TriggerContext context = new TriggerContext(Triggers.FOOD_LEVEL_CHANGE, player).cancellable();
            engine.fire(context);
            if (context.cancelled()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionEffect(EntityPotionEffectEvent event) {
        PotionEffect added = event.getNewEffect();
        if (added != null && event.getEntity() instanceof Player player
                && added.getType().getEffectCategory() == PotionEffectType.Category.HARMFUL) {
            TriggerContext context = new TriggerContext(Triggers.HARMFUL_EFFECT, player).cancellable();
            engine.fire(context);
            if (context.cancelled()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        ItemStack item = event.getPlayer().getInventory().getItem(event.getNewSlot());
        engine.fire(new TriggerContext(Triggers.ITEM_HELD, event.getPlayer()),
                List.of(new ItemSource(null, item)));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        engine.fire(new TriggerContext(Triggers.ITEM_CONSUMED, event.getPlayer()),
                List.of(new ItemSource(null, event.getItem())));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDurability(PlayerItemDamageEvent event) {
        TriggerContext context = new TriggerContext(Triggers.ITEM_DURABILITY_CHANGE, event.getPlayer())
                .withDurabilityLoss(event.getDamage());
        engine.fire(context, List.of(new ItemSource(null, event.getItem())));
        if (context.durabilityLoss() == 0) {
            event.setCancelled(true);
        } else {
            event.setDamage(context.durabilityLoss());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            fire(Triggers.ITEM_PICKUP, player);
        }
    }

    private void fire(String trigger, Player player) {
        engine.fire(new TriggerContext(trigger, player));
    }
}
