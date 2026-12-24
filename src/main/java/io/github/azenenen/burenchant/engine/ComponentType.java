package io.github.azenenen.burenchant.engine;

/** Anything that YAML refers to by a snake_case ID. */
public interface ComponentType {
    String id();

    String description();
}
