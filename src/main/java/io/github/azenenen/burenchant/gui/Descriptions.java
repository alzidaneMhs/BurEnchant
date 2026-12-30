package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Messages;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.ConditionNode;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.definition.ScaledValue;
import io.github.azenenen.burenchant.definition.Targets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;

/** Readable summaries of an enchantment for chat and menus. */
public final class Descriptions {

    private Descriptions() {
    }

    public static Component name(EnchantmentDefinition definition) {
        return Text.item(definition.displayName()).colorIfAbsent(definition.rarity().color());
    }

    /** The name, followed by a badge if the enchantment was added a short time ago. */
    public static Component nameWithBadge(Services services, EnchantmentDefinition definition) {
        return isNew(services, definition)
                ? Component.textOfChildren(name(definition), services.messages().render(MessageKey.NEW_BADGE))
                        .decoration(TextDecoration.ITALIC, false)
                : name(definition);
    }

    static boolean isNew(Services services, EnchantmentDefinition definition) {
        return services.definitions().isNew(definition.id(), services.configuration().active().settings().newDays());
    }

    public static List<Component> summary(Services services, EnchantmentDefinition definition) {
        List<Component> lines = new ArrayList<>();
        definition.description().forEach(line -> lines.add(Text.item(line)));
        lines.add(line(services, MessageKey.INFO_RARITY, definition.rarity().name()));
        lines.add(line(services, MessageKey.INFO_CATEGORY, definition.category().name()));
        if (definition.maxLevel() > 1) {
            lines.add(line(services, MessageKey.INFO_MAX_LEVEL, Text.level(definition.maxLevel())));
        }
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
        String conflicts = definition.conflicts().stream().sorted()
                .flatMap(id -> services.registry().snapshot().definition(id).stream())
                .map(other -> Text.plain(other.displayName())).collect(Collectors.joining(", "));
        if (!conflicts.isEmpty()) {
            lines.add(line(services, MessageKey.INFO_CONFLICTS, conflicts));
        }
        lines.add(services.messages().render(MessageKey.INFO_SOURCES,
                Placeholder.component("value", sources(services, definition))));
        return lines;
    }

    private static Component sources(Services services, EnchantmentDefinition definition) {
        return sources(services, Arrays.stream(ObtainSource.values())
                .filter(source -> services.configuration().active().settings().obtaining().allows(source, definition))
                .collect(Collectors.toSet()));
    }

    /** The names of the places, always in the same order. */
    public static Component sources(Services services, Set<ObtainSource> sources) {
        List<Component> names = Arrays.stream(ObtainSource.values()).filter(sources::contains)
                .map(source -> source(services, source)).toList();
        return names.isEmpty() ? services.messages().render(MessageKey.SOURCE_NONE)
                : Component.join(JoinConfiguration.commas(true), names);
    }

    static Component source(Services services, ObtainSource source) {
        return services.messages().render(switch (source) {
            case LOOTING -> MessageKey.SOURCE_LOOTING;
            case TRADING -> MessageKey.SOURCE_TRADING;
            case ENCHANTING_TABLE -> MessageKey.SOURCE_ENCHANTING_TABLE;
        });
    }

    static Material icon(ObtainSource source) {
        return switch (source) {
            case LOOTING -> Material.CHEST;
            case TRADING -> Material.EMERALD;
            case ENCHANTING_TABLE -> Material.ENCHANTING_TABLE;
        };
    }

    static String targets(Targets targets) {
        return Stream.concat(targets.groups().stream(), targets.materials().stream())
                .map(target -> Text.words(target.name())).collect(Collectors.joining(", "));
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
