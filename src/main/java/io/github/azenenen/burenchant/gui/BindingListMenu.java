package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.Parameter;
import io.github.azenenen.burenchant.engine.ComponentType;
import io.github.azenenen.burenchant.engine.ContextKey;
import io.github.azenenen.burenchant.engine.TriggerType;
import io.github.azenenen.burenchant.engine.TypeRegistry;
import io.github.azenenen.burenchant.pack.Icon;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

/** Shows the conditions or effects of a draft and lets the player add, edit and remove them. */
abstract class BindingListMenu<T extends ComponentType> extends EditorPart {

    private static final int MAX_SHOWN = 27;

    private final Material material;
    private final MessageKey addKey;
    private final MessageKey chooseKey;
    private final TypeRegistry<T> registry;

    BindingListMenu(Services services, Player player, EnchantmentDraft draft, MessageKey title, Material material,
                    MessageKey addKey, MessageKey chooseKey, TypeRegistry<T> registry) {
        super(services, player, draft, 4, services.messages().render(title));
        this.material = material;
        this.addKey = addKey;
        this.chooseKey = chooseKey;
        this.registry = registry;
    }

    /** Live list from the draft. */
    protected abstract List<Map<String, Object>> entries();

    protected abstract List<Parameter> parametersOf(T type);

    protected abstract Set<ContextKey> needsOf(T type);

    protected abstract boolean orderMatters();

    @Override
    protected void draw() {
        List<Map<String, Object>> entries = entries();
        for (int i = 0; i < entries.size() && i < MAX_SHOWN; i++) {
            Map<String, Object> entry = entries.get(i);
            T type = registry.find(String.valueOf(entry.get("type")));
            int index = i;
            button(i, icon(type == null ? Material.BUNDLE : material,
                    type == null ? text(MessageKey.CONDITIONS_GROUP) : Text.plainItem(type.id(), NamedTextColor.GOLD),
                    loreOf(entry)), click -> onEntry(index, entry, type, click));
        }
        button(27, icon(Icon.BACK, text(MessageKey.GUI_BACK)),
                click -> new EditorMenu(services, player, draft).open());
        if (entries.size() < MAX_SHOWN) {
            button(31, icon(Material.LIME_DYE, text(addKey)), click -> pick());
        }
    }

    private List<Component> loreOf(Map<String, Object> entry) {
        List<Component> lore = new ArrayList<>();
        entry.forEach((name, value) -> {
            if (!name.equals("type")) {
                lore.add(Text.plainItem(name + ": " + format(value), NamedTextColor.GRAY));
            }
        });
        lore.add(text(MessageKey.BINDING_CLICKS));
        if (orderMatters()) {
            lore.add(text(MessageKey.BINDING_MOVE));
        }
        return lore;
    }

    private void onEntry(int index, Map<String, Object> entry, T type, ClickType click) {
        List<Map<String, Object>> entries = entries();
        if (click == ClickType.SHIFT_RIGHT) {
            entries.remove(index);
            draft.markDirty();
            redraw();
        } else if (click.isRightClick()) {
            if (orderMatters() && index > 0) {
                entries.add(index - 1, entries.remove(index));
                draft.markDirty();
                redraw();
            }
        } else if (type != null) {
            new BindingMenu(services, player, draft, this, type.id(), entry, parametersOf(type)).open();
        }
    }

    /** Only offers what works with the chosen trigger. */
    private void pick() {
        TriggerType trigger = services.types().triggers().find(String.valueOf(draft.get("activation", "trigger")));
        List<T> usable = registry.all().stream()
                .filter(type -> trigger == null || trigger.provides().containsAll(needsOf(type))).toList();
        new PickerMenu<>(services, player, permissionFor(draft), text(chooseKey), this, usable,
                type -> icon(material, Text.plainItem(type.id(), NamedTextColor.GOLD),
                        Text.plainItem(type.description(), NamedTextColor.GRAY)),
                type -> {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("type", type.id());
                    entries().add(entry);
                    draft.markDirty();
                    if (parametersOf(type).isEmpty()) {
                        open();
                    } else {
                        new BindingMenu(services, player, draft, this, type.id(), entry, parametersOf(type)).open();
                    }
                }).open();
    }
}
