package io.github.azenenen.burenchant.engine;

import java.util.List;
import java.util.Set;
import org.bukkit.inventory.EquipmentSlot;

/**
 * @param slots    equipment that is searched for enchantments; empty when the event itself names the item
 * @param provides information this trigger can offer; a target may still be absent for a single event
 */
public record TriggerType(String id, String description, List<EquipmentSlot> slots, Set<ContextKey> provides)
        implements ComponentType {
}
