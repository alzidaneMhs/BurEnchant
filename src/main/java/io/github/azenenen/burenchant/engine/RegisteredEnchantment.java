package io.github.azenenen.burenchant.engine;

import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import java.nio.file.Path;

/** A definition and the file it came from. */
public record RegisteredEnchantment(EnchantmentDefinition definition, Path file, boolean builtin) {
}
