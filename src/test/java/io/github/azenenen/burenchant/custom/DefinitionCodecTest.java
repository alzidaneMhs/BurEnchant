package io.github.azenenen.burenchant.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.condition.Conditions;
import io.github.azenenen.burenchant.core.ConfigIssue;
import io.github.azenenen.burenchant.core.ConfigurationService;
import io.github.azenenen.burenchant.core.TreeReader;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.effect.Corruption;
import io.github.azenenen.burenchant.effect.Effects;
import io.github.azenenen.burenchant.engine.ComponentTypes;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.trigger.Triggers;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.bukkit.configuration.InvalidConfigurationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockbukkit.mockbukkit.MockBukkit;

class DefinitionCodecTest {

    private static final String VALID = """
            schema-version: 1
            id: t:storm
            display: {name: "&6Storm", description: [One, Two]}
            settings: {max-level: 3, rarity: epic, category: combat, priority: 4}
            targets: {groups: [swords], materials: [MACE]}
            activation:
              trigger: player_attack
              chance: {base: 10, per-level: 5}
              cooldown: {duration-ticks: 60, scope: item}
            conditions:
              any:
                - type: target_is_mob
                - not: {all: [{type: player_is_sneaking, expected: false}]}
            effects:
              - type: ignite
                duration-ticks: {mode: MULTIPLICATIVE, base: 20, per-level: 1.5, max: 100}
              - type: sound
                sound: minecraft:entity.blaze.shoot
            conflicts: [burenchant:inferno]
            """;

    private DefinitionCodec codec;
    private DefinitionManager manager;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        ComponentTypes types = new ComponentTypes();
        Triggers.register(types.triggers());
        Conditions.register(types.conditions());
        Effects.register(types.effects(), new Corruption());
        codec = new DefinitionCodec(types);
        manager = new DefinitionManager(Path.of("unused"), name -> null, codec, new EnchantmentRegistry());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private EnchantmentDefinition read(String yaml, List<ConfigIssue> issues) {
        try {
            return codec.read(TreeReader.toTree(ConfigurationService.parseYaml(yaml)), "test.yml", issues);
        } catch (InvalidConfigurationException exception) {
            throw new AssertionError(exception);
        }
    }

    static Stream<String> builtins() throws IOException {
        return resource("index.txt").lines();
    }

    private static String resource(String name) throws IOException {
        try (InputStream input = DefinitionCodec.class.getResourceAsStream("/enchantments/" + name)) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @ParameterizedTest
    @MethodSource("builtins")
    void builtinIsValidAndSurvivesARoundTrip(String name) throws IOException {
        List<ConfigIssue> issues = new ArrayList<>();
        EnchantmentDefinition definition = read(resource(name + ".yml"), issues);
        assertEquals(List.of(), issues);
        assertEquals("burenchant:" + name, definition.id().toString());
        assertEquals(definition, read(manager.toYaml(definition), issues));
        assertEquals(List.of(), issues);
    }

    @Test
    void allBuiltinsAreListed() throws IOException {
        assertEquals(57, builtins().distinct().count());
    }

    @Test
    void everyFeatureSurvivesARoundTrip() {
        List<ConfigIssue> issues = new ArrayList<>();
        EnchantmentDefinition definition = read(VALID, issues);
        assertEquals(List.of(), issues);
        assertNotNull(definition);
        assertEquals(20, definition.chance().at(3));
        assertEquals(definition, read(manager.toYaml(definition), issues));
        assertEquals(List.of(), issues);
    }

    /** Each case changes one text in the valid file and names the key that must be reported. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            schema-version: 1            | schema-version: 2           | schema-version
            id: t:storm                  | id: storm                   | id
            "&6Storm"                    | ""                          | display.name
            max-level: 3                 | max-level: 0                | settings.max-level
            max-level: 3                 | max-level: 101              | settings.max-level
            rarity: epic                 | rarity: shiny               | settings.rarity
            [swords], materials: [MACE]  | [], materials: [NOT_REAL]   | targets
            [swords]                     | [sords]                     | targets.groups
            trigger: player_attack       | trigger: player_atack       | activation.trigger
            trigger: player_attack       | trigger: passive_tick       | effects[1].type
            {base: 10, per-level: 5}     | 101                         | activation.chance
            {base: 10, per-level: 5}     | {base: 95, per-level: 5}    | activation.chance
            {base: 10, per-level: 5}     | -1                          | activation.chance
            {base: 10, per-level: 5}     | .nan                        | activation.chance
            {base: 10, per-level: 5}     | {per-level: 5}              | activation.chance
            {base: 10, per-level: 5}     | many                        | activation.chance
            duration-ticks: 60           | duration-ticks: -5          | activation.cooldown.duration-ticks
            type: target_is_mob          | type: target_is_mobb        | conditions.any[1].type
            expected: false              | expected: maybe             | conditions.any[2].not.all[1].expected
            type: ignite                 | type: ignited               | effects[1].type
            minecraft:entity.blaze.shoot | "Not A Sound"               | effects[2].sound
            conflicts: [burenchant       | conflicts: ["bad id         | conflicts
            """)
    void mistakeIsReportedWhereItIs(String original, String replacement, String path) {
        String yaml = VALID.replace(original, replacement).replace("[\"bad id:inferno]", "[\"bad id:inferno\"]");
        assertTrue(!yaml.equals(VALID), "case does not change anything");
        List<ConfigIssue> issues = new ArrayList<>();
        assertNull(read(yaml, issues));
        assertTrue(issues.stream().anyMatch(issue -> issue.isError() && issue.path().equals(path)), issues::toString);
    }

    @Test
    void unknownKeysAndMaterialsAreOnlyWarnings() {
        List<ConfigIssue> issues = new ArrayList<>();
        assertNotNull(read(VALID.replace("[MACE]", "[MACE, FUTURE_SWORD]") + "typo: 1\n", issues));
        assertEquals(List.of("test.yml -> targets.materials", "test.yml -> typo"),
                issues.stream().map(ConfigIssue::location).toList());
    }

    @Test
    void blockBreakingEffectsCannotChain() {
        List<ConfigIssue> issues = new ArrayList<>();
        assertNull(read("""
                schema-version: 1
                id: t:dig
                display: {name: Dig}
                settings: {max-level: 1}
                targets: {groups: [PICKAXES]}
                activation: {trigger: block_break, allow-trigger-chain: true}
                effects: [{type: vein_mining, materials: [STONE]}]
                """, issues));
        assertEquals(1, issues.size());
    }

    @Test
    void deeplyNestedConditionsAreRejected() {
        String nested = "{type: target_is_mob}";
        for (int i = 0; i < 50; i++) {
            nested = "{not: " + nested + "}";
        }
        List<ConfigIssue> issues = new ArrayList<>();
        assertNull(read(VALID.replaceAll("(?s)conditions:.*effects:", "conditions: " + nested + "\neffects:"), issues));
        assertTrue(issues.stream().anyMatch(ConfigIssue::isError));
    }

    @Test
    void emptyFileReportsEveryRequiredValue() {
        List<ConfigIssue> issues = new ArrayList<>();
        assertNull(read("{}", issues));
        assertTrue(issues.size() >= 6, issues::toString);
    }
}
