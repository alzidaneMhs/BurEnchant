package io.github.azenenen.burenchant.engine;

/** The vocabulary available to enchantment definitions. */
public record ComponentTypes(TypeRegistry<TriggerType> triggers, TypeRegistry<ConditionType> conditions,
                             TypeRegistry<EffectType> effects) {

    public ComponentTypes() {
        this(new TypeRegistry<>(), new TypeRegistry<>(), new TypeRegistry<>());
    }
}
