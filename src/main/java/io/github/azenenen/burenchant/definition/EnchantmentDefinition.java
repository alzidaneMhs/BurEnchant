package io.github.azenenen.burenchant.definition;

import java.util.List;
import java.util.Set;

/**
 * A validated enchantment. Instances never change; editing produces a new one.
 *
 * @param sources           where players can find it in the world, as far as the server allows that
 * @param chance            activation chance in percent
 * @param cooldownTicks     cooldown length, 0 for none
 * @param allowTriggerChain whether this enchantment may be activated by the effect of another one
 */
public record EnchantmentDefinition(
        EnchantmentId id,
        String displayName,
        List<String> description,
        boolean enabled,
        int maxLevel,
        Rarity rarity,
        Category category,
        int priority,
        Set<ObtainSource> sources,
        Targets targets,
        String trigger,
        ScaledValue chance,
        ScaledValue cooldownTicks,
        CooldownScope cooldownScope,
        boolean allowTriggerChain,
        ConditionNode conditions,
        List<Binding> effects,
        Set<EnchantmentId> conflicts) {

    public EnchantmentDefinition {
        description = List.copyOf(description);
        sources = Set.copyOf(sources);
        effects = List.copyOf(effects);
        conflicts = Set.copyOf(conflicts);
    }

    /** Conflicts count in both directions, even if only one definition lists the other. */
    public boolean conflictsWith(EnchantmentDefinition other) {
        return conflicts.contains(other.id) || other.conflicts.contains(id);
    }
}
