package io.github.azenenen.burenchant.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Reads one level of a YAML tree, collecting a problem for every wrong value instead of stopping at
 * the first one. Call {@link #finish} at the end to report unknown keys.
 */
public final class TreeReader {

    private final Map<String, Object> tree;
    private final String file;
    private final String path;
    private final List<ConfigIssue> issues;
    private final Set<String> known = new HashSet<>();

    public TreeReader(Map<String, Object> tree, String file, String path, List<ConfigIssue> issues) {
        this.tree = tree;
        this.file = file;
        this.path = path;
        this.issues = issues;
    }

    /** Copies YAML into plain maps, lists and scalars that can be edited freely. */
    public static Map<String, Object> toTree(ConfigurationSection section) {
        return copyMap(section.getValues(false));
    }

    /** Deep copy with text keys. */
    public static Map<String, Object> copyMap(Map<?, ?> source) {
        Map<String, Object> copy = new LinkedHashMap<>();
        source.forEach((key, value) -> copy.put(String.valueOf(key), copyValue(value)));
        return copy;
    }

    private static Object copyValue(Object value) {
        if (value instanceof ConfigurationSection section) {
            return toTree(section);
        }
        if (value instanceof Map<?, ?> map) {
            return copyMap(map);
        }
        if (value instanceof List<?> list) {
            List<Object> copy = new ArrayList<>();
            list.forEach(element -> copy.add(copyValue(element)));
            return copy;
        }
        return value;
    }

    public void error(String key, String reason) {
        issues.add(ConfigIssue.error(file, pathOf(key), reason));
    }

    public void warning(String key, String reason) {
        issues.add(ConfigIssue.warning(file, pathOf(key), reason));
    }

    /** The raw value, or {@code null}. Marks the key as known. */
    public Object raw(String key) {
        known.add(key);
        return tree.get(key);
    }

    /** @param fallback used when absent; {@code null} makes the value required */
    public String text(String key, String fallback) {
        Object value = raw(key);
        if (value == null) {
            return missing(key, fallback);
        }
        if (value instanceof Map || value instanceof List) {
            error(key, "must be text");
            return fallback;
        }
        return value.toString();
    }

    public int integer(String key, Integer fallback, int min, int max) {
        Object value = raw(key);
        if (value == null) {
            Integer result = missing(key, fallback);
            return result == null ? min : result;
        }
        if (value instanceof Integer number && number >= min && number <= max) {
            return number;
        }
        error(key, "must be a whole number from " + min + " to " + max);
        return fallback == null ? min : fallback;
    }

    public double number(String key, double fallback, double min, double max) {
        Object value = raw(key);
        if (value == null) {
            return fallback;
        }
        if (value instanceof Number number && number.doubleValue() >= min && number.doubleValue() <= max) {
            return number.doubleValue();
        }
        error(key, "must be a number from " + Text.number(min) + " to " + Text.number(max));
        return fallback;
    }

    public boolean bool(String key, boolean fallback) {
        Object value = raw(key);
        if (value == null) {
            return fallback;
        }
        if (value instanceof Boolean flag) {
            return flag;
        }
        error(key, "must be true or false");
        return fallback;
    }

    public <E extends Enum<E>> E choice(String key, Class<E> type, E fallback) {
        String value = text(key, fallback == null ? null : fallback.name());
        if (value != null) {
            try {
                return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException unknown) {
                error(key, "'" + value + "' is unknown; use one of " + Arrays.toString(type.getEnumConstants()));
            }
        }
        return fallback == null ? type.getEnumConstants()[0] : fallback;
    }

    /** An absent list is empty. A single text counts as a list of one. */
    public List<String> texts(String key) {
        Object value = raw(key);
        if (value == null) {
            return List.of();
        }
        if (value instanceof List<?> list) {
            if (list.stream().anyMatch(element -> element == null || element instanceof Map || element instanceof List)) {
                error(key, "must be a list of texts");
                return List.of();
            }
            return list.stream().map(Object::toString).toList();
        }
        if (value instanceof Map) {
            error(key, "must be a list of texts");
            return List.of();
        }
        return List.of(value.toString());
    }

    /** A nested section. An absent one is empty, so that its required values are reported. */
    public TreeReader section(String key) {
        Object value = raw(key);
        if (value != null && !(value instanceof Map)) {
            error(key, "must be a section");
        }
        return new TreeReader(value instanceof Map<?, ?> map ? copyMap(map) : Map.of(), file, pathOf(key), issues);
    }

    /** A list whose elements are sections. */
    public List<TreeReader> sections(String key) {
        Object value = raw(key);
        List<TreeReader> result = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) {
                String name = key + "[" + (i + 1) + "]";
                if (list.get(i) instanceof Map<?, ?> map) {
                    result.add(new TreeReader(copyMap(map), file, pathOf(name), issues));
                } else {
                    error(name, "must be a section");
                }
            }
        } else if (value != null) {
            error(key, "must be a list");
        }
        return result;
    }

    public Set<String> keys() {
        return tree.keySet();
    }

    /** Reports every key that was never read. */
    public void finish() {
        for (String key : tree.keySet()) {
            if (!known.contains(key)) {
                warning(key, "unknown setting, ignored");
            }
        }
    }

    private <V> V missing(String key, V fallback) {
        if (fallback == null) {
            error(key, "is required");
        }
        return fallback;
    }

    private String pathOf(String key) {
        if (key.isEmpty()) {
            return path;
        }
        return path.isEmpty() ? key : path + "." + key;
    }
}
