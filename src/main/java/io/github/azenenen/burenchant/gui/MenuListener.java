package io.github.azenenen.burenchant.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.Plugin;

/** Blocks every item movement while a menu is open and passes clicks on to it. */
public final class MenuListener implements Listener {

    private final Plugin plugin;

    public MenuListener(Plugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        Menu menu = menuOf(event.getView());
        if (menu == null) {
            return;
        }
        event.setCancelled(true);
        ClickType click = event.getClick();
        boolean plainClick = click.isLeftClick() || click.isRightClick();
        if (event.getClickedInventory() != event.getView().getTopInventory() || !plainClick
                || click == ClickType.DOUBLE_CLICK || click.isCreativeAction()) {
            return;
        }
        // Inventories must not be opened or closed inside this event.
        int slot = event.getSlot();
        Player player = (Player) event.getWhoClicked();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && menuOf(player.getOpenInventory()) == menu) {
                menu.click(slot, click);
            }
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (menuOf(event.getView()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof Menu menu
                && event.getReason() == InventoryCloseEvent.Reason.PLAYER) {
            menu.onClosed();
        }
    }

    /** Menus stop working when the plugin does, so none may stay open. */
    public void closeAll() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (menuOf(player.getOpenInventory()) != null) {
                player.closeInventory();
            }
        }
    }

    /** Returns {@code null} if the player looks at something else. */
    private static Menu menuOf(InventoryView view) {
        Inventory top = view.getTopInventory();
        return top != null && top.getHolder() instanceof Menu menu ? menu : null;
    }
}
