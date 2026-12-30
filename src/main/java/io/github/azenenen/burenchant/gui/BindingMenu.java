package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.Parameter;
import io.github.azenenen.burenchant.definition.ScaledValue;
import io.github.azenenen.burenchant.pack.Icon;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

/** Edits the settings of one condition or effect, built from its declared parameters. */
final class BindingMenu extends EditorPart {

    private final Menu parent;
    private final Map<String, Object> entry;
    private final List<Parameter> parameters;

    BindingMenu(Services services, Player player, EnchantmentDraft draft, Menu parent, String type,
                Map<String, Object> entry, List<Parameter> parameters) {
        super(services, player, draft, 2, Component.text(type));
        this.parent = parent;
        this.entry = entry;
        this.parameters = parameters;
    }

    @Override
    protected void draw() {
        for (int i = 0; i < parameters.size(); i++) {
            Parameter parameter = parameters.get(i);
            boolean cycles = parameter.type() == Parameter.Type.BOOLEAN || parameter.type() == Parameter.Type.CHOICE;
            List<Component> lore = new ArrayList<>();
            lore.add(current(valueOf(parameter)));
            lore.add(text(cycles ? MessageKey.GUI_CLICK_CYCLE : MessageKey.GUI_CLICK_CHANGE));
            if (!cycles && !parameter.required()) {
                lore.add(text(MessageKey.BINDING_RESET_HINT));
            }
            button(i, icon(material(parameter), Text.plainItem(parameter.name(), NamedTextColor.GOLD), lore),
                    click -> change(parameter, click));
        }
        button(9, icon(Icon.BACK, text(MessageKey.GUI_BACK)), click -> parent.open());
    }

    private static Material material(Parameter parameter) {
        return switch (parameter.type()) {
            case NUMBER, INTEGER -> Material.REPEATER;
            case BOOLEAN, CHOICE -> Material.LEVER;
            case TEXT, LIST -> Material.NAME_TAG;
        };
    }

    /** The chosen value, or the default. */
    private Object valueOf(Parameter parameter) {
        Object value = entry.getOrDefault(parameter.name(), parameter.defaultValue());
        return value instanceof ScaledValue scaled ? Text.number(scaled.base()) : value;
    }

    private void change(Parameter parameter, ClickType click) {
        String name = parameter.name();
        switch (parameter.type()) {
            case BOOLEAN -> set(name, !Boolean.TRUE.equals(valueOf(parameter)));
            case CHOICE -> set(name, cycle(parameter.choices(), String.valueOf(valueOf(parameter)), click));
            default -> {
                if (click.isRightClick() && !parameter.required()) {
                    entry.remove(name);
                    draft.markDirty();
                    redraw();
                } else {
                    ask(parameter);
                }
            }
        }
    }

    private void ask(Parameter parameter) {
        String name = parameter.name();
        switch (parameter.type()) {
            case NUMBER, INTEGER -> askNumber(name, parameter, value -> entry.put(name, value));
            case LIST -> askList(name, values -> entry.put(name, values));
            default -> askText(MessageKey.PROMPT_TEXT, name, value -> entry.put(name, value));
        }
    }

    private void set(String name, Object value) {
        entry.put(name, value);
        draft.markDirty();
        redraw();
    }
}
