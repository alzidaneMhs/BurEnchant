package io.github.azenenen.burenchant.engine;

import io.github.azenenen.burenchant.definition.Binding;
import io.github.azenenen.burenchant.definition.Parameter;
import java.util.List;
import java.util.Set;

public record ConditionType(String id, String description, Set<ContextKey> needs, List<Parameter> parameters,
                            Evaluator evaluator) implements ComponentType {

    @FunctionalInterface
    public interface Evaluator {
        boolean test(Activation activation, Binding settings);
    }
}
