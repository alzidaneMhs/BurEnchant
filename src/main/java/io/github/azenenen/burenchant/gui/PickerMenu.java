package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.pack.Background;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

/** Lets the player choose one entry of a fixed list. */
final class PickerMenu<T> extends PagedMenu<T> {

    private final List<T> entries;
    private final Function<T, ItemStack> icons;
    private final Consumer<T> onPick;

    PickerMenu(Services services, Player player, String permission, Component title, Menu parent, List<T> entries,
               Function<T, ItemStack> icons, Consumer<T> onPick) {
        super(services, player, permission, title, parent, Background.plain(6));
        this.entries = entries;
        this.icons = icons;
        this.onPick = onPick;
    }

    @Override
    protected List<T> entries() {
        return entries;
    }

    @Override
    protected ItemStack iconOf(T entry) {
        return icons.apply(entry);
    }

    @Override
    protected void onEntry(T entry, ClickType click) {
        onPick.accept(entry);
    }
}
