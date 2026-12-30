package io.github.azenenen.burenchant.engine;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * What a gameplay event offers to enchantments. Event listeners create it, effects change its
 * values, and the listener writes the changes back. It must not be kept after the event.
 */
public final class TriggerContext {

    private final String trigger;
    private final Player player;
    private final Set<ContextKey> available = EnumSet.noneOf(ContextKey.class);
    private LivingEntity target;
    private Block block;
    private BlockData blockData;
    private List<ItemStack> drops;
    private FishHook hook;
    private double damage;
    private int experience;
    private int durabilityLoss;
    private boolean cancelled;
    private boolean itemKept;

    public TriggerContext(String trigger, Player player) {
        this.trigger = trigger;
        this.player = player;
    }

    public TriggerContext withTarget(LivingEntity value) {
        if (value != null) {
            target = value;
            available.add(ContextKey.TARGET);
        }
        return this;
    }

    public TriggerContext withDamage(double value) {
        damage = value;
        available.add(ContextKey.DAMAGE);
        return this;
    }

    /** @param data the block as it was before the event changed it */
    public TriggerContext withBlock(Block value, BlockData data) {
        block = value;
        blockData = data;
        available.add(ContextKey.BLOCK);
        return this;
    }

    /** @param value a modifiable list */
    public TriggerContext withDrops(List<ItemStack> value) {
        drops = value;
        available.add(ContextKey.DROPS);
        return this;
    }

    public TriggerContext withExperience(int value) {
        experience = value;
        available.add(ContextKey.EXPERIENCE);
        return this;
    }

    public TriggerContext withDurabilityLoss(int value) {
        durabilityLoss = value;
        available.add(ContextKey.DURABILITY);
        return this;
    }

    public TriggerContext cancellable() {
        available.add(ContextKey.CANCEL);
        return this;
    }

    public TriggerContext withItemLoss() {
        available.add(ContextKey.ITEM_LOSS);
        return this;
    }

    public TriggerContext withHook(FishHook value) {
        hook = value;
        available.add(ContextKey.HOOK);
        return this;
    }

    public boolean has(Set<ContextKey> keys) {
        return available.containsAll(keys);
    }

    public String trigger() {
        return trigger;
    }

    public Player player() {
        return player;
    }

    public LivingEntity target() {
        return target;
    }

    public Block block() {
        return block;
    }

    public BlockData blockData() {
        return blockData;
    }

    public List<ItemStack> drops() {
        return drops;
    }

    public FishHook hook() {
        return hook;
    }

    public double damage() {
        return damage;
    }

    public void damage(double value) {
        damage = Math.max(0, value);
    }

    public int experience() {
        return experience;
    }

    public void experience(int value) {
        experience = Math.max(0, value);
    }

    public int durabilityLoss() {
        return durabilityLoss;
    }

    public void durabilityLoss(int value) {
        durabilityLoss = Math.max(0, value);
    }

    public boolean cancelled() {
        return cancelled;
    }

    public void cancel() {
        cancelled = true;
    }

    public boolean itemKept() {
        return itemKept;
    }

    public void keepItem() {
        itemKept = true;
    }
}
