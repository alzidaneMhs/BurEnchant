package io.github.azenenen.burenchant.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;

/** Immutable contents of {@code messages.yml}. */
public final class Messages {

    private static final Set<String> KNOWN_PATHS = Arrays.stream(MessageKey.values())
            .map(MessageKey::path)
            .collect(Collectors.toUnmodifiableSet());

    private final Map<MessageKey, String> templates;

    private Messages(Map<MessageKey, String> templates) {
        this.templates = templates;
    }

    /**
     * @param fallback used for missing messages, or {@code null} when reading the bundled file,
     *                 where a missing message is an error
     */
    static Messages parse(ConfigurationSection yaml, String file, Messages fallback, List<ConfigIssue> issues) {
        Map<MessageKey, String> templates = new EnumMap<>(MessageKey.class);
        List<String> missing = new ArrayList<>();
        for (MessageKey key : MessageKey.values()) {
            if (yaml.isString(key.path())) {
                templates.put(key, yaml.getString(key.path()));
            } else if (yaml.contains(key.path()) || fallback == null) {
                issues.add(ConfigIssue.error(file, key.path(), "must be text"));
            } else {
                templates.put(key, fallback.templates.get(key));
                missing.add(key.path());
            }
        }
        if (!missing.isEmpty()) {
            issues.add(ConfigIssue.warning(file, "", "built-in text used for missing messages: "
                    + String.join(", ", missing)));
        }
        for (String path : yaml.getKeys(true)) {
            if (!yaml.isConfigurationSection(path) && !KNOWN_PATHS.contains(path)) {
                issues.add(ConfigIssue.warning(file, path, "unknown message, ignored"));
            }
        }
        return new Messages(templates);
    }

    /** Renders a message without the prefix. */
    public Component render(MessageKey key, TagResolver... placeholders) {
        return MiniMessage.miniMessage().deserialize(templates.get(key), placeholders);
    }

    /** The message without formatting, for use inside another one. */
    public String plain(MessageKey key) {
        return PlainTextComponentSerializer.plainText().serialize(render(key));
    }

    /** Renders a message with the prefix in front. */
    public Component renderPrefixed(MessageKey key, TagResolver... placeholders) {
        return Component.textOfChildren(render(MessageKey.PREFIX), render(key, placeholders));
    }
}
