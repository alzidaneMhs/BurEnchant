package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Messages;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/** Asks a player to type a value in chat. The answer is hidden from everyone else. */
public final class ChatPrompts implements Listener {

    private static final long TIMEOUT_TICKS = 20 * 60;

    private record Prompt(Consumer<String> onInput, Runnable onCancel) {
    }

    private final Plugin plugin;
    private final Supplier<Messages> messages;
    /** Chat arrives on another thread, therefore concurrent. */
    private final Map<UUID, Prompt> open = new ConcurrentHashMap<>();

    public ChatPrompts(Plugin plugin, Supplier<Messages> messages) {
        this.plugin = plugin;
        this.messages = messages;
    }

    /** Replaces an earlier question. Both callbacks run on the main thread. */
    public void ask(Player player, Consumer<String> onInput, Runnable onCancel, MessageKey question,
                    TagResolver... placeholders) {
        Prompt prompt = new Prompt(onInput, onCancel);
        open.put(player.getUniqueId(), prompt);
        player.closeInventory();
        player.sendMessage(messages.get().renderPrefixed(question, placeholders));
        player.sendMessage(messages.get().render(MessageKey.PROMPT_HINT));
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (open.remove(player.getUniqueId(), prompt)) {
                cancel(player, prompt);
            }
        }, TIMEOUT_TICKS);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Prompt prompt = open.remove(player.getUniqueId());
        if (prompt == null) {
            return;
        }
        event.setCancelled(true);
        String input = PlainTextComponentSerializer.plainText().serialize(event.originalMessage()).trim();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (input.equalsIgnoreCase("cancel")) {
                cancel(player, prompt);
            } else {
                prompt.onInput().accept(input);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        open.remove(event.getPlayer().getUniqueId());
    }

    private void cancel(Player player, Prompt prompt) {
        if (player.isOnline()) {
            player.sendMessage(messages.get().renderPrefixed(MessageKey.PROMPT_CANCELLED));
            prompt.onCancel().run();
        }
    }
}
