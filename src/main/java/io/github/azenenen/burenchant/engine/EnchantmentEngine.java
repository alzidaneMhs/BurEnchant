package io.github.azenenen.burenchant.engine;

import io.github.azenenen.burenchant.definition.Binding;
import io.github.azenenen.burenchant.definition.ConditionNode;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.TargetGroup;
import io.github.azenenen.burenchant.item.ItemEnchantments;
import io.github.azenenen.burenchant.item.ItemEnchantments.ItemData;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Runs enchantments for an event: conditions, cooldown, chance, then effects in the order they are
 * written. The cooldown starts immediately before the effects. Main thread only.
 */
public final class EnchantmentEngine {

    /** How deep effects may activate further enchantments. */
    static final int MAX_CHAIN_DEPTH = 3;

    private static final long ERROR_LOG_INTERVAL_NANOS = 10_000_000_000L;

    private record Equipped(ItemSource source, ItemData data) {
    }

    private final ComponentTypes types;
    private final EnchantmentRegistry registry;
    private final CooldownService cooldowns;
    private final DoubleSupplier random;
    private final Predicate<Activation> approval;
    private final DebugLog debug;
    private final Logger logger;
    private int depth;
    private long lastErrorLog = System.nanoTime() - ERROR_LOG_INTERVAL_NANOS;

    /**
     * @param random   returns values from 0 (inclusive) to 1 (exclusive)
     * @param approval last check before an activation, used for the public event
     */
    public EnchantmentEngine(ComponentTypes types, EnchantmentRegistry registry, CooldownService cooldowns,
                             DoubleSupplier random, Predicate<Activation> approval, DebugLog debug, Logger logger) {
        this.types = types;
        this.registry = registry;
        this.cooldowns = cooldowns;
        this.random = random;
        this.approval = approval;
        this.debug = debug;
        this.logger = logger;
    }

    /** Whether any enabled enchantment uses the trigger. Lets listeners skip preparing a context. */
    public boolean isUsed(String trigger) {
        return !registry.snapshot().forTrigger(trigger).isEmpty();
    }

    /** Whether effects are running right now. */
    public boolean isActivating() {
        return depth > 0;
    }

    /** Runs something that an effect left behind, such as damage over time, as if the effect was still running. */
    public void runAsEffect(Runnable work) {
        depth++;
        try {
            work.run();
        } finally {
            depth--;
        }
    }

    /** Checks the equipment slots the trigger declares. Armor only counts while it is worn. */
    public void fire(TriggerContext context) {
        if (!isUsed(context.trigger())) {
            return;
        }
        List<ItemSource> sources = new ArrayList<>();
        for (EquipmentSlot slot : types.triggers().find(context.trigger()).slots()) {
            ItemStack item = context.player().getInventory().getItem(slot);
            boolean armorInHand = (slot == EquipmentSlot.HAND || slot == EquipmentSlot.OFF_HAND)
                    && TargetGroup.ARMOR.materials().contains(item.getType());
            if (!armorInHand) {
                sources.add(new ItemSource(slot, item));
            }
        }
        fire(context, sources);
    }

    public void fire(TriggerContext context, List<ItemSource> sources) {
        List<EnchantmentDefinition> definitions = registry.snapshot().forTrigger(context.trigger());
        if (definitions.isEmpty() || depth >= MAX_CHAIN_DEPTH) {
            return;
        }
        List<Equipped> equipped = new ArrayList<>(sources.size());
        for (ItemSource source : sources) {
            ItemData data = ItemEnchantments.read(source.item());
            if (!data.levels().isEmpty()) {
                equipped.add(new Equipped(source, data));
            }
        }
        if (equipped.isEmpty()) {
            return;
        }
        for (EnchantmentDefinition definition : definitions) {
            for (Equipped item : equipped) {
                Integer level = item.data().levels().get(definition.id());
                if (level != null) {
                    // An item may carry a level from before the maximum was lowered.
                    int usable = Math.min(level, definition.maxLevel());
                    tryActivate(new Activation(context, definition, usable, item.source(), item.data().levels()),
                            item.data().itemId());
                }
            }
        }
    }

    private void tryActivate(Activation activation, String itemId) {
        EnchantmentDefinition definition = activation.definition();
        UUID player = activation.context().player().getUniqueId();
        try {
            if (depth > 0 && !definition.allowTriggerChain()) {
                decision(activation, "skipped, caused by another enchantment");
            } else if (!definition.targets().contains(activation.source().item().getType())) {
                decision(activation, "denied, item type does not fit");
            } else if (!Boolean.TRUE.equals(evaluate(definition.conditions(), activation))) {
                decision(activation, "denied by conditions");
            } else if (!cooldowns.isReady(definition.cooldownScope(), definition.id(), player, itemId)) {
                decision(activation, "denied by cooldown");
            } else if (random.getAsDouble() * 100 >= definition.chance().at(activation.level())) {
                decision(activation, "denied by chance");
            } else if (!approval.test(activation)) {
                decision(activation, "cancelled by another plugin");
            } else {
                cooldowns.start(definition.cooldownScope(), definition.id(), player, itemId,
                        Math.round(definition.cooldownTicks().at(activation.level())));
                decision(activation, "activated");
                runEffects(activation);
            }
        } catch (RuntimeException | LinkageError error) {
            report(activation, "conditions", error);
        }
    }

    private void runEffects(Activation activation) {
        depth++;
        try {
            for (Binding effect : activation.definition().effects()) {
                EffectType type = types.effects().find(effect.type());
                if (!activation.context().has(type.needs())) {
                    decision(activation, "effect " + type.id() + " skipped, event has no " + type.needs());
                    continue;
                }
                try {
                    type.executor().run(activation, effect);
                } catch (RuntimeException | LinkageError error) {
                    report(activation, "effect " + type.id(), error);
                }
            }
        } finally {
            depth--;
        }
    }

    /**
     * Returns {@code null} when the event lacks what a condition needs. Negating that is still
     * {@code null}, so missing information never activates an enchantment.
     */
    private Boolean evaluate(ConditionNode node, Activation activation) {
        return switch (node) {
            case ConditionNode.All all -> {
                for (ConditionNode child : all.children()) {
                    Boolean result = evaluate(child, activation);
                    if (!Boolean.TRUE.equals(result)) {
                        yield result;
                    }
                }
                yield true;
            }
            case ConditionNode.Any any -> {
                Boolean combined = false;
                for (ConditionNode child : any.children()) {
                    Boolean result = evaluate(child, activation);
                    if (Boolean.TRUE.equals(result)) {
                        yield true;
                    }
                    combined = result == null ? null : combined;
                }
                yield combined;
            }
            case ConditionNode.Not not -> {
                Boolean result = evaluate(not.child(), activation);
                yield result == null ? null : !result;
            }
            case ConditionNode.Check check -> {
                ConditionType type = types.conditions().find(check.binding().type());
                yield activation.context().has(type.needs())
                        ? (Boolean) type.evaluator().test(activation, check.binding())
                        : null;
            }
        };
    }

    private void decision(Activation activation, String outcome) {
        debug.log(() -> activation.context().player().getName() + " " + activation.context().trigger() + " "
                + activation.definition().id() + " " + activation.level() + ": " + outcome);
    }

    /** Limits logging, because a broken effect could otherwise fail on every hit. */
    private void report(Activation activation, String part, Throwable error) {
        long now = System.nanoTime();
        if (now - lastErrorLog < ERROR_LOG_INTERVAL_NANOS) {
            return;
        }
        lastErrorLog = now;
        logger.log(Level.SEVERE, activation.definition().id() + " failed in " + part + " (trigger "
                + activation.context().trigger() + "). Similar errors are hidden for 10 seconds.", error);
    }
}
