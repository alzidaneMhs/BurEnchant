package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.TreeReader;
import io.github.azenenen.burenchant.custom.DefinitionCodec;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.definition.ObtainSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * An enchantment being edited. It holds the same tree a YAML file has, so saving uses exactly the
 * validation that files go through.
 */
public final class EnchantmentDraft {

    private final EnchantmentId id;
    private final boolean isNew;
    private final Map<String, Object> tree;
    private boolean dirty;

    private EnchantmentDraft(EnchantmentId id, boolean isNew, Map<String, Object> tree) {
        this.id = id;
        this.isNew = isNew;
        this.tree = tree;
        this.dirty = isNew;
    }

    public static EnchantmentDraft create(EnchantmentId id) {
        EnchantmentDraft draft = new EnchantmentDraft(id, true, new LinkedHashMap<>());
        draft.tree.put("schema-version", DefinitionCodec.SCHEMA_VERSION);
        draft.tree.put("id", id.toString());
        String name = id.key().replace('_', ' ').replace('-', ' ').trim();
        draft.set("display", "name", name.isEmpty() ? id.key()
                : name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1));
        draft.set("display", "description", new ArrayList<>());
        draft.set("settings", "enabled", true);
        draft.set("settings", "max-level", 1);
        draft.set("settings", "rarity", "COMMON");
        draft.set("settings", "category", "COMBAT");
        draft.set("settings", "priority", 0);
        for (ObtainSource source : ObtainSource.values()) {
            draft.set("obtaining", source.key(), true);
        }
        draft.set("targets", "groups", new ArrayList<>());
        draft.set("targets", "materials", new ArrayList<>());
        draft.set("activation", "trigger", "player_attack");
        draft.set("activation", "chance", 100);
        draft.section("activation").put("cooldown", new LinkedHashMap<>(Map.of("duration-ticks", 0, "scope", "PLAYER")));
        draft.set("activation", "allow-trigger-chain", false);
        draft.section("conditions").put("all", new ArrayList<>());
        draft.tree.put("effects", new ArrayList<>());
        draft.tree.put("conflicts", new ArrayList<>());
        return draft;
    }

    /** @param tree from {@link DefinitionCodec#toTree}; the draft takes it over */
    public static EnchantmentDraft edit(EnchantmentId id, Map<String, Object> tree) {
        return new EnchantmentDraft(id, false, tree);
    }

    public EnchantmentId id() {
        return id;
    }

    /** Whether saving creates an enchantment instead of changing an existing one. */
    public boolean isNew() {
        return isNew;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markDirty() {
        dirty = true;
    }

    /** A copy for validation. */
    public Map<String, Object> tree() {
        return TreeReader.copyMap(tree);
    }

    public Object get(String section, String key) {
        return section(section).get(key);
    }

    public void set(String section, String key, Object value) {
        section(section).put(key, value);
        dirty = true;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> section(String name) {
        return (Map<String, Object>) tree.computeIfAbsent(name, key -> new LinkedHashMap<>());
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> cooldown() {
        return (Map<String, Object>) section("activation").get("cooldown");
    }

    /** Live list of texts, for example the target groups. */
    @SuppressWarnings("unchecked")
    public List<String> texts(String section, String key) {
        return (List<String>) section(section).get(key);
    }

    @SuppressWarnings("unchecked")
    public List<Object> conflicts() {
        return (List<Object>) tree.get("conflicts");
    }

    public void conflicts(List<String> ids) {
        tree.put("conflicts", new ArrayList<>(ids));
        dirty = true;
    }

    /** Live list of effects. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> effects() {
        return (List<Map<String, Object>>) tree.get("effects");
    }

    /** Whether one passing condition is enough. */
    public boolean anyCondition() {
        return section("conditions").containsKey("any");
    }

    public void anyCondition(boolean any) {
        List<Map<String, Object>> children = conditions();
        section("conditions").clear();
        section("conditions").put(any ? "any" : "all", children);
        dirty = true;
    }

    /**
     * Live list of the outermost conditions. A single condition or a negated group from a file is
     * first wrapped into {@code all}, which does not change its meaning.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> conditions() {
        Map<String, Object> root = section("conditions");
        if (!root.containsKey("all") && !root.containsKey("any")) {
            List<Object> wrapped = new ArrayList<>();
            if (!root.isEmpty()) {
                wrapped.add(new LinkedHashMap<>(root));
            }
            root.clear();
            root.put("all", wrapped);
        }
        return (List<Map<String, Object>>) root.get(root.containsKey("any") ? "any" : "all");
    }
}
