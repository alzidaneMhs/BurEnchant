package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.ConfigIssue;
import io.github.azenenen.burenchant.core.ConfigurationService.ReloadResult;
import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Permissions;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.engine.RegisteredEnchantment;
import io.github.azenenen.burenchant.pack.Icon;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Administration: numbers, problems and actions. */
final class DashboardMenu extends Menu {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Menu parent;

    DashboardMenu(Services services, Player player, Menu parent) {
        super(services, player, Permissions.ADMIN, 3, services.messages().render(MessageKey.ADMIN_TITLE));
        this.parent = parent;
    }

    @Override
    protected void draw() {
        Collection<RegisteredEnchantment> all = services.registry().snapshot().all();
        long builtin = all.stream().filter(RegisteredEnchantment::builtin).count();
        long off = all.stream().filter(entry -> !entry.definition().enabled()).count();
        List<ConfigIssue> issues = services.definitions().lastIssues();
        show(4, icon(Material.BEACON, text(MessageKey.ADMIN_OVERVIEW),
                text(MessageKey.ADMIN_COUNTS, Placeholder.unparsed("builtin", "" + builtin),
                        Placeholder.unparsed("custom", "" + (all.size() - builtin)),
                        Placeholder.unparsed("off", "" + off)),
                value(MessageKey.ADMIN_LAST_LOAD,
                        TIME.format(services.definitions().lastLoad().atZone(ZoneId.systemDefault())))));

        button(10, icon(Material.BOOKSHELF, text(MessageKey.ADMIN_ALL)),
                click -> new BrowserMenu(services, player, this, false).open());
        button(11, icon(Material.CHISELED_BOOKSHELF, text(MessageKey.ADMIN_CUSTOM)),
                click -> new BrowserMenu(services, player, this, true).open());
        button(12, Permissions.CREATE, icon(Material.ANVIL, text(MessageKey.ADMIN_CREATE)),
                click -> Menus.create(services, player));
        if (services.drafts().get(player) != null) {
            button(13, Permissions.CREATE, icon(Material.WRITABLE_BOOK, text(MessageKey.ADMIN_DRAFT)),
                    click -> Menus.resume(services, player));
        }
        button(14, Permissions.RELOAD, icon(Material.SPYGLASS, text(MessageKey.ADMIN_VALIDATE)), click -> {
            if (services.definitions().validate().isEmpty()) {
                services.send(player, MessageKey.VALIDATE_OK);
            }
            redraw();
        });
        button(15, Permissions.RELOAD, icon(Material.CLOCK, text(MessageKey.ADMIN_RELOAD)), click -> {
            ReloadResult result = services.reloads().reload();
            services.send(player, result.applied() ? MessageKey.RELOAD_SUCCESS : MessageKey.RELOAD_FAILED,
                    Placeholder.unparsed("count", "" + services.registry().snapshot().all().size()));
            redraw();
        });
        button(16, icon(issues.isEmpty() ? Material.LIME_DYE : Material.REDSTONE_TORCH, text(MessageKey.ADMIN_ISSUES,
                Placeholder.unparsed("count", "" + issues.size()))), click -> showIssues(issues));
        button(18, icon(Icon.BACK, text(MessageKey.GUI_BACK)), click -> parent.open());
        button(26, icon(Icon.CLOSE, text(MessageKey.GUI_CLOSE)), click -> player.closeInventory());
    }

    private void showIssues(List<ConfigIssue> issues) {
        new PickerMenu<>(services, player, Permissions.ADMIN, text(MessageKey.ISSUES_TITLE), this, issues,
                IssueIcons::of, issue -> { }).open();
    }
}
