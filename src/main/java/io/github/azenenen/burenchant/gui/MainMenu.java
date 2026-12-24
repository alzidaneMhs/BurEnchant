package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Permissions;
import io.github.azenenen.burenchant.core.Services;
import org.bukkit.Material;
import org.bukkit.entity.Player;

final class MainMenu extends Menu {

    MainMenu(Services services, Player player) {
        super(services, player, Permissions.USE, 3, services.messages().render(MessageKey.MAIN_TITLE));
    }

    @Override
    protected void draw() {
        button(11, icon(Material.ENCHANTED_BOOK, text(MessageKey.MAIN_BROWSER)),
                click -> new BrowserMenu(services, player, this, false).open());
        show(13, icon(Material.BOOK, text(MessageKey.MAIN_HELP), text(MessageKey.MAIN_HELP_TEXT)));
        button(15, Permissions.ADMIN, icon(Material.COMMAND_BLOCK, text(MessageKey.MAIN_ADMIN)),
                click -> new DashboardMenu(services, player, this).open());
        button(26, icon(Material.BARRIER, text(MessageKey.GUI_CLOSE)), click -> player.closeInventory());
    }
}
