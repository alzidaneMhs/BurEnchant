package io.github.azenenen.burenchant.definition;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A condition or effect type together with its validated settings. Values are {@link ScaledValue},
 * {@link Boolean}, {@link String} or a list of strings. Every declared parameter is present.
 */
public record Binding(String type, Map<String, Object> values) {

    public Binding {
        values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public double number(String name, int level) {
        return ((ScaledValue) values.get(name)).at(level);
    }

    /** Rounds to the nearest whole number. */
    public int integer(String name, int level) {
        return (int) Math.round(number(name, level));
    }

    public boolean bool(String name) {
        return (Boolean) values.get(name);
    }

    public String text(String name) {
        return (String) values.get(name);
    }

    @SuppressWarnings("unchecked")
    public List<String> list(String name) {
        return (List<String>) values.get(name);
    }
}
