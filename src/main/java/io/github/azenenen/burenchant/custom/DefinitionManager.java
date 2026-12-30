package io.github.azenenen.burenchant.custom;

import io.github.azenenen.burenchant.core.ConfigIssue;
import io.github.azenenen.burenchant.core.ConfigurationService;
import io.github.azenenen.burenchant.core.ConfigurationService.ReloadResult;
import io.github.azenenen.burenchant.core.TreeReader;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.definition.Rarity;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.engine.RegisteredEnchantment;
import io.github.azenenen.burenchant.engine.RegistrySnapshot;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Loads, saves and activates definition files. Every change is written to disk first and only then
 * becomes active. Runs on the main thread: the files are small and only touched by administrators.
 */
public final class DefinitionManager {

    private static final String INDEX = "enchantments/index.txt";
    private static final String EXTENSION = ".yml";
    /** Built-in enchantments of earlier versions that must not come back. */
    private static final List<String> REMOVED = List.of("soulbound", "void_walker", "phoenix",
            "frost_nova", "timber");
    private static final Pattern RARITY = Pattern.compile("(?m)^ +rarity: *(\\w+)");
    private static final DateTimeFormatter BACKUP_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private record Candidate(RegistrySnapshot snapshot, List<ConfigIssue> issues) {
        private boolean hasErrors() {
            return issues.stream().anyMatch(ConfigIssue::isError);
        }
    }

    private final Path dataDirectory;
    private final Path builtinDirectory;
    private final Path customDirectory;
    private final Function<String, InputStream> bundledResources;
    private final DefinitionCodec codec;
    private final EnchantmentRegistry registry;
    private final FirstSeen firstSeen;
    private Instant lastLoad;
    private List<ConfigIssue> lastIssues = List.of();

    public DefinitionManager(Path dataDirectory, Function<String, InputStream> bundledResources,
                             DefinitionCodec codec, EnchantmentRegistry registry) {
        this.dataDirectory = dataDirectory;
        this.builtinDirectory = dataDirectory.resolve("enchantments/builtin");
        this.customDirectory = dataDirectory.resolve("enchantments/custom");
        this.bundledResources = bundledResources;
        this.codec = codec;
        this.registry = registry;
        this.firstSeen = new FirstSeen(dataDirectory.resolve("first-seen.yml"));
    }

    /** Time of the last successful load. */
    public Instant lastLoad() {
        return lastLoad;
    }

    /** Problems found by the last load, reload or validation. */
    public List<ConfigIssue> lastIssues() {
        return lastIssues;
    }

    /** Whether the enchantment was added to this server within the last days. */
    public boolean isNew(EnchantmentId id, int days) {
        return firstSeen.of(id).isAfter(Instant.now().minus(Duration.ofDays(days)));
    }

    /** Loads everything that is valid. Files with errors are skipped and reported. */
    public List<ConfigIssue> loadInitial() throws IOException {
        createMissingFiles();
        Candidate candidate = readAll();
        activate(candidate);
        return lastIssues;
    }

    /** Replaces the active enchantments only if no file has an error. */
    public ReloadResult reload() {
        Candidate candidate;
        try {
            createMissingFiles();
            candidate = readAll();
        } catch (IOException exception) {
            lastIssues = List.of(ConfigIssue.error("enchantments", "", "cannot be read: " + exception));
            return new ReloadResult(false, lastIssues);
        }
        if (candidate.hasErrors()) {
            lastIssues = candidate.issues();
            return new ReloadResult(false, candidate.issues());
        }
        activate(candidate);
        return new ReloadResult(true, lastIssues);
    }

    /** Checks the files without changing anything. */
    public List<ConfigIssue> validate() {
        try {
            lastIssues = readAll().issues();
        } catch (IOException exception) {
            lastIssues = List.of(ConfigIssue.error("enchantments", "", "cannot be read: " + exception));
        }
        return lastIssues;
    }

    /** Writes a custom definition, keeping a backup of the file it replaces, and activates it. */
    public void save(EnchantmentDefinition definition) throws IOException {
        RegisteredEnchantment existing = registry.snapshot().find(definition.id()).orElse(null);
        if (existing != null && existing.builtin()) {
            throw new IOException(definition.id() + " is a built-in enchantment");
        }
        Path file = pathFor(definition.id());
        if (Files.exists(file)) {
            backUp(file);
        }
        writeSafely(file, toYaml(definition));
        registry.replace(registry.snapshot().with(new RegisteredEnchantment(definition, file, false)));
        firstSeen.update(ids(registry.snapshot()));
    }

    /** Where {@link #save} writes the enchantment, relative to the plugin folder. */
    public String targetFile(EnchantmentId id) {
        return relative(pathFor(id));
    }

    private Path pathFor(EnchantmentId id) {
        return registry.snapshot().find(id).map(RegisteredEnchantment::file)
                .orElseGet(() -> customDirectory.resolve(fileName(id)));
    }

    public void setEnabled(RegisteredEnchantment entry, boolean enabled) throws IOException {
        setFlag(entry, "settings.enabled", enabled);
    }

    public void setObtainable(RegisteredEnchantment entry, ObtainSource source, boolean obtainable)
            throws IOException {
        setFlag(entry, "obtaining." + source.key(), obtainable);
    }

    /** Changes only this value in the file, so comments and layout stay. */
    private void setFlag(RegisteredEnchantment entry, String path, boolean value) throws IOException {
        YamlConfiguration yaml;
        try {
            yaml = ConfigurationService.parseYaml(Files.readString(entry.file()));
        } catch (InvalidConfigurationException exception) {
            throw new IOException(entry.file().getFileName() + " is not valid YAML", exception);
        }
        yaml.set(path, value);
        String text = yaml.saveToString();
        List<ConfigIssue> issues = new ArrayList<>();
        EnchantmentDefinition changed = codec.read(TreeReader.toTree(yaml), relative(entry.file()), issues);
        if (changed == null || !changed.id().equals(entry.definition().id())) {
            throw new IOException(relative(entry.file()) + " was changed on disk and is not usable: " + issues);
        }
        writeSafely(entry.file(), text);
        registry.replace(registry.snapshot().with(new RegisteredEnchantment(changed, entry.file(), entry.builtin())));
    }

    /** Moves a custom definition to the backups and deactivates it. */
    public void delete(RegisteredEnchantment entry) throws IOException {
        if (entry.builtin()) {
            throw new IOException(entry.definition().id() + " is a built-in enchantment");
        }
        backUp(entry.file());
        Files.deleteIfExists(entry.file());
        registry.replace(registry.snapshot().without(entry.definition().id()));
        firstSeen.forget(entry.definition().id());
    }

    /** Returns the file, relative to the plugin folder. */
    public String export(EnchantmentDefinition definition) throws IOException {
        Path file = dataDirectory.resolve("exports").resolve(fileName(definition.id()));
        writeSafely(file, toYaml(definition));
        return relative(file);
    }

    /** Names of the files that can be imported. */
    public List<String> importable() {
        Path directory = dataDirectory.resolve("imports");
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.map(file -> file.getFileName().toString()).filter(DefinitionManager::isSafeName)
                    .sorted().toList();
        } catch (IOException exception) {
            return List.of();
        }
    }

    /** Reads a file from the {@code imports} folder without activating it. {@code null} on errors. */
    public EnchantmentDefinition readImport(String name, List<ConfigIssue> issues) {
        if (!isSafeName(name)) {
            issues.add(ConfigIssue.error(name, "", "use a plain file name ending in .yml from the imports folder"));
            return null;
        }
        return readFile(dataDirectory.resolve("imports").resolve(name), issues);
    }

    public String toYaml(EnchantmentDefinition definition) {
        YamlConfiguration yaml = new YamlConfiguration();
        codec.toTree(definition).forEach(yaml::set);
        return yaml.saveToString();
    }

    private void activate(Candidate candidate) {
        registry.replace(candidate.snapshot());
        lastIssues = candidate.issues();
        try {
            firstSeen.update(ids(candidate.snapshot()));
        } catch (IOException exception) {
            List<ConfigIssue> issues = new ArrayList<>(lastIssues);
            issues.add(ConfigIssue.warning("first-seen.yml", "", "cannot be written: " + exception));
            lastIssues = List.copyOf(issues);
        }
        lastLoad = Instant.now();
    }

    private static List<EnchantmentId> ids(RegistrySnapshot snapshot) {
        return snapshot.all().stream().map(entry -> entry.definition().id()).toList();
    }

    private void createMissingFiles() throws IOException {
        for (Path directory : List.of(builtinDirectory, customDirectory, dataDirectory.resolve("imports"))) {
            Files.createDirectories(directory);
        }
        for (String name : REMOVED) {
            Path old = builtinDirectory.resolve(name + EXTENSION);
            if (Files.exists(old)) {
                backUp(old);
                Files.delete(old);
            }
        }
        for (String name : readBundled(INDEX).lines().filter(line -> !line.isBlank()).toList()) {
            Path target = builtinDirectory.resolve(name + EXTENSION);
            String bundled = readBundled("enchantments/" + name + EXTENSION);
            if (Files.notExists(target)) {
                writeSafely(target, bundled);
            } else {
                replaceOldRarity(target, bundled);
            }
        }
    }

    /** Gives a built-in file whose rarity no longer exists the new one. Everything else in it stays. */
    private static void replaceOldRarity(Path file, String bundled) throws IOException {
        String text;
        try {
            text = Files.readString(file);
        } catch (CharacterCodingException notUtf8) {
            return; // Reported when the file is loaded.
        }
        Matcher old = RARITY.matcher(text);
        Matcher current = RARITY.matcher(bundled);
        if (old.find() && Rarity.replacing(old.group(1)) != null && current.find()) {
            writeSafely(file, text.substring(0, old.start(1)) + current.group(1) + text.substring(old.end(1)));
        }
    }

    private String readBundled(String name) throws IOException {
        try (InputStream input = bundledResources.apply(name)) {
            if (input == null) {
                throw new FileNotFoundException("Missing from the plugin JAR: " + name);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private Candidate readAll() throws IOException {
        List<ConfigIssue> issues = new ArrayList<>();
        Map<EnchantmentId, RegisteredEnchantment> entries = new LinkedHashMap<>();
        for (Path directory : List.of(builtinDirectory, customDirectory)) {
            for (Path file : yamlFiles(directory)) {
                EnchantmentDefinition definition = readFile(file, issues);
                if (definition == null) {
                    continue;
                }
                RegisteredEnchantment entry =
                        new RegisteredEnchantment(definition, file, directory.equals(builtinDirectory));
                RegisteredEnchantment first = entries.putIfAbsent(definition.id(), entry);
                if (first != null) {
                    issues.add(ConfigIssue.error(relative(file), "id",
                            definition.id() + " is already used by " + relative(first.file())));
                }
            }
        }
        for (RegisteredEnchantment entry : entries.values()) {
            for (EnchantmentId conflict : entry.definition().conflicts()) {
                // Built-in files of earlier versions may still name a removed enchantment.
                if (!entries.containsKey(conflict) && !(entry.builtin() && REMOVED.contains(conflict.key()))) {
                    issues.add(ConfigIssue.warning(relative(entry.file()), "conflicts",
                            conflict + " does not exist"));
                }
            }
        }
        return new Candidate(new RegistrySnapshot(entries.values()), List.copyOf(issues));
    }

    private static List<Path> yamlFiles(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .filter(file -> file.getFileName().toString().endsWith(EXTENSION))
                    .sorted().toList();
        }
    }

    private EnchantmentDefinition readFile(Path file, List<ConfigIssue> issues) {
        try {
            YamlConfiguration yaml = ConfigurationService.parseYaml(Files.readString(file));
            return codec.read(TreeReader.toTree(yaml), relative(file), issues);
        } catch (InvalidConfigurationException exception) {
            issues.add(ConfigIssue.error(relative(file), "", "invalid YAML: " + exception.getMessage()));
        } catch (IOException exception) {
            issues.add(ConfigIssue.error(relative(file), "", "cannot be read as UTF-8: " + exception));
        }
        return null;
    }

    private void backUp(Path file) throws IOException {
        Path directory = Files.createDirectories(dataDirectory.resolve("backups"));
        String time = LocalDateTime.now().format(BACKUP_TIME);
        Files.copy(file, directory.resolve(time + "-" + file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
    }

    /** Writes a temporary file first, so a crash never leaves a half-written definition. */
    static void writeSafely(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temporary, text);
        try {
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private String relative(Path file) {
        return dataDirectory.relativize(file).toString().replace('\\', '/');
    }

    /** ID parts only contain a-z, 0-9, _ and -, so the name cannot leave the folder. */
    private static String fileName(EnchantmentId id) {
        return id.namespace() + "." + id.key() + EXTENSION;
    }

    private static boolean isSafeName(String name) {
        return name.matches("[A-Za-z0-9_-]+(\\.[A-Za-z0-9_-]+)*\\.yml");
    }
}
