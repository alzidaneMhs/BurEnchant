package io.github.azenenen.burenchant.custom;

import io.github.azenenen.burenchant.definition.EnchantmentId;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Remembers when each enchantment appeared on this server, in {@code first-seen.yml}. What is there
 * when the file is first written counts as old, or everything would be new after installing the plugin.
 */
final class FirstSeen {

    private final Path file;
    private Map<EnchantmentId, Instant> times = Map.of();

    FirstSeen(Path file) {
        this.file = file;
    }

    /** {@link Instant#EPOCH} for enchantments that have always been there. */
    Instant of(EnchantmentId id) {
        return times.getOrDefault(id, Instant.EPOCH);
    }

    /** Adds enchantments that are not known yet. Those that disappeared stay, their file may just be broken. */
    void update(Collection<EnchantmentId> present) throws IOException {
        boolean first = Files.notExists(file);
        // A damaged file reads as empty. Then everything counts as old again.
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        boolean known = !yaml.getKeys(false).isEmpty();
        Instant now = Instant.now();
        Map<EnchantmentId, Instant> next = new HashMap<>();
        boolean changed = first;
        for (EnchantmentId id : present) {
            String time = yaml.getString(id.toString());
            if (time == null) {
                Instant added = known ? now : Instant.EPOCH;
                yaml.set(id.toString(), added.toString());
                next.put(id, added);
                changed = true;
            } else {
                next.put(id, parse(time));
            }
        }
        times = next;
        if (changed) {
            DefinitionManager.writeSafely(file, yaml.saveToString());
        }
    }

    /** An enchantment that is created again after this is new. */
    void forget(EnchantmentId id) throws IOException {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        yaml.set(id.toString(), null);
        DefinitionManager.writeSafely(file, yaml.saveToString());
    }

    private static Instant parse(String time) {
        try {
            return Instant.parse(time);
        } catch (DateTimeException exception) {
            return Instant.EPOCH;
        }
    }
}
