package io.github.azenenen.burenchant.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.core.ConfigurationService.ReloadResult;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigurationServiceTest {

    @TempDir
    Path temporary;
    private Path data;
    private ConfigurationService service;

    @BeforeEach
    void setUp() throws IOException {
        data = temporary.resolve("plugins/BurEnchant");
        service = new ConfigurationService(data, ConfigurationServiceTest::bundled);
    }

    private static InputStream bundled(String name) {
        return ConfigurationService.class.getClassLoader().getResourceAsStream(name);
    }

    private void write(String file, String text) throws IOException {
        Files.createDirectories(data);
        Files.writeString(data.resolve(file), text);
    }

    private String text(MessageKey key) {
        return PlainTextComponentSerializer.plainText().serialize(service.active().messages().render(key));
    }

    @Test
    void createsDefaultFilesThatLoadWithoutIssues() throws IOException {
        assertEquals(List.of(), service.loadInitial());
        assertTrue(Files.exists(data.resolve("config.yml")));
        assertTrue(Files.exists(data.resolve("messages.yml")));
        assertFalse(service.active().settings().debug());
    }

    @Test
    void keepsExistingFiles() throws IOException {
        String custom = "config-version: 1\ndebug: true\n";
        write("config.yml", custom);
        assertEquals(List.of(), service.loadInitial());
        assertTrue(service.active().settings().debug());
        assertEquals(custom, Files.readString(data.resolve("config.yml")));
    }

    /** Files from before a setting existed must behave like a new one. */
    @Test
    void missingSettingsEqualTheIncludedFile() throws IOException {
        PluginSettings included = service.active().settings();
        write("config.yml", "config-version: 1\n");
        service.loadInitial();
        assertEquals(included, service.active().settings());
    }

    @Test
    void brokenFileAtStartupUsesItsDefaultsAndIsNotOverwritten() throws IOException {
        String broken = "debug: [true\n";
        write("config.yml", broken);
        write("messages.yml", "prefix: 'Custom '\n");
        List<ConfigIssue> issues = service.loadInitial();
        assertEquals(1, issues.stream().filter(ConfigIssue::isError).count());
        assertFalse(service.active().settings().debug());
        assertEquals("Custom ", text(MessageKey.PREFIX));
        assertEquals(broken, Files.readString(data.resolve("config.yml")));
    }

    @Test
    void reloadAppliesChanges() throws IOException {
        service.loadInitial();
        write("config.yml", "config-version: 1\ndebug: true\n");
        assertTrue(service.reload().applied());
        assertTrue(service.active().settings().debug());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "debug: [true",
        "just text",
        "config-version: 2\ndebug: true",
        "config-version: one\ndebug: true",
        "debug: true",
        "config-version: 1\ndebug: 'yes'",
        ""
    })
    void failedReloadKeepsEveryActiveValue(String badConfig) throws IOException {
        service.loadInitial();
        PluginConfiguration before = service.active();
        write("config.yml", badConfig);
        write("messages.yml", "prefix: 'Changed '\n");
        ReloadResult result = service.reload();
        assertFalse(result.applied());
        assertTrue(result.issues().stream().anyMatch(ConfigIssue::isError));
        assertSame(before, service.active());
    }

    @Test
    void unknownKeysAndMissingMessagesAreWarnings() throws IOException {
        write("config.yml", "config-version: 1\ndebug: false\ntypo: 1\n");
        write("messages.yml", "help:\n  header: Hi\n  typo: x\n");
        List<ConfigIssue> issues = service.loadInitial();
        assertTrue(issues.stream().noneMatch(ConfigIssue::isError));
        assertTrue(issues.stream().anyMatch(issue -> issue.location().equals("config.yml -> typo")));
        assertTrue(issues.stream().anyMatch(issue -> issue.location().equals("messages.yml -> help.typo")));
        assertEquals("Hi", text(MessageKey.HELP_HEADER));
        assertEquals("Close", text(MessageKey.GUI_CLOSE));
    }

    @Test
    void messageOfWrongTypeIsAnError() throws IOException {
        service.loadInitial();
        write("messages.yml", "prefix: [a, b]\n");
        assertFalse(service.reload().applied());
    }

    @Test
    void acceptsByteOrderMarkAndReportsOtherEncodings() throws IOException {
        service.loadInitial();
        write("config.yml", "\uFEFFconfig-version: 1\ndebug: true\n");
        assertTrue(service.reload().applied());
        assertTrue(service.active().settings().debug());

        Files.write(data.resolve("messages.yml"), "prefix: 'é'".getBytes(StandardCharsets.ISO_8859_1));
        ReloadResult result = service.reload();
        assertFalse(result.applied());
        assertEquals("not saved as UTF-8", result.issues().getFirst().reason());
    }

    @Test
    void placeholderInputIsNotParsedAsFormatting() {
        String rendered = PlainTextComponentSerializer.plainText().serialize(service.active().messages()
                .render(MessageKey.UNKNOWN_COMMAND, Placeholder.unparsed("input", "<red>x"),
                        Placeholder.unparsed("label", "be")));
        assertEquals("Unknown command: <red>x. Try /be help.", rendered);
    }

    @Test
    void missingBundledFileFailsImmediately() {
        assertThrows(IOException.class, () -> new ConfigurationService(data, name -> null));
    }
}
