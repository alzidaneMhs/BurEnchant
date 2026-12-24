package io.github.azenenen.burenchant.definition;

import java.util.List;

/** Condition tree. An empty {@link All} always passes. */
public sealed interface ConditionNode {

    ConditionNode NONE = new All(List.of());

    record All(List<ConditionNode> children) implements ConditionNode {
        public All {
            children = List.copyOf(children);
        }
    }

    record Any(List<ConditionNode> children) implements ConditionNode {
        public Any {
            children = List.copyOf(children);
        }
    }

    record Not(ConditionNode child) implements ConditionNode {
    }

    record Check(Binding binding) implements ConditionNode {
    }
}
