package io.github.azenenen.burenchant.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.core.ConfigIssue;
import io.github.azenenen.burenchant.custom.DefinitionCodec;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.item.EnchantmentItems;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class EnchantmentEngineTest {

    private final ComponentTypes types = new ComponentTypes();
    private final EnchantmentRegistry registry = new EnchantmentRegistry();
    private final EnchantmentItems items = new EnchantmentItems(registry);
    private final List<String> executed = new ArrayList<>();
    private final List<String> decisions = new ArrayList<>();
    private long now;
    private double roll;
    private boolean approved = true;
    private PlayerMock player;
    private EnchantmentEngine engine;

    @BeforeEach
    void setUp() {
        player = MockBukkit.mock().addPlayer();
        types.triggers().register(new TriggerType("hit", "", List.of(EquipmentSlot.HAND, EquipmentSlot.FEET),
                Set.of(ContextKey.TARGET, ContextKey.BLOCK)));
        types.conditions().register(new ConditionType("needs_target", "", Set.of(ContextKey.TARGET), List.of(),
                (activation, settings) -> true));
        types.conditions().register(new ConditionType("yes", "", Set.of(), List.of(), (activation, settings) -> true));
        types.effects().register(new EffectType("record", "", Set.of(), List.of(), false, (activation, settings) ->
                executed.add(activation.definition().id().key() + activation.level())));
        types.effects().register(new EffectType("activating", "", Set.of(), List.of(), false,
                (activation, settings) -> executed.add("activating " + engine.isActivating())));
        types.effects().register(new EffectType("fail", "", Set.of(), List.of(), false, (activation, settings) -> {
            throw new IllegalStateException("expected by the test");
        }));
        types.effects().register(new EffectType("again", "", Set.of(), List.of(), false,
                (activation, settings) -> fire()));
        types.effects().register(new EffectType("dig", "", Set.of(ContextKey.BLOCK), List.of(), true,
                (activation, settings) -> executed.add("dig")));
        Logger quiet = Logger.getAnonymousLogger();
        quiet.setUseParentHandlers(false);
        engine = new EnchantmentEngine(types, registry, new CooldownService(() -> now), () -> roll,
                activation -> approved, message -> decisions.add(message.get()), quiet);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static Map<String, Object> tree(String key, String... effects) {
        Map<String, Object> tree = new LinkedHashMap<>();
        tree.put("schema-version", 1);
        tree.put("id", "t:" + key);
        tree.put("display", Map.of("name", key));
        tree.put("settings", new LinkedHashMap<>(Map.of("max-level", 3)));
        tree.put("targets", Map.of("groups", List.of("SWORDS", "BOOTS")));
        tree.put("activation", new LinkedHashMap<>(Map.of("trigger", "hit")));
        tree.put("effects", java.util.Arrays.stream(effects).map(type -> Map.of("type", type)).toList());
        return tree;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> with(Map<String, Object> tree, String section, String key, Object value) {
        ((Map<String, Object>) tree.get(section)).put(key, value);
        return tree;
    }

    /** Loads the definitions and puts all of them on a sword in the player's hand. */
    @SafeVarargs
    private void hold(Map<String, Object>... trees) {
        List<RegisteredEnchantment> entries = new ArrayList<>();
        for (Map<String, Object> tree : trees) {
            List<ConfigIssue> issues = new ArrayList<>();
            EnchantmentDefinition definition = new DefinitionCodec(types).read(tree, "test", issues);
            assertTrue(issues.isEmpty(), issues::toString);
            entries.add(new RegisteredEnchantment(definition, Path.of("test"), false));
        }
        registry.replace(new RegistrySnapshot(entries));
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        for (RegisteredEnchantment entry : entries) {
            if (entry.definition().enabled()) {
                sword = items.apply(sword, entry.definition(), 2).item();
            }
        }
        player.getInventory().setItemInMainHand(sword);
    }

    private void fire() {
        engine.fire(new TriggerContext("hit", player));
    }

    @Test
    void runsInOrderOfPriorityThenId() {
        hold(tree("b", "record"), tree("a", "record"), with(tree("z", "record"), "settings", "priority", 5));
        fire();
        assertEquals(List.of("z2", "a2", "b2"), executed);
    }

    @Test
    void tellsWhetherAnEffectIsRunning() {
        hold(tree("a", "activating", "fail"));
        fire();
        assertEquals(List.of("activating true"), executed);
        assertFalse(engine.isActivating());
    }

    @Test
    void chanceIsComparedInPercent() {
        hold(with(tree("a", "record"), "activation", "chance", 25));
        roll = 0.25;
        fire();
        assertEquals(List.of(), executed);
        roll = 0.2499;
        fire();
        assertEquals(List.of("a2"), executed);
    }

    @Test
    void zeroChanceNeverAndFullChanceAlwaysActivates() {
        hold(with(tree("never", "record"), "activation", "chance", 0), tree("always", "record"));
        roll = 0;
        fire();
        roll = Math.nextDown(1.0);
        fire();
        assertEquals(List.of("always2", "always2"), executed);
    }

    @Test
    void cooldownStartsOnlyWhenActivated() {
        Map<String, Object> tree = with(tree("a", "record"), "activation", "chance", 50);
        hold(with(tree, "activation", "cooldown", Map.of("duration-ticks", 20)));
        roll = 0.9;
        fire();
        roll = 0;
        fire();
        fire();
        assertEquals(1, executed.size());
        now += 1_000_000_000L;
        fire();
        assertEquals(2, executed.size());
        assertTrue(decisions.stream().anyMatch(line -> line.endsWith("denied by cooldown")));
        assertTrue(decisions.stream().anyMatch(line -> line.endsWith("denied by chance")));
    }

    @Test
    void cancelledActivationDoesNotStartTheCooldown() {
        hold(with(tree("a", "record"), "activation", "cooldown", Map.of("duration-ticks", 20)));
        approved = false;
        fire();
        approved = true;
        fire();
        assertEquals(List.of("a2"), executed);
    }

    @Test
    void missingContextNeverActivatesEvenWhenNegated() {
        Map<String, Object> plain = tree("plain", "record");
        plain.put("conditions", Map.of("type", "needs_target"));
        Map<String, Object> negated = tree("negated", "record");
        negated.put("conditions", Map.of("not", Map.of("any", List.of(Map.of("type", "needs_target")))));
        Map<String, Object> either = tree("either", "record");
        either.put("conditions", Map.of("any", List.of(Map.of("type", "needs_target"), Map.of("type", "yes"))));
        hold(plain, negated, either);
        fire();
        assertEquals(List.of("either2"), executed);
    }

    @Test
    void failingEffectStopsNothingElse() {
        hold(tree("a", "fail", "record"), tree("b", "record"));
        fire();
        assertEquals(List.of("a2", "b2"), executed);
    }

    @Test
    void effectWithoutItsContextIsSkipped() {
        hold(tree("a", "dig", "record"));
        fire();
        assertEquals(List.of("a2"), executed);
    }

    @Test
    void chainsAreOffByDefaultAndLimitedOtherwise() {
        hold(tree("a", "record", "again"));
        fire();
        assertEquals(1, executed.size());

        executed.clear();
        hold(with(tree("a", "record", "again"), "activation", "allow-trigger-chain", true));
        fire();
        assertEquals(EnchantmentEngine.MAX_CHAIN_DEPTH, executed.size());
    }

    @Test
    void disabledDefinitionsAreNotIndexed() {
        hold(tree("a", "record"));
        registry.replace(new RegistrySnapshot(registry.snapshot().all().stream().map(entry -> {
            EnchantmentDefinition d = entry.definition();
            return new RegisteredEnchantment(new EnchantmentDefinition(d.id(), d.displayName(), d.description(), false,
                    d.maxLevel(), d.rarity(), d.category(), d.priority(), d.sources(), d.targets(), d.trigger(), d.chance(),
                    d.cooldownTicks(), d.cooldownScope(), d.allowTriggerChain(), d.conditions(), d.effects(),
                    d.conflicts()), entry.file(), false);
        }).toList()));
        fire();
        assertEquals(List.of(), executed);
    }

    @Test
    void armorOnlyCountsWhileWorn() {
        hold(tree("a", "record"));
        ItemStack boots = items.apply(new ItemStack(Material.IRON_BOOTS),
                registry.snapshot().all().iterator().next().definition(), 1).item();
        player.getInventory().setItemInMainHand(boots);
        fire();
        assertEquals(List.of(), executed);
        player.getInventory().setBoots(boots);
        fire();
        assertEquals(List.of("a1"), executed);
    }

    @Test
    void duplicateIdsAreRejected() {
        hold(tree("a", "record"));
        RegisteredEnchantment entry = registry.snapshot().all().iterator().next();
        assertThrows(IllegalArgumentException.class, () -> new RegistrySnapshot(List.of(entry, entry)));
        assertThrows(IllegalArgumentException.class,
                () -> types.triggers().register(types.triggers().find("hit")));
    }
}
