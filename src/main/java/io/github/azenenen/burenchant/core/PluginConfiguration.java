package io.github.azenenen.burenchant.core;

/** One consistent set of configuration values. Replaced as a whole on reload. */
public record PluginConfiguration(PluginSettings settings, Messages messages) {
}
