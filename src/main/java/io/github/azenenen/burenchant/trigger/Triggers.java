package io.github.azenenen.burenchant.trigger;

import static io.github.azenenen.burenchant.engine.ContextKey.BLOCK;
import static io.github.azenenen.burenchant.engine.ContextKey.CANCEL;
import static io.github.azenenen.burenchant.engine.ContextKey.DAMAGE;
import static io.github.azenenen.burenchant.engine.ContextKey.DROPS;
import static io.github.azenenen.burenchant.engine.ContextKey.DURABILITY;
import static io.github.azenenen.burenchant.engine.ContextKey.EXPERIENCE;
import static io.github.azenenen.burenchant.engine.ContextKey.HOOK;
import static io.github.azenenen.burenchant.engine.ContextKey.ITEM_LOSS;
import static io.github.azenenen.burenchant.engine.ContextKey.TARGET;

import io.github.azenenen.burenchant.engine.ContextKey;
import io.github.azenenen.burenchant.engine.TriggerType;
import io.github.azenenen.burenchant.engine.TypeRegistry;
import java.util.List;
import java.util.Set;
import org.bukkit.inventory.EquipmentSlot;

/** Built-in triggers. The listeners in this package fire them. */
public final class Triggers {

    static final String PLAYER_ATTACK = "player_attack";
    static final String CRITICAL_HIT = "critical_hit";
    static final String ENTITY_KILL = "entity_kill";
    static final String PLAYER_DAMAGED = "player_damaged";
    static final String PLAYER_FALL = "player_fall";
    static final String PLAYER_BURN = "player_burn";
    static final String PLAYER_FREEZE = "player_freeze";
    static final String FATAL_DAMAGE = "fatal_damage";
    static final String PROJECTILE_LAUNCH = "projectile_launch";
    static final String PROJECTILE_HIT = "projectile_hit";
    static final String BLOCK_BREAK = "block_break";
    static final String BLOCK_DROPS = "block_drops";
    static final String BLOCK_PLACE = "block_place";
    static final String BLOCK_DAMAGE = "block_damage";
    static final String PLAYER_JUMP = "player_jump";
    static final String PLAYER_SNEAK = "player_sneak";
    static final String PLAYER_SPRINT = "player_sprint";
    static final String PLAYER_INTERACT = "player_interact";
    static final String PLAYER_DEATH = "player_death";
    static final String PLAYER_RESPAWN = "player_respawn";
    static final String PLAYER_REGAIN_HEALTH = "player_regain_health";
    static final String FOOD_LEVEL_CHANGE = "food_level_change";
    static final String HARMFUL_EFFECT = "harmful_effect";
    static final String ITEM_HELD = "item_held";
    static final String ITEM_CONSUMED = "item_consumed";
    static final String ITEM_DURABILITY_CHANGE = "item_durability_change";
    static final String ITEM_PICKUP = "item_pickup";
    static final String ITEM_DEATH_DROP = "item_death_drop";
    static final String FISHING_CAST = "fishing_cast";
    static final String FISH_CAUGHT = "fish_caught";
    static final String ENTITY_REELED = "entity_reeled";
    static final String PASSIVE_TICK = "passive_tick";

    private static final List<EquipmentSlot> HAND = List.of(EquipmentSlot.HAND);
    private static final List<EquipmentSlot> ARMOR =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final List<EquipmentSlot> WORN = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFF_HAND);
    private static final List<EquipmentSlot> ALL = List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final List<EquipmentSlot> FROM_EVENT = List.of();

    private Triggers() {
    }

    public static void register(TypeRegistry<TriggerType> registry) {
        add(registry, PLAYER_ATTACK, "You hit a living entity in melee", HAND, TARGET, DAMAGE);
        add(registry, CRITICAL_HIT, "You land a critical melee hit", HAND, TARGET, DAMAGE);
        add(registry, ENTITY_KILL, "You kill a living entity", HAND, TARGET, DROPS, EXPERIENCE);
        add(registry, PLAYER_DAMAGED, "You take damage; the target is the attacker, if any", WORN, TARGET, DAMAGE);
        add(registry, PLAYER_FALL, "You take fall damage", ARMOR, DAMAGE);
        add(registry, PLAYER_BURN, "You take fire or lava damage", ARMOR, DAMAGE);
        add(registry, PLAYER_FREEZE, "You take freezing damage", ARMOR, DAMAGE);
        add(registry, FATAL_DAMAGE, "You take damage that would kill you", WORN, TARGET, DAMAGE, CANCEL);
        add(registry, PROJECTILE_LAUNCH, "You launch a projectile with the item", HAND);
        add(registry, PROJECTILE_HIT, "A projectile from the item hits", HAND, TARGET);
        add(registry, BLOCK_BREAK, "You break a block", HAND, BLOCK, EXPERIENCE);
        add(registry, BLOCK_DROPS, "A block you broke drops items", HAND, BLOCK, DROPS);
        add(registry, BLOCK_PLACE, "You place a block", HAND, BLOCK);
        add(registry, BLOCK_DAMAGE, "You start breaking a block", HAND, BLOCK);
        add(registry, PLAYER_JUMP, "You jump", ARMOR);
        add(registry, PLAYER_SNEAK, "You start sneaking", ARMOR);
        add(registry, PLAYER_SPRINT, "You start sprinting", ARMOR);
        add(registry, PLAYER_INTERACT, "You right-click with the item", HAND);
        add(registry, PLAYER_DEATH, "You die", ALL);
        add(registry, PLAYER_RESPAWN, "You respawn", ALL);
        add(registry, PLAYER_REGAIN_HEALTH, "You regain health", ARMOR);
        add(registry, FOOD_LEVEL_CHANGE, "You get hungrier", ARMOR, CANCEL);
        add(registry, HARMFUL_EFFECT, "You receive a harmful potion effect", ARMOR, CANCEL);
        add(registry, ITEM_HELD, "You switch to the item", FROM_EVENT);
        add(registry, ITEM_CONSUMED, "You eat or drink the item", FROM_EVENT);
        add(registry, ITEM_DURABILITY_CHANGE, "The item loses durability", FROM_EVENT, DURABILITY);
        add(registry, ITEM_PICKUP, "You pick up an item while holding this one", HAND);
        add(registry, ITEM_DEATH_DROP, "The item is about to drop because you died", FROM_EVENT, ITEM_LOSS);
        add(registry, FISHING_CAST, "You cast the fishing rod", FROM_EVENT, HOOK);
        add(registry, FISH_CAUGHT, "You catch something while fishing", FROM_EVENT, DROPS, EXPERIENCE);
        add(registry, ENTITY_REELED, "You reel in a living entity with the fishing rod", FROM_EVENT, TARGET);
        add(registry, PASSIVE_TICK, "Repeats while the item is worn or held", ALL);
    }

    private static void add(TypeRegistry<TriggerType> registry, String id, String description,
                            List<EquipmentSlot> slots, ContextKey... provides) {
        registry.register(new TriggerType(id, description, slots, Set.of(provides)));
    }
}
