package io.github.azenenen.burenchant.definition;

import java.util.Locale;
import java.util.regex.Pattern;

/** Stable identifier in the form {@code namespace:key}. Input is normalised to lower case. */
public record EnchantmentId(String namespace, String key) implements Comparable<EnchantmentId> {

    public static final String DEFAULT_NAMESPACE = "burenchant";

    private static final Pattern PART = Pattern.compile("[a-z0-9_-]{1,64}");

    public EnchantmentId {
        if (!PART.matcher(namespace).matches() || !PART.matcher(key).matches()) {
            throw new IllegalArgumentException("'" + namespace + ":" + key
                    + "' is not a valid ID; use namespace:key with a-z, 0-9, _ and -");
        }
    }

    /** Parses a full {@code namespace:key}. */
    public static EnchantmentId parse(String text) {
        String[] parts = text.trim().toLowerCase(Locale.ROOT).split(":", -1);
        if (parts.length != 2) {
            throw new IllegalArgumentException("'" + text + "' is not a valid ID; use namespace:key");
        }
        return new EnchantmentId(parts[0], parts[1]);
    }

    /** Like {@link #parse}, but a missing namespace means {@code burenchant}. For typed commands. */
    public static EnchantmentId parseWithDefault(String text) {
        return parse(text.contains(":") ? text : DEFAULT_NAMESPACE + ":" + text);
    }

    @Override
    public int compareTo(EnchantmentId other) {
        return toString().compareTo(other.toString());
    }

    @Override
    public String toString() {
        return namespace + ":" + key;
    }
}
