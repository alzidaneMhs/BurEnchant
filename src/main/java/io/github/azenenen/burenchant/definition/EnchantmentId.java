package io.github.azenenen.burenchant.definition;

import java.util.Locale;

/** Stable identifier in the form {@code namespace:key}. Input is normalised to lower case. */
public record EnchantmentId(String namespace, String key) implements Comparable<EnchantmentId> {

    public static final String DEFAULT_NAMESPACE = "burenchant";

    private static final int MAX_LENGTH = 64;

    public EnchantmentId {
        if (!isValid(namespace) || !isValid(key)) {
            throw new IllegalArgumentException("'" + namespace + ":" + key
                    + "' is not a valid ID; use namespace:key with a-z, 0-9, _ and -");
        }
    }

    /** Written out instead of a pattern, because every item that is looked at passes here. */
    private static boolean isValid(String part) {
        for (int i = 0; i < part.length(); i++) {
            char c = part.charAt(i);
            if ((c < 'a' || c > 'z') && (c < '0' || c > '9') && c != '_' && c != '-') {
                return false;
            }
        }
        return !part.isEmpty() && part.length() <= MAX_LENGTH;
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
        return namespace.equals(other.namespace) ? key.compareTo(other.key)
                : toString().compareTo(other.toString());
    }

    @Override
    public String toString() {
        return namespace + ":" + key;
    }
}
