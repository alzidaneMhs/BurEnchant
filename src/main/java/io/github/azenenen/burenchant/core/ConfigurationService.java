package io.github.azenenen.burenchant.core;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Owns the active configuration. A candidate is read and validated completely before it replaces
 * the active one, so a broken file never leaves the plugin half configured.
 *
 * <p>Files are read on the calling thread. They are tiny and only read at startup and on an
 * explicit reload command.
 */
public final class ConfigurationService {

    static final String CONFIG_FILE = "config.yml";
    static final String MESSAGES_FILE = "messages.yml";

    private final Path dataDirectory;
    private final Function<String, InputStream> bundledResources;
    private final PluginConfiguration defaults;
    private volatile PluginConfiguration active;

    /**
     * @param bundledResources opens a file packaged in the plugin JAR, or returns {@code null}
     * @throws IOException if the bundled files are missing or invalid, which means a broken build
     */
    public ConfigurationService(Path dataDirectory, Function<String, InputStream> bundledResources)
            throws IOException {
        this.dataDirectory = dataDirectory;
        this.bundledResources = bundledResources;
        this.defaults = readDefaults();
        this.active = defaults;
    }

    public PluginConfiguration active() {
        return active;
    }

    /**
     * Creates missing files and loads the configuration. A file with errors is left untouched and
     * its built-in defaults are used instead.
     *
     * @throws IOException if the data directory or a default file cannot be created
     */
    public List<ConfigIssue> loadInitial() throws IOException {
        createMissingFiles();
        List<ConfigIssue> settingsIssues = new ArrayList<>();
        PluginSettings settings = readSettings(settingsIssues);
        List<ConfigIssue> messagesIssues = new ArrayList<>();
        Messages messages = readMessages(messagesIssues);

        active = new PluginConfiguration(
                hasErrors(settingsIssues) ? defaults.settings() : settings,
                hasErrors(messagesIssues) ? defaults.messages() : messages);

        List<ConfigIssue> issues = new ArrayList<>(settingsIssues);
        issues.addAll(messagesIssues);
        return List.copyOf(issues);
    }

    /** Reloads from disk. The active configuration only changes when no file has an error. */
    public ReloadResult reload() {
        List<ConfigIssue> issues = new ArrayList<>();
        try {
            createMissingFiles();
        } catch (IOException exception) {
            issues.add(ConfigIssue.error(dataDirectory.toString(), "", "cannot create files: " + exception));
            return new ReloadResult(false, issues);
        }
        PluginSettings settings = readSettings(issues);
        Messages messages = readMessages(issues);
        if (hasErrors(issues)) {
            return new ReloadResult(false, issues);
        }
        active = new PluginConfiguration(settings, messages);
        return new ReloadResult(true, issues);
    }

    /** Undoes a reload whose other parts failed. */
    void restore(PluginConfiguration previous) {
        active = previous;
    }

    private PluginConfiguration readDefaults() throws IOException {
        List<ConfigIssue> issues = new ArrayList<>();
        PluginSettings settings =
                PluginSettings.parse(parseBundled(CONFIG_FILE), CONFIG_FILE, issues);
        Messages messages =
                Messages.parse(parseBundled(MESSAGES_FILE), MESSAGES_FILE, null, issues);
        if (!issues.isEmpty()) {
            throw new IOException("Bundled configuration is invalid: " + issues);
        }
        return new PluginConfiguration(settings, messages);
    }

    private YamlConfiguration parseBundled(String file) throws IOException {
        try (InputStream input = openBundled(file)) {
            return parseYaml(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (InvalidConfigurationException exception) {
            throw new IOException("Bundled " + file + " is not valid YAML", exception);
        }
    }

    private InputStream openBundled(String file) throws IOException {
        InputStream input = bundledResources.apply(file);
        if (input == null) {
            throw new FileNotFoundException("Missing from the plugin JAR: " + file);
        }
        return input;
    }

    private void createMissingFiles() throws IOException {
        Files.createDirectories(dataDirectory);
        for (String file : List.of(CONFIG_FILE, MESSAGES_FILE)) {
            Path target = dataDirectory.resolve(file);
            if (Files.notExists(target)) {
                try (InputStream input = openBundled(file)) {
                    Files.copy(input, target);
                }
            }
        }
    }

    private PluginSettings readSettings(List<ConfigIssue> issues) {
        YamlConfiguration yaml = readFile(CONFIG_FILE, issues);
        return yaml == null ? null : PluginSettings.parse(yaml, CONFIG_FILE, issues);
    }

    private Messages readMessages(List<ConfigIssue> issues) {
        YamlConfiguration yaml = readFile(MESSAGES_FILE, issues);
        return yaml == null ? null : Messages.parse(yaml, MESSAGES_FILE, defaults.messages(), issues);
    }

    /** Returns {@code null} after recording an error when the file cannot be read or parsed. */
    private YamlConfiguration readFile(String file, List<ConfigIssue> issues) {
        try {
            return parseYaml(Files.readString(dataDirectory.resolve(file)));
        } catch (InvalidConfigurationException exception) {
            issues.add(ConfigIssue.error(file, "", "invalid YAML: " + exception.getMessage()));
        } catch (CharacterCodingException exception) {
            issues.add(ConfigIssue.error(file, "", "not saved as UTF-8"));
        } catch (IOException exception) {
            issues.add(ConfigIssue.error(file, "", "cannot be read: " + exception));
        }
        return null;
    }

    /** Parses YAML text, accepting a leading byte order mark. */
    public static YamlConfiguration parseYaml(String text) throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        // Some Windows editors put a byte order mark in front of UTF-8 text.
        yaml.loadFromString(text.startsWith("\uFEFF") ? text.substring(1) : text);
        return yaml;
    }

    private static boolean hasErrors(List<ConfigIssue> issues) {
        return issues.stream().anyMatch(ConfigIssue::isError);
    }

    /** @param applied whether the new configuration became active */
    public record ReloadResult(boolean applied, List<ConfigIssue> issues) {
        public ReloadResult {
            issues = List.copyOf(issues);
        }
    }
}
