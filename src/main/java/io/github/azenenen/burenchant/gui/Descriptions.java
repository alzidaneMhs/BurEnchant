package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Messages;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.ConditionNode;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.ScaledValue;
import io.github.azenenen.burenchant.definition.Targets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

/** Readable summaries of an enchantment for chat and menus. */
public final class Descriptions {

    private Descriptions() {
    }

    public static Component name(EnchantmentDefinition definition) {
        return Text.item(definition.displayName()).colorIfAbsent(definition.rarity().color());
    }

    public static List<Component> summary(Services services, EnchantmentDefinition definition) {
        List<Component> lines = new ArrayList<>();
        definition.description().forEach(line -> lines.add(Text.item(line)));
        lines.add(line(services, MessageKey.INFO_RARITY, definition.rarity().name()));
        lines.add(line(services, MessageKey.INFO_CATEGORY, definition.category().name()));
        lines.add(line(services, MessageKey.INFO_MAX_LEVEL, Text.level(definition.maxLevel())));
        return lines;
    }

    /** Everything a player may know. Exact settings stay in the technical view. */
    public static List<Component> details(Services services, EnchantmentDefinition definition) {
        Messages messages = services.messages();
        List<Component> lines = new ArrayList<>(summary(services, definition));
        lines.add(line(services, MessageKey.INFO_ITEMS, targets(definition.targets())));
        lines.add(line(services, MessageKey.INFO_TRIGGER,
                services.types().triggers().find(definition.trigger()).description()));
        lines.add(line(services, MessageKey.INFO_CHANCE,
                range(definition.chance(), definition.maxLevel(), value -> Text.number(value) + "%")));
        if (definition.cooldownTicks().at(1) > 0) {
            lines.add(line(services, MessageKey.INFO_COOLDOWN,
                    range(definition.cooldownTicks(), definition.maxLevel(), value -> Text.number(value / 20) + "s")));
        }
        List<String> conditions = new ArrayList<>();
        describe(services, definition.conditions(), "", conditions);
        if (!conditions.isEmpty()) {
            lines.add(messages.render(MessageKey.INFO_CONDITIONS));
            conditions.forEach(text -> lines.add(line(services, MessageKey.INFO_LINE, text)));
        }
        lines.add(messages.render(MessageKey.INFO_EFFECTS));
        definition.effects().forEach(effect -> lines.add(line(services, MessageKey.INFO_LINE,
                services.types().effects().find(effect.type()).description())));
        if (!definition.conflicts().isEmpty()) {
            lines.add(line(services, MessageKey.INFO_CONFLICTS, definition.conflicts().stream().sorted()
                    .map(id -> services.registry().snapshot().definition(id)
                            .map(other -> Text.plain(other.displayName())).orElse(id.toString()))
                    .collect(Collectors.joining(", "))));
        }
        return lines;
    }

    static String targets(Targets targets) {
        return Stream.concat(targets.groups().stream(), targets.materials().stream())
                .map(Enum::name).collect(Collectors.joining(", "));
    }

    private static String range(ScaledValue value, int maxLevel, DoubleFunction<String> format) {
        String first = format.apply(value.at(1));
        String last = format.apply(value.at(maxLevel));
        return first.equals(last) ? first : first + " - " + last;
    }

    private static void describe(Services services, ConditionNode node, String prefix, List<String> lines) {
        switch (node) {
            case ConditionNode.All all -> all.children().forEach(child -> describe(services, child, prefix, lines));
            case ConditionNode.Any any -> {
                lines.add(prefix + "one of:");
                any.children().forEach(child -> describe(services, child, prefix + "  ", lines));
            }
            case ConditionNode.Not not -> {
                lines.add(prefix + "not:");
                describe(services, not.child(), prefix + "  ", lines);
            }
            case ConditionNode.Check check -> {
                String text = services.types().conditions().find(check.binding().type()).description();
                Object expected = check.binding().values().get("expected");
                lines.add(prefix + text + (expected == null ? "" : ": " + (Boolean.TRUE.equals(expected) ? "yes" : "no")));
            }
        }
    }

    private static Component line(Services services, MessageKey key, String value) {
        return services.messages().render(key, Placeholder.unparsed("value", value));
    }
}
