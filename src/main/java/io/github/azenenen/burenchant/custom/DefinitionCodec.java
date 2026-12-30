package io.github.azenenen.burenchant.custom;

import io.github.azenenen.burenchant.core.ConfigIssue;
import io.github.azenenen.burenchant.core.TreeReader;
import io.github.azenenen.burenchant.definition.Binding;
import io.github.azenenen.burenchant.definition.Category;
import io.github.azenenen.burenchant.definition.ConditionNode;
import io.github.azenenen.burenchant.definition.CooldownScope;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.definition.Parameter;
import io.github.azenenen.burenchant.definition.Rarity;
import io.github.azenenen.burenchant.definition.ScaledValue;
import io.github.azenenen.burenchant.definition.TargetGroup;
import io.github.azenenen.burenchant.definition.Targets;
import io.github.azenenen.burenchant.engine.ComponentTypes;
import io.github.azenenen.burenchant.engine.ConditionType;
import io.github.azenenen.burenchant.engine.ContextKey;
import io.github.azenenen.burenchant.engine.EffectType;
import io.github.azenenen.burenchant.engine.TriggerType;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;

/**
 * Converts between definitions and the YAML tree. Files, the GUI editor and imports all pass through
 * {@link #read}, so there is a single set of rules.
 */
public final class DefinitionCodec {

    public static final int SCHEMA_VERSION = 1;
    public static final int MAX_LEVEL = 100;
    public static final int MAX_COOLDOWN_TICKS = 20 * 60 * 60 * 24;

    private static final int MAX_NAME_LENGTH = 64;
    private static final int MAX_DESCRIPTION_LINES = 10;
    private static final int MAX_LINE_LENGTH = 200;
    private static final int MAX_EFFECTS = 16;
    private static final int MAX_CONDITION_DEPTH = 5;
    private static final int MAX_CONDITIONS = 32;

    private static final Parameter CHANCE = Parameter.number("chance", 100.0, 0, 100);
    private static final Parameter COOLDOWN = Parameter.integer("duration-ticks", 0, 0, MAX_COOLDOWN_TICKS);

    private final ComponentTypes types;

    public DefinitionCodec(ComponentTypes types) {
        this.types = types;
    }

    /** Returns {@code null} after adding at least one error if the definition is not usable. */
    public EnchantmentDefinition read(Map<String, Object> tree, String file, List<ConfigIssue> issues) {
        List<ConfigIssue> found = new ArrayList<>();
        EnchantmentDefinition definition = readAll(new TreeReader(tree, file, "", found));
        issues.addAll(found);
        return found.stream().anyMatch(ConfigIssue::isError) ? null : definition;
    }

    private EnchantmentDefinition readAll(TreeReader root) {
        root.integer("schema-version", null, SCHEMA_VERSION, SCHEMA_VERSION);
        EnchantmentId id = readId(root);

        TreeReader display = root.section("display");
        String name = display.text("name", null);
        if (name != null && (name.isBlank() || name.length() > MAX_NAME_LENGTH)) {
            display.error("name", "must have 1 to " + MAX_NAME_LENGTH + " characters");
        }
        List<String> description = display.texts("description");
        if (description.size() > MAX_DESCRIPTION_LINES
                || description.stream().anyMatch(line -> line.length() > MAX_LINE_LENGTH)) {
            display.error("description", "allows " + MAX_DESCRIPTION_LINES + " lines of "
                    + MAX_LINE_LENGTH + " characters");
        }
        display.finish();

        TreeReader settings = root.section("settings");
        boolean enabled = settings.bool("enabled", true);
        int maxLevel = settings.integer("max-level", null, 1, MAX_LEVEL);
        Rarity rarity = readRarity(settings);
        Category category = settings.choice("category", Category.class, Category.SPECIAL);
        int priority = settings.integer("priority", 0, -1000, 1000);
        settings.finish();

        Set<ObtainSource> sources = readSources(root.section("obtaining"));
        Targets targets = readTargets(root.section("targets"));

        TreeReader activation = root.section("activation");
        String triggerId = activation.text("trigger", null);
        TriggerType trigger = triggerId == null ? null : types.triggers().find(triggerId);
        if (triggerId != null && trigger == null) {
            activation.error("trigger", "'" + triggerId + "' is unknown; use one of "
                    + types.triggers().all().stream().map(TriggerType::id).toList());
        }
        ScaledValue chance = readScaled(activation, CHANCE, maxLevel);
        boolean allowChain = activation.bool("allow-trigger-chain", false);
        TreeReader cooldown = activation.section("cooldown");
        ScaledValue duration = readScaled(cooldown, COOLDOWN, maxLevel);
        CooldownScope scope = cooldown.choice("scope", CooldownScope.class, CooldownScope.PLAYER);
        cooldown.finish();
        activation.finish();

        Set<ContextKey> provided = trigger == null ? EnumSet.allOf(ContextKey.class) : trigger.provides();
        ConditionNode conditions = readConditions(root, provided, maxLevel);
        List<Binding> effects = readEffects(root, provided, maxLevel, allowChain);
        Set<EnchantmentId> conflicts = readConflicts(root, id);
        root.finish();

        if (id == null || name == null || triggerId == null) {
            return null;
        }
        return new EnchantmentDefinition(id, name, description, enabled, maxLevel, rarity, category, priority,
                sources, targets, triggerId, chance, duration, scope, allowChain, conditions, effects, conflicts);
    }

    private static EnchantmentId readId(TreeReader root) {
        String text = root.text("id", null);
        if (text != null) {
            try {
                return EnchantmentId.parse(text);
            } catch (IllegalArgumentException invalid) {
                root.error("id", invalid.getMessage());
            }
        }
        return null;
    }

    private static Rarity readRarity(TreeReader settings) {
        Rarity replacement = settings.raw("rarity") instanceof String name ? Rarity.replacing(name) : null;
        if (replacement == null) {
            return settings.choice("rarity", Rarity.class, Rarity.COMMON);
        }
        settings.warning("rarity", "'" + settings.raw("rarity") + "' no longer exists, " + replacement
                + " is used instead");
        return replacement;
    }

    /** A missing entry counts as allowed, so that files from before this setting keep working. */
    private static Set<ObtainSource> readSources(TreeReader reader) {
        Set<ObtainSource> sources = EnumSet.noneOf(ObtainSource.class);
        for (ObtainSource source : ObtainSource.values()) {
            if (reader.bool(source.key(), true)) {
                sources.add(source);
            }
        }
        reader.finish();
        return sources;
    }

    private static Targets readTargets(TreeReader reader) {
        List<TargetGroup> groups = new ArrayList<>();
        for (String name : reader.texts("groups")) {
            try {
                groups.add(TargetGroup.valueOf(name.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException unknown) {
                reader.error("groups", "'" + name + "' is unknown; use one of " + List.of(TargetGroup.values()));
            }
        }
        List<Material> materials = new ArrayList<>();
        for (String name : reader.texts("materials")) {
            Material material = Material.matchMaterial(name);
            if (material == null || material.name().startsWith("LEGACY_")) {
                // Only a warning: the file may name items from a newer Minecraft version.
                reader.warning("materials", "'" + name + "' does not exist on this server, skipped");
            } else {
                materials.add(material);
            }
        }
        reader.finish();
        Targets targets = Targets.of(groups, materials);
        if (targets.all().isEmpty()) {
            reader.error("", "needs at least one existing item in groups or materials");
        }
        return targets;
    }

    private ConditionNode readConditions(TreeReader root, Set<ContextKey> provided, int maxLevel) {
        if (root.raw("conditions") == null) {
            return ConditionNode.NONE;
        }
        TreeReader reader = root.section("conditions");
        if (reader.keys().isEmpty()) {
            return ConditionNode.NONE;
        }
        return readCondition(reader, provided, maxLevel, 1, new int[1]);
    }

    private ConditionNode readCondition(TreeReader reader, Set<ContextKey> provided, int maxLevel, int depth,
                                        int[] count) {
        if (depth > MAX_CONDITION_DEPTH || ++count[0] > MAX_CONDITIONS) {
            reader.error("", "allows " + MAX_CONDITIONS + " conditions, nested " + MAX_CONDITION_DEPTH + " deep");
            return ConditionNode.NONE;
        }
        List<String> kinds = reader.keys().stream().filter(Set.of("all", "any", "not", "type")::contains).toList();
        if (kinds.size() != 1) {
            reader.error("", "needs exactly one of all, any, not or type");
            return ConditionNode.NONE;
        }
        ConditionNode node = switch (kinds.getFirst()) {
            case "type" -> {
                String id = reader.text("type", null);
                ConditionType type = id == null ? null : types.conditions().find(id);
                if (type == null) {
                    reader.error("type", "'" + id + "' is unknown; use one of "
                            + types.conditions().all().stream().map(ConditionType::id).toList());
                    yield ConditionNode.NONE;
                }
                checkContext(reader, type.needs(), provided);
                yield new ConditionNode.Check(new Binding(id, readParameters(reader, type.parameters(), maxLevel)));
            }
            case "not" -> new ConditionNode.Not(
                    readCondition(reader.section("not"), provided, maxLevel, depth + 1, count));
            case "any" -> new ConditionNode.Any(readChildren(reader, "any", provided, maxLevel, depth, count));
            default -> new ConditionNode.All(readChildren(reader, "all", provided, maxLevel, depth, count));
        };
        if (node instanceof ConditionNode.Any any && any.children().isEmpty()) {
            reader.error("any", "needs at least one condition");
        }
        // Unknown condition types already have an error; their other keys cannot be judged.
        if (node != ConditionNode.NONE) {
            reader.finish();
        }
        return node;
    }

    private List<ConditionNode> readChildren(TreeReader reader, String key, Set<ContextKey> provided, int maxLevel,
                                             int depth, int[] count) {
        List<ConditionNode> children = new ArrayList<>();
        for (TreeReader child : reader.sections(key)) {
            children.add(readCondition(child, provided, maxLevel, depth + 1, count));
        }
        return children;
    }

    private List<Binding> readEffects(TreeReader root, Set<ContextKey> provided, int maxLevel, boolean allowChain) {
        List<Binding> effects = new ArrayList<>();
        List<TreeReader> readers = root.sections("effects");
        if (readers.isEmpty() || readers.size() > MAX_EFFECTS) {
            root.error("effects", "needs 1 to " + MAX_EFFECTS + " effects");
        }
        for (TreeReader reader : readers) {
            String id = reader.text("type", null);
            EffectType type = id == null ? null : types.effects().find(id);
            if (type == null) {
                reader.error("type", "'" + id + "' is unknown; use one of "
                        + types.effects().all().stream().map(EffectType::id).toList());
                continue;
            }
            checkContext(reader, type.needs(), provided);
            if (type.breaksBlocks() && allowChain) {
                reader.error("type", id + " cannot be combined with allow-trigger-chain: true");
            }
            effects.add(new Binding(id, readParameters(reader, type.parameters(), maxLevel)));
            reader.finish();
        }
        return effects;
    }

    private static Set<EnchantmentId> readConflicts(TreeReader root, EnchantmentId self) {
        Set<EnchantmentId> conflicts = new LinkedHashSet<>();
        for (String text : root.texts("conflicts")) {
            try {
                EnchantmentId id = EnchantmentId.parse(text);
                if (id.equals(self)) {
                    root.error("conflicts", "an enchantment cannot conflict with itself");
                }
                conflicts.add(id);
            } catch (IllegalArgumentException invalid) {
                root.error("conflicts", invalid.getMessage());
            }
        }
        return conflicts;
    }

    private static void checkContext(TreeReader reader, Set<ContextKey> needs, Set<ContextKey> provided) {
        if (!provided.containsAll(needs)) {
            reader.error("type", "needs " + needs + ", which this trigger does not provide");
        }
    }

    private static Map<String, Object> readParameters(TreeReader reader, List<Parameter> parameters, int maxLevel) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Parameter parameter : parameters) {
            Object value = readParameter(reader, parameter, maxLevel);
            if (value != null) {
                values.put(parameter.name(), value);
            }
        }
        return values;
    }

    private static Object readParameter(TreeReader reader, Parameter parameter, int maxLevel) {
        String name = parameter.name();
        return switch (parameter.type()) {
            case NUMBER, INTEGER -> readScaled(reader, parameter, maxLevel);
            case BOOLEAN -> reader.bool(name, (Boolean) parameter.defaultValue());
            case TEXT -> {
                String text = reader.text(name, (String) parameter.defaultValue());
                if (text != null && !text.equals(parameter.defaultValue()) && !parameter.valid().test(text)) {
                    reader.error(name, "'" + text + "' is not valid here");
                }
                yield text;
            }
            case CHOICE -> {
                String text = reader.text(name, (String) parameter.defaultValue());
                String upper = text == null ? null : text.toUpperCase(Locale.ROOT);
                if (upper != null && !parameter.choices().contains(upper)) {
                    reader.error(name, "must be one of " + parameter.choices());
                }
                yield upper;
            }
            case LIST -> readList(reader, parameter);
        };
    }

    private static List<?> readList(TreeReader reader, Parameter parameter) {
        if (reader.raw(parameter.name()) == null) {
            if (parameter.required()) {
                reader.error(parameter.name(), "is required");
            }
            return (List<?>) parameter.defaultValue();
        }
        List<String> valid = new ArrayList<>();
        for (String text : reader.texts(parameter.name())) {
            if (parameter.valid().test(text)) {
                valid.add(text);
            } else {
                reader.warning(parameter.name(), "'" + text + "' is unknown on this server, skipped");
            }
        }
        if (valid.isEmpty()) {
            reader.error(parameter.name(), "needs at least one valid entry");
        }
        return List.copyOf(valid);
    }

    /** Reads {@code 5} or {@code {base: 5, per-level: 1, min: 0, max: 10, mode: LINEAR}}. */
    private static ScaledValue readScaled(TreeReader reader, Parameter parameter, int maxLevel) {
        String name = parameter.name();
        Object raw = reader.raw(name);
        if (raw == null) {
            if (parameter.required()) {
                reader.error(name, "is required");
            }
            return (ScaledValue) parameter.defaultValue();
        }
        ScaledValue value;
        try {
            value = raw instanceof Map ? readScaling(reader.section(name)) : ScaledValue.fixed(toNumber(raw));
        } catch (IllegalArgumentException invalid) {
            reader.error(name, invalid.getMessage());
            return null;
        }
        for (int level = 1; level <= maxLevel; level++) {
            double result = value.at(level);
            if (!(result >= parameter.min() && result <= parameter.max())) {
                reader.error(name, "is " + result + " at level " + level + "; allowed is " + parameter.min()
                        + " to " + parameter.max());
                break;
            }
        }
        return value;
    }

    private static ScaledValue readScaling(TreeReader reader) {
        ScaledValue.Mode mode = reader.choice("mode", ScaledValue.Mode.class,
                reader.raw("per-level") == null ? ScaledValue.Mode.FIXED : ScaledValue.Mode.LINEAR);
        Object base = reader.raw("base");
        if (base == null) {
            throw new IllegalArgumentException("needs a base");
        }
        if (mode != ScaledValue.Mode.FIXED && reader.raw("per-level") == null) {
            throw new IllegalArgumentException("needs per-level for mode " + mode);
        }
        ScaledValue value = new ScaledValue(mode, toNumber(base), optional(reader, "per-level", 0),
                optional(reader, "min", Double.NEGATIVE_INFINITY), optional(reader, "max", Double.POSITIVE_INFINITY));
        reader.finish();
        return value;
    }

    private static double optional(TreeReader reader, String key, double fallback) {
        Object value = reader.raw(key);
        return value == null ? fallback : toNumber(value);
    }

    private static double toNumber(Object value) {
        if (value instanceof Number number && Double.isFinite(number.doubleValue())) {
            return number.doubleValue();
        }
        throw new IllegalArgumentException("'" + value + "' is not a number");
    }

    /** Creates the tree for a definition, with a stable key order. */
    public Map<String, Object> toTree(EnchantmentDefinition definition) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schema-version", SCHEMA_VERSION);
        root.put("id", definition.id().toString());

        Map<String, Object> display = new LinkedHashMap<>();
        display.put("name", definition.displayName());
        display.put("description", new ArrayList<>(definition.description()));
        root.put("display", display);

        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("enabled", definition.enabled());
        settings.put("max-level", definition.maxLevel());
        settings.put("rarity", definition.rarity().name());
        settings.put("category", definition.category().name());
        settings.put("priority", definition.priority());
        root.put("settings", settings);

        Map<String, Object> obtaining = new LinkedHashMap<>();
        for (ObtainSource source : ObtainSource.values()) {
            obtaining.put(source.key(), definition.sources().contains(source));
        }
        root.put("obtaining", obtaining);

        Map<String, Object> targets = new LinkedHashMap<>();
        targets.put("groups", names(definition.targets().groups()));
        targets.put("materials", names(definition.targets().materials()));
        root.put("targets", targets);

        Map<String, Object> cooldown = new LinkedHashMap<>();
        cooldown.put("duration-ticks", valueToTree(definition.cooldownTicks()));
        cooldown.put("scope", definition.cooldownScope().name());
        Map<String, Object> activation = new LinkedHashMap<>();
        activation.put("trigger", definition.trigger());
        activation.put("chance", valueToTree(definition.chance()));
        activation.put("cooldown", cooldown);
        activation.put("allow-trigger-chain", definition.allowTriggerChain());
        root.put("activation", activation);

        root.put("conditions", conditionToTree(definition.conditions()));
        root.put("effects", new ArrayList<>(definition.effects().stream()
                .map(DefinitionCodec::bindingToTree).toList()));
        root.put("conflicts", new ArrayList<>(definition.conflicts().stream()
                .sorted().map(EnchantmentId::toString).toList()));
        return root;
    }

    private static List<String> names(List<? extends Enum<?>> values) {
        return new ArrayList<>(values.stream().map(Enum::name).toList());
    }

    private static Map<String, Object> conditionToTree(ConditionNode node) {
        Map<String, Object> tree = new LinkedHashMap<>();
        switch (node) {
            case ConditionNode.All all -> tree.put("all", childrenToTree(all.children()));
            case ConditionNode.Any any -> tree.put("any", childrenToTree(any.children()));
            case ConditionNode.Not not -> tree.put("not", conditionToTree(not.child()));
            case ConditionNode.Check check -> tree.putAll(bindingToTree(check.binding()));
        }
        return tree;
    }

    private static List<Object> childrenToTree(List<ConditionNode> children) {
        return new ArrayList<>(children.stream().map(DefinitionCodec::conditionToTree).toList());
    }

    private static Map<String, Object> bindingToTree(Binding binding) {
        Map<String, Object> tree = new LinkedHashMap<>();
        tree.put("type", binding.type());
        binding.values().forEach((name, value) -> tree.put(name, valueToTree(value)));
        return tree;
    }

    private static Object valueToTree(Object value) {
        if (value instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        if (!(value instanceof ScaledValue scaled)) {
            return value;
        }
        if (scaled.equals(ScaledValue.fixed(scaled.base()))) {
            return simplify(scaled.base());
        }
        Map<String, Object> tree = new LinkedHashMap<>();
        tree.put("mode", scaled.mode().name());
        tree.put("base", simplify(scaled.base()));
        if (scaled.mode() != ScaledValue.Mode.FIXED) {
            tree.put("per-level", simplify(scaled.perLevel()));
        }
        if (scaled.min() != Double.NEGATIVE_INFINITY) {
            tree.put("min", simplify(scaled.min()));
        }
        if (scaled.max() != Double.POSITIVE_INFINITY) {
            tree.put("max", simplify(scaled.max()));
        }
        return tree;
    }

    /** Writes whole numbers without decimals. */
    private static Object simplify(double value) {
        if (value == Math.rint(value) && Math.abs(value) <= Integer.MAX_VALUE) {
            return (int) value;
        }
        return value;
    }
}
