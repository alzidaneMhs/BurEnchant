package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Permissions;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.engine.RegisteredEnchantment;
import io.github.azenenen.burenchant.pack.Background;
import io.github.azenenen.burenchant.pack.Icon;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** One enchantment, with the actions an administrator may take. */
final class DetailMenu extends Menu {

    private static final int MAX_YAML_LINES = 60;

    private final Menu parent;
    private final EnchantmentId id;

    DetailMenu(Services services, Player player, Menu parent, EnchantmentId id) {
        super(services, player, Permissions.USE, 3, services.messages().render(MessageKey.DETAIL_TITLE),
                services.registry().snapshot().definition(id).map(EnchantmentDefinition::rarity)
                        .map(Background::detail).orElse(Background.plain(3)));
        this.parent = parent;
        this.id = id;
    }

    /** Looks the enchantment up every time, because it may have changed since the menu opened. */
    @Override
    protected void draw() {
        button(18, icon(Icon.BACK, text(MessageKey.GUI_BACK)), click -> parent.open());
        button(26, icon(Icon.CLOSE, text(MessageKey.GUI_CLOSE)), click -> player.closeInventory());
        RegisteredEnchantment entry = services.registry().snapshot().find(id).orElse(null);
        if (entry == null) {
            show(4, icon(Material.BARRIER, text(MessageKey.UNKNOWN_ENCHANTMENT,
                    Placeholder.unparsed("input", id.toString()))));
            return;
        }
        EnchantmentDefinition definition = entry.definition();
        List<Component> lore = new ArrayList<>(Descriptions.details(services, definition));
        if (player.hasPermission(Permissions.ADMIN)) {
            lore.add(Component.text(id.toString(), NamedTextColor.DARK_GRAY));
        }
        show(4, bookIcon(definition.rarity(), Descriptions.nameWithBadge(services, definition), lore));

        button(10, Permissions.ADMIN, icon(Material.WRITABLE_BOOK, text(MessageKey.DETAIL_YAML), yaml(definition)),
                click -> { });
        button(11, Permissions.GIVE, icon(Material.BOOK, text(MessageKey.DETAIL_BOOK),
                text(MessageKey.DETAIL_BOOK_HINT)), click -> giveBook(click.isRightClick()));
        button(12, Permissions.EDIT, icon(definition.enabled() ? Material.LIME_DYE : Material.GRAY_DYE,
                text(MessageKey.DETAIL_TOGGLE),
                text(definition.enabled() ? MessageKey.INFO_STATE_ON : MessageKey.INFO_STATE_OFF)), click -> toggle());
        button(13, Permissions.EXPORT, icon(Material.PAPER, text(MessageKey.DETAIL_EXPORT)), click -> export());
        for (ObtainSource source : ObtainSource.values()) {
            sourceButton(20 + 2 * source.ordinal(), source, definition);
        }
        if (!entry.builtin()) {
            button(14, Permissions.EDIT, icon(Material.ANVIL, text(MessageKey.DETAIL_EDIT)),
                    click -> Menus.edit(services, player, id));
            button(16, Permissions.DELETE, icon(Material.TNT, text(MessageKey.DETAIL_DELETE)),
                    click -> confirmDelete());
        }
    }

    private List<Component> yaml(EnchantmentDefinition definition) {
        List<Component> lines = new ArrayList<>();
        services.definitions().toYaml(definition).lines().limit(MAX_YAML_LINES)
                .forEach(line -> lines.add(Text.plainItem(line, NamedTextColor.GRAY)));
        return lines;
    }

    private void giveBook(boolean highest) {
        services.registry().snapshot().definition(id).ifPresent(definition -> player.getInventory()
                .addItem(services.items().createBook(definition, highest ? definition.maxLevel() : 1)).values()
                .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest)));
    }

    private void toggle() {
        run(entry -> {
            boolean enabled = !entry.definition().enabled();
            services.definitions().setEnabled(entry, enabled);
            services.send(player, enabled ? MessageKey.ENABLED : MessageKey.DISABLED, idPlaceholder());
            redraw();
        });
    }

    private void sourceButton(int slot, ObtainSource source, EnchantmentDefinition definition) {
        boolean possible = definition.rarity().sources().contains(source);
        boolean on = possible && definition.sources().contains(source);
        List<Component> lore = new ArrayList<>();
        lore.add(text(on ? MessageKey.INFO_STATE_ON : MessageKey.INFO_STATE_OFF));
        if (!possible) {
            lore.add(text(MessageKey.DETAIL_SOURCE_RARITY));
        } else if (!services.configuration().active().settings().obtaining().enabled().contains(source)) {
            lore.add(text(MessageKey.DETAIL_SOURCE_OFF));
        }
        button(slot, Permissions.EDIT, icon(Descriptions.icon(source), text(MessageKey.SOURCE_TOGGLE,
                Placeholder.component("source", Descriptions.source(services, source))), lore), click ->
                run(entry -> {
                    if (possible) {
                        services.definitions().setObtainable(entry, source,
                                !entry.definition().sources().contains(source));
                    }
                    redraw();
                }));
    }

    private void export() {
        run(entry -> services.send(player, MessageKey.EXPORTED,
                Placeholder.unparsed("file", services.definitions().export(entry.definition()))));
    }

    private void confirmDelete() {
        new ChoiceMenu(services, player, Permissions.DELETE, text(MessageKey.CONFIRM_DELETE_TITLE, idPlaceholder()),
                List.of(new ChoiceMenu.Choice(Material.TNT, text(MessageKey.CONFIRM_DELETE, idPlaceholder()),
                                () -> run(entry -> {
                                    services.definitions().delete(entry);
                                    services.send(player, MessageKey.DELETED, idPlaceholder());
                                    parent.open();
                                })),
                        new ChoiceMenu.Choice(Material.ARROW, text(MessageKey.CONFIRM_CANCEL), this::open))).open();
    }

    private interface FileAction {
        void run(RegisteredEnchantment entry) throws IOException;
    }

    private void run(FileAction action) {
        RegisteredEnchantment entry = services.registry().snapshot().find(id).orElse(null);
        if (entry == null) {
            redraw();
            return;
        }
        try {
            action.run(entry);
        } catch (IOException exception) {
            services.send(player, MessageKey.ACTION_FAILED, Placeholder.unparsed("reason", exception.getMessage()));
        }
    }

    private TagResolver idPlaceholder() {
        return Placeholder.unparsed("id", id.toString());
    }
}
