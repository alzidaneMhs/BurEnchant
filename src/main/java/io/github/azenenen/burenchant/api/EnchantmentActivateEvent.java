package io.github.azenenen.burenchant.api;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/**
 * Called when an enchantment passed its conditions, cooldown and chance, right before its effects.
 * Cancelling it skips the effects and does not start the cooldown.
 */
public final class EnchantmentActivateEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final NamespacedKey enchantment;
    private final int level;
    private boolean cancelled;

    public EnchantmentActivateEvent(Player player, NamespacedKey enchantment, int level) {
        super(player);
        this.enchantment = enchantment;
        this.level = level;
    }

    public NamespacedKey getEnchantment() {
        return enchantment;
    }

    public int getLevel() {
        return level;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
