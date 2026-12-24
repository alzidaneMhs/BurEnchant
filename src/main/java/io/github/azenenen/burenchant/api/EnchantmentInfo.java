package io.github.azenenen.burenchant.api;

import org.bukkit.NamespacedKey;

/** @param displayName plain text without colors */
public record EnchantmentInfo(NamespacedKey id, String displayName, int maxLevel, String rarity, String category,
                              boolean enabled) {
}
