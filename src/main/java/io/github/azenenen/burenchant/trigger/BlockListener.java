package io.github.azenenen.burenchant.trigger;

import io.github.azenenen.burenchant.engine.EnchantmentEngine;
import io.github.azenenen.burenchant.engine.TriggerContext;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;

/** Turns block events into triggers. Events cancelled by protection plugins are ignored. */
public final class BlockListener implements Listener {

    private final EnchantmentEngine engine;

    public BlockListener(EnchantmentEngine engine) {
        this.engine = engine;
    }

    /** Runs late, so that effects breaking more blocks do not start if the first one is protected. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (event.getPlayer().getGameMode() == GameMode.CREATIVE || !engine.isUsed(Triggers.BLOCK_BREAK)) {
            return;
        }
        TriggerContext context = new TriggerContext(Triggers.BLOCK_BREAK, event.getPlayer())
                .withBlock(event.getBlock(), event.getBlock().getBlockData())
                .withExperience(event.getExpToDrop());
        engine.fire(context);
        event.setExpToDrop(context.experience());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrops(BlockDropItemEvent event) {
        if (!engine.isUsed(Triggers.BLOCK_DROPS)) {
            return;
        }
        List<ItemStack> before = event.getItems().stream().map(Item::getItemStack).toList();
        List<ItemStack> drops = new ArrayList<>();
        before.forEach(item -> drops.add(item.clone()));
        engine.fire(new TriggerContext(Triggers.BLOCK_DROPS, event.getPlayer())
                .withBlock(event.getBlock(), event.getBlockState().getBlockData()).withDrops(drops));
        if (drops.equals(before)) {
            return;
        }
        // Reuse the prepared item entities, then remove the surplus or drop what does not fit.
        List<Item> entities = event.getItems();
        int reused = Math.min(entities.size(), drops.size());
        for (int i = 0; i < reused; i++) {
            entities.get(i).setItemStack(drops.get(i));
        }
        while (entities.size() > reused) {
            entities.remove(entities.size() - 1);
        }
        Location center = event.getBlock().getLocation().toCenterLocation();
        for (ItemStack extra : drops.subList(reused, drops.size())) {
            event.getBlock().getWorld().dropItemNaturally(center, extra);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        engine.fire(new TriggerContext(Triggers.BLOCK_PLACE, event.getPlayer())
                .withBlock(event.getBlock(), event.getBlock().getBlockData()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(BlockDamageEvent event) {
        engine.fire(new TriggerContext(Triggers.BLOCK_DAMAGE, event.getPlayer())
                .withBlock(event.getBlock(), event.getBlock().getBlockData()));
    }
}
