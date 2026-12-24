package io.github.azenenen.burenchant.definition;

/** Who shares a cooldown. */
public enum CooldownScope {
    /** One enchantment for one player. */
    PLAYER,
    /** One enchantment on one item. */
    ITEM,
    /** One enchantment, shared by all players. */
    ENCHANTMENT,
    /** Every enchantment with this scope, shared by all players. */
    GLOBAL
}
