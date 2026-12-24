package io.github.azenenen.burenchant.engine;

import java.util.Objects;

/** Holds the active snapshot. Replacing it is a single reference write. */
public final class EnchantmentRegistry {

    private volatile RegistrySnapshot snapshot = RegistrySnapshot.EMPTY;

    public RegistrySnapshot snapshot() {
        return snapshot;
    }

    public void replace(RegistrySnapshot next) {
        snapshot = Objects.requireNonNull(next);
    }
}
