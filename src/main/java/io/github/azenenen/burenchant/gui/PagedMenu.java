package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.pack.Background;
import io.github.azenenen.burenchant.pack.Icon;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

/** A list over several pages. The last row holds the navigation. */
abstract class PagedMenu<T> extends Menu {

    private static final int PAGE_SIZE = 45;

    private final Menu parent;
    private int page;

    /** @param parent where "back" leads, or {@code null} for no such button */
    PagedMenu(Services services, Player player, String permission, Component title, Menu parent,
              Background background) {
        super(services, player, permission, 6, title, background);
        this.parent = parent;
    }

    protected abstract List<T> entries();

    protected abstract ItemStack iconOf(T entry);

    protected abstract void onEntry(T entry, ClickType click);

    /** Entries on each page. A menu with less than this can use the free rows for its own buttons. */
    protected int pageSize() {
        return PAGE_SIZE;
    }

    /** Adds buttons, in the last row to slots 46, 47, 51 and 52. */
    protected void drawExtra() {
    }

    protected final void firstPage() {
        page = 0;
    }

    @Override
    protected final void draw() {
        List<T> entries = entries();
        int size = pageSize();
        int pages = Math.max(1, (entries.size() + size - 1) / size);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < size && page * size + i < entries.size(); i++) {
            T entry = entries.get(page * size + i);
            button(i, iconOf(entry), click -> onEntry(entry, click));
        }
        if (parent != null) {
            button(45, icon(Icon.BACK, text(MessageKey.GUI_BACK)), click -> parent.open());
        }
        if (page > 0) {
            button(48, icon(Icon.PREVIOUS, text(MessageKey.GUI_PREVIOUS)), click -> turn(-1));
        }
        show(49, icon(Icon.PAGE, text(MessageKey.GUI_PAGE, Placeholder.unparsed("page", "" + (page + 1)),
                Placeholder.unparsed("pages", "" + pages))));
        if (page < pages - 1) {
            button(50, icon(Icon.NEXT, text(MessageKey.GUI_NEXT)), click -> turn(1));
        }
        button(53, icon(Icon.CLOSE, text(MessageKey.GUI_CLOSE)), click -> close());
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
