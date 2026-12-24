package io.github.azenenen.burenchant.engine;

import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Immutable set of enchantments with a trigger index. */
public final class RegistrySnapshot {

    /** Higher priority first, then by ID, so that the order never depends on file or hash order. */
    private static final Comparator<EnchantmentDefinition> ORDER =
            Comparator.comparingInt(EnchantmentDefinition::priority).reversed()
                    .thenComparing(EnchantmentDefinition::id);

    public static final RegistrySnapshot EMPTY = new RegistrySnapshot(List.of());

    private final Map<EnchantmentId, RegisteredEnchantment> byId;
    private final Map<String, List<EnchantmentDefinition>> enabledByTrigger;

    /** @throws IllegalArgumentException if two entries have the same ID */
    public RegistrySnapshot(Collection<RegisteredEnchantment> entries) {
        Map<EnchantmentId, RegisteredEnchantment> ids = new TreeMap<>();
        Map<String, List<EnchantmentDefinition>> triggers = new HashMap<>();
        for (RegisteredEnchantment entry : entries) {
            EnchantmentDefinition definition = entry.definition();
            if (ids.putIfAbsent(definition.id(), entry) != null) {
                throw new IllegalArgumentException("Duplicate enchantment ID: " + definition.id());
            }
            if (definition.enabled()) {
                triggers.computeIfAbsent(definition.trigger(), key -> new ArrayList<>()).add(definition);
            }
        }
        triggers.replaceAll((trigger, definitions) -> definitions.stream().sorted(ORDER).toList());
        byId = Collections.unmodifiableMap(ids);
        enabledByTrigger = Map.copyOf(triggers);
    }

    public Collection<RegisteredEnchantment> all() {
        return byId.values();
    }

    public Optional<RegisteredEnchantment> find(EnchantmentId id) {
        return Optional.ofNullable(byId.get(id));
    }

    public Optional<EnchantmentDefinition> definition(EnchantmentId id) {
        return find(id).map(RegisteredEnchantment::definition);
    }

    /** Enabled enchantments for a trigger, in execution order. */
    public List<EnchantmentDefinition> forTrigger(String trigger) {
        return enabledByTrigger.getOrDefault(trigger, List.of());
    }

    /** A copy with one entry added or replaced. */
    public RegistrySnapshot with(RegisteredEnchantment entry) {
        Map<EnchantmentId, RegisteredEnchantment> changed = new HashMap<>(byId);
        changed.put(entry.definition().id(), entry);
        return new RegistrySnapshot(changed.values());
    }

    public RegistrySnapshot without(EnchantmentId id) {
        return new RegistrySnapshot(all().stream().filter(entry -> !entry.definition().id().equals(id)).toList());
    }
}
