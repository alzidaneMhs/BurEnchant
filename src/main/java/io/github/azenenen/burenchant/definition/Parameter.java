package io.github.azenenen.burenchant.definition;

import java.util.List;
import java.util.function.Predicate;

/**
 * Describes one setting of a condition or effect. The YAML reader, the validator and the GUI editor
 * all work from this description.
 *
 * @param defaultValue used when the setting is absent; {@code null} makes the setting required
 * @param choices      allowed values of a {@link Type#CHOICE}
 * @param valid        checks one text, or one element of a {@link Type#LIST}
 */
public record Parameter(String name, Type type, Object defaultValue, double min, double max,
                        List<String> choices, Predicate<String> valid) {

    public enum Type { NUMBER, INTEGER, BOOLEAN, TEXT, CHOICE, LIST }

    public static Parameter number(String name, Double defaultValue, double min, double max) {
        return new Parameter(name, Type.NUMBER, scaled(defaultValue), min, max, List.of(), text -> true);
    }

    public static Parameter integer(String name, Integer defaultValue, int min, int max) {
        return new Parameter(name, Type.INTEGER,
                defaultValue == null ? null : ScaledValue.fixed(defaultValue), min, max, List.of(), text -> true);
    }

    public static Parameter bool(String name, boolean defaultValue) {
        return new Parameter(name, Type.BOOLEAN, defaultValue, 0, 0, List.of(), text -> true);
    }

    public static Parameter text(String name, String defaultValue, Predicate<String> valid) {
        return new Parameter(name, Type.TEXT, defaultValue, 0, 0, List.of(), valid);
    }

    public static Parameter choice(String name, String defaultValue, String... choices) {
        return new Parameter(name, Type.CHOICE, defaultValue, 0, 0, List.of(choices), text -> true);
    }

    public static Parameter list(String name, List<String> defaultValue, Predicate<String> valid) {
        return new Parameter(name, Type.LIST, defaultValue, 0, 0, List.of(), valid);
    }

    public boolean required() {
        return defaultValue == null;
    }

    private static ScaledValue scaled(Double value) {
        return value == null ? null : ScaledValue.fixed(value);
    }
}
