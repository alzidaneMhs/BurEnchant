package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Services;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

/** A list over several pages. The last row holds the navigation. */
abstract class PagedMenu<T> extends Menu {

    static final int PAGE_SIZE = 45;

    private final Menu parent;
    private int page;

    /** @param parent where "back" leads, or {@code null} for no such button */
    PagedMenu(Services services, Player player, String permission, Component title, Menu parent) {
        super(services, player, permission, 6, title);
        this.parent = parent;
    }

    protected abstract List<T> entries();

    protected abstract ItemStack iconOf(T entry);

    protected abstract void onEntry(T entry, ClickType click);

    /** Adds buttons to the last row: slots 46, 47, 51 and 52 are free. */
    protected void drawExtra() {
    }

    protected final void firstPage() {
        page = 0;
    }

    @Override
    protected final void draw() {
        List<T> entries = entries();
        int pages = Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < PAGE_SIZE && page * PAGE_SIZE + i < entries.size(); i++) {
            T entry = entries.get(page * PAGE_SIZE + i);
            button(i, iconOf(entry), click -> onEntry(entry, click));
        }
        if (parent != null) {
            button(45, icon(Material.ARROW, text(MessageKey.GUI_BACK)), click -> parent.open());
        }
        if (page > 0) {
            button(48, icon(Material.SPECTRAL_ARROW, text(MessageKey.GUI_PREVIOUS)), click -> turn(-1));
        }
        show(49, icon(Material.PAPER, text(MessageKey.GUI_PAGE, Placeholder.unparsed("page", "" + (page + 1)),
                Placeholder.unparsed("pages", "" + pages))));
        if (page < pages - 1) {
            button(50, icon(Material.SPECTRAL_ARROW, text(MessageKey.GUI_NEXT)), click -> turn(1));
        }
        button(53, icon(Material.BARRIER, text(MessageKey.GUI_CLOSE)), click -> close());
        drawExtra();
    }

    /** Closing with the button must behave like closing with the key. */
    private void close() {
        player.closeInventory();
        onClosed();
    }

    private void turn(int pages) {
        page += pages;
        redraw();
    }
}
