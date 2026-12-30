package io.github.azenenen.burenchant.core;

import io.github.azenenen.burenchant.custom.DefinitionCodec;
import io.github.azenenen.burenchant.custom.DefinitionManager;
import io.github.azenenen.burenchant.engine.ComponentTypes;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.gui.ChatPrompts;
import io.github.azenenen.burenchant.gui.DraftStore;
import io.github.azenenen.burenchant.item.EnchantmentItems;
import io.github.azenenen.burenchant.pack.ResourcePack;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;

/** Everything commands and menus work with. */
public record Services(Plugin plugin, ConfigurationService configuration, ReloadService reloads,
                       ComponentTypes types, EnchantmentRegistry registry, DefinitionManager definitions,
                       DefinitionCodec codec, EnchantmentItems items, ChatPrompts prompts, DraftStore drafts,
                       DebugViewers debug, ResourcePack pack) {

    public Messages messages() {
        return configuration.active().messages();
    }

    public void send(CommandSender receiver, MessageKey key, TagResolver... placeholders) {
        receiver.sendMessage(messages().renderPrefixed(key, placeholders));
    }
}
