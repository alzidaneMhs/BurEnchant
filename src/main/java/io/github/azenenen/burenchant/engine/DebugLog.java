package io.github.azenenen.burenchant.engine;

import java.util.function.Supplier;

/** Receives activation decisions while debugging is on. The text is only built when it is. */
@FunctionalInterface
public interface DebugLog {
    void log(Supplier<String> message);
}
