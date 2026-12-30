package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Permissions;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.pack.Background;
import io.github.azenenen.burenchant.pack.Icon;
import org.bukkit.entity.Player;

final class MainMenu extends Menu {

    MainMenu(Services services, Player player) {
        super(services, player, Permissions.USE, 3, services.messages().render(MessageKey.MAIN_TITLE),
                player.hasPermission(Permissions.ADMIN) ? Background.MAIN_ADMIN : Background.MAIN);
    }

    @Override
    protected void draw() {
        button(11, icon(Icon.BROWSE, text(MessageKey.MAIN_BROWSER)),
                click -> new BrowserMenu(services, player, this, false).open());
        show(13, icon(Icon.HELP, text(MessageKey.MAIN_HELP), text(MessageKey.MAIN_HELP_TEXT)));
        button(15, Permissions.ADMIN, icon(Icon.ADMIN, text(MessageKey.MAIN_ADMIN)),
                click -> new DashboardMenu(services, player, this).open());
        button(26, icon(Icon.CLOSE, text(MessageKey.GUI_CLOSE)), click -> player.closeInventory());
    }
}
