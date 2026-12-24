package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Permissions;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.Parameter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

/** Common parts of the editor menus: they share a draft that survives closing the menu. */
abstract class EditorPart extends Menu {

    private static final Pattern NUMBERS = Pattern.compile("-?\\d{1,9}(\\.\\d{1,6})?( -?\\d{1,9}(\\.\\d{1,6})?){0,2}");

    protected final EnchantmentDraft draft;

    EditorPart(Services services, Player player, EnchantmentDraft draft, int rows, Component title) {
        super(services, player, permissionFor(draft), rows, title);
        this.draft = draft;
    }

    static String permissionFor(EnchantmentDraft draft) {
        return draft.isNew() ? Permissions.CREATE
                : Permissions.EDIT;
    }

    @Override
    protected void onClosed() {
        remindOfDraft(services, player, draft);
    }

    static void remindOfDraft(Services services, Player player, EnchantmentDraft draft) {
        if (draft.isDirty()) {
            services.send(player, MessageKey.DRAFT_KEPT);
        } else {
            services.drafts().remove(player);
        }
    }

    protected final void askText(MessageKey question, String name, Consumer<String> onInput) {
        services.prompts().ask(player, input -> {
            onInput.accept(input);
            draft.markDirty();
            open();
        }, this::open, question, Placeholder.unparsed("name", name));
    }

    protected final void askList(String name, Consumer<List<String>> onInput) {
        askText(MessageKey.PROMPT_LIST, name, input -> onInput.accept(splitList(input, ",")));
    }

    static List<String> splitList(String input, String separator) {
        return new ArrayList<>(Arrays.stream(input.split(Pattern.quote(separator)))
                .map(String::trim).filter(part -> !part.isEmpty()).toList());
    }

    /** Asks until the input has the right form. Limits are checked with the whole draft. */
    protected final void askNumber(String name, Parameter parameter, Consumer<Object> onInput) {
        services.prompts().ask(player, input -> {
            if (NUMBERS.matcher(input).matches()) {
                onInput.accept(parseScaling(input));
                draft.markDirty();
                open();
            } else {
                services.send(player, MessageKey.PROMPT_INVALID, Placeholder.unparsed("reason", input));
                askNumber(name, parameter, onInput);
            }
        }, this::open, MessageKey.PROMPT_NUMBER, Placeholder.unparsed("name", name),
                Placeholder.unparsed("min", Text.number(parameter.min())),
                Placeholder.unparsed("max", Text.number(parameter.max())));
    }

    /** Turns {@code 5}, {@code 5 2} or {@code 5 2 20} into the YAML form. */
    static Object parseScaling(String input) {
        String[] parts = input.split(" ");
        if (parts.length == 1) {
            return number(parts[0]);
        }
        Map<String, Object> scaling = new LinkedHashMap<>();
        scaling.put("base", number(parts[0]));
        scaling.put("per-level", number(parts[1]));
        if (parts.length == 3) {
            scaling.put(parts[1].startsWith("-") ? "min" : "max", number(parts[2]));
        }
        return scaling;
    }

    private static Object number(String text) {
        double value = Double.parseDouble(text);
        if (value == Math.rint(value)) {
            return (int) value;
        }
        return value;
    }

    protected final void askInteger(String name, Consumer<Integer> onInput) {
        services.prompts().ask(player, input -> {
            if (input.matches("-?\\d{1,9}")) {
                onInput.accept(Integer.parseInt(input));
                draft.markDirty();
                open();
            } else {
                services.send(player, MessageKey.PROMPT_INVALID, Placeholder.unparsed("reason", input));
                askInteger(name, onInput);
            }
        }, this::open, MessageKey.PROMPT_INTEGER, Placeholder.unparsed("name", name));
    }

    protected final Component current(Object value) {
        return value == null || value.equals("") || value.equals(List.of())
                ? text(MessageKey.GUI_VALUE, Placeholder.component("value", text(MessageKey.GUI_NOT_SET)))
                : value(MessageKey.GUI_VALUE, format(value));
    }

    static String format(Object value) {
        if (value instanceof Map<?, ?> map) {
            return map.entrySet().stream().map(entry -> entry.getKey() + " " + entry.getValue())
                    .collect(Collectors.joining(", "));
        }
        if (value instanceof List<?> list) {
            String text = list.stream().map(String::valueOf).limit(8).collect(Collectors.joining(", "));
            return list.size() > 8 ? text + ", ... (" + list.size() + ")" : text;
        }
        return String.valueOf(value);
    }
}
