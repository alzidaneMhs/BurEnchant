package io.github.azenenen.burenchant.engine;

/** Information a trigger can offer and a condition or effect can need. */
public enum ContextKey {
    /** Another living entity: the victim of an attack or the attacker of the player. */
    TARGET,
    /** Changeable damage. */
    DAMAGE,
    BLOCK,
    /** Changeable list of dropped items. */
    DROPS,
    /** Changeable experience reward. */
    EXPERIENCE,
    /** Changeable durability loss. */
    DURABILITY,
    /** What happened can be prevented. */
    CANCEL,
    /** The item is about to be lost on death. */
    ITEM_LOSS,
    /** The fishing hook that was just cast. */
    HOOK
}
