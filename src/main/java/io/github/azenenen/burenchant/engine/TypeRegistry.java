package io.github.azenenen.burenchant.engine;

import java.util.Collection;
import java.util.Collections;
import java.util.TreeMap;

/** Known triggers, conditions or effects by ID. */
public final class TypeRegistry<T extends ComponentType> {

    private final TreeMap<String, T> types = new TreeMap<>();

    public void register(T type) {
        if (types.putIfAbsent(type.id(), type) != null) {
            throw new IllegalArgumentException("Already registered: " + type.id());
        }
    }

    /** Returns {@code null} for an unknown ID. */
    public T find(String id) {
        return types.get(id);
    }

    public Collection<T> all() {
        return Collections.unmodifiableCollection(types.values());
    }
}
