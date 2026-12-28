package io.github.azenenen.burenchant.definition;

/** Where players can find an enchantment in the world. */
public enum ObtainSource {
    LOOTING("looting"),
    TRADING("trading"),
    ENCHANTING_TABLE("enchanting-table");

    private final String key;

    ObtainSource(String key) {
        this.key = key;
    }

    /** The name in YAML files. */
    public String key() {
        return key;
    }
}
