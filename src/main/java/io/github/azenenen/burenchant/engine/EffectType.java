package io.github.azenenen.burenchant.engine;

import io.github.azenenen.burenchant.definition.Binding;
import io.github.azenenen.burenchant.definition.Parameter;
import java.util.List;
import java.util.Set;

/**
 * @param breaksBlocks effects that break further blocks; they may not be used in a trigger chain,
 *                     because each broken block could start the effect again
 */
public record EffectType(String id, String description, Set<ContextKey> needs, List<Parameter> parameters,
                         boolean breaksBlocks, Executor executor) implements ComponentType {

    @FunctionalInterface
    public interface Executor {
        /** Runs on the main server thread. */
        void run(Activation activation, Binding settings);
    }
}
