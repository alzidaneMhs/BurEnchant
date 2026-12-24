package io.github.azenenen.burenchant.engine;

import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import java.util.Map;

/** One enchantment on one item reacting to one event. */
public record Activation(TriggerContext context, EnchantmentDefinition definition, int level, ItemSource source,
                         Map<EnchantmentId, Integer> itemEnchantments) {
}
