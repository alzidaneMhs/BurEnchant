package io.github.azenenen.burenchant.trigger;

import io.github.azenenen.burenchant.engine.EnchantmentEngine;
import io.github.azenenen.burenchant.engine.ItemSource;
import io.github.azenenen.burenchant.engine.TriggerContext;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/** Turns fishing into triggers. */
public final class FishingListener implements Listener {

    private final EnchantmentEngine engine;

    public FishingListener(EnchantmentEngine engine) {
        this.engine = engine;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        switch (event.getState()) {
            case FISHING -> fire(new TriggerContext(Triggers.FISHING_CAST, event.getPlayer())
                    .withHook(event.getHook()));
            case CAUGHT_FISH -> onCatch(event);
            case CAUGHT_ENTITY -> {
                if (event.getCaught() instanceof LivingEntity target && !(target instanceof ArmorStand)) {
                    fire(new TriggerContext(Triggers.ENTITY_REELED, event.getPlayer()).withTarget(target));
                }
            }
            default -> { }
        }
    }

    private void onCatch(PlayerFishEvent event) {
        if (!(event.getCaught() instanceof Item caught) || !engine.isUsed(Triggers.FISH_CAUGHT)) {
            return;
        }
        ItemStack before = caught.getItemStack();
        List<ItemStack> drops = new ArrayList<>(List.of(before.clone()));
        TriggerContext context = new TriggerContext(Triggers.FISH_CAUGHT, event.getPlayer())
                .withDrops(drops).withExperience(event.getExpToDrop());
        fire(context);
        event.setExpToDrop(context.experience());
        if (drops.isEmpty()) {
            caught.remove();
            return;
        }
        if (!drops.getFirst().equals(before)) {
            caught.setItemStack(drops.getFirst());
        }
        for (ItemStack extra : drops.subList(1, drops.size())) {
            Location start = caught.getLocation();
            start.getWorld().dropItem(start, extra).setVelocity(towards(event.getPlayer(), start));
        }
    }

    /** The game gives a catch the same speed, but only after this event. */
    private static Vector towards(Player player, Location start) {
        Vector way = player.getLocation().toVector().subtract(start.toVector());
        return way.clone().multiply(0.1).setY(way.getY() * 0.1 + Math.sqrt(way.length()) * 0.08);
    }

    /** Like the game, prefers the rod in the main hand. */
    private void fire(TriggerContext context) {
        EquipmentSlot slot = context.player().getInventory().getItemInMainHand().getType() == Material.FISHING_ROD
                ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
        engine.fire(context, List.of(new ItemSource(slot, context.player().getInventory().getItem(slot))));
    }
}
