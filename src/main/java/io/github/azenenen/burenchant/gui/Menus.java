package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Permissions;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Entry points for commands and for menus that lead into the editor. */
public final class Menus {

    private Menus() {
    }

    public static void main(Services services, Player player) {
        new MainMenu(services, player).open();
    }

    public static void details(Services services, Player player, EnchantmentId id) {
        new DetailMenu(services, player, new BrowserMenu(services, player, new MainMenu(services, player), false), id)
                .open();
    }

    /** Asks for an ID and opens the editor. */
    public static void create(Services services, Player player) {
        protectDraft(services, player, Permissions.CREATE, () -> askForId(services, player));
    }

    private static void askForId(Services services, Player player) {
        services.prompts().ask(player, input -> {
            EnchantmentId id;
            try {
                id = EnchantmentId.parseWithDefault(input);
            } catch (IllegalArgumentException invalid) {
                retry(services, player, invalid.getMessage());
                return;
            }
            if (services.registry().snapshot().find(id).isPresent()) {
                retry(services, player, services.messages().plain(MessageKey.REVIEW_ID_TAKEN));
                return;
            }
            services.drafts().put(player, EnchantmentDraft.create(id));
            resume(services, player);
        }, () -> { }, MessageKey.PROMPT_ID);
    }

    private static void retry(Services services, Player player, String reason) {
        services.send(player, MessageKey.PROMPT_INVALID, Placeholder.unparsed("reason", reason));
        askForId(services, player);
    }

    /** Opens the editor for a custom enchantment. */
    public static void edit(Services services, Player player, EnchantmentId id) {
        services.registry().snapshot().find(id).ifPresent(entry -> {
            if (entry.builtin()) {
                services.send(player, MessageKey.BUILTIN_LOCKED, Placeholder.unparsed("id", id.toString()));
                return;
            }
            protectDraft(services, player, Permissions.EDIT, () -> {
                services.drafts().put(player,
                        EnchantmentDraft.edit(id, services.codec().toTree(entry.definition())));
                resume(services, player);
            });
        });
    }

    public static void resume(Services services, Player player) {
        EnchantmentDraft draft = services.drafts().get(player);
        if (draft == null) {
            services.send(player, MessageKey.NO_DRAFT);
        } else {
            new EditorMenu(services, player, draft).open();
        }
    }

    /** Runs the action at once, or first asks what to do with unsaved changes. */
    private static void protectDraft(Services services, Player player, String permission, Runnable action) {
        EnchantmentDraft draft = services.drafts().get(player);
        if (draft == null || !draft.isDirty()) {
            action.run();
            return;
        }
        var id = Placeholder.unparsed("id", draft.id().toString());
        new ChoiceMenu(services, player, permission, services.messages().render(MessageKey.UNSAVED_TITLE), List.of(
                new ChoiceMenu.Choice(Material.WRITABLE_BOOK,
                        services.messages().render(MessageKey.UNSAVED_CONTINUE, id), () -> resume(services, player)),
                new ChoiceMenu.Choice(Material.TNT, services.messages().render(MessageKey.UNSAVED_DISCARD, id), () -> {
                    services.drafts().remove(player);
                    action.run();
                }))).open();
    }
}
