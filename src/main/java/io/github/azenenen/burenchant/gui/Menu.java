package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.Rarity;
import io.github.azenenen.burenchant.pack.Background;
import io.github.azenenen.burenchant.pack.Icon;
import io.github.azenenen.burenchant.pack.ResourcePack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * A chest menu for one player. Buttons are found by slot, never by looking at the clicked item, and
 * the permission is checked again on every click.
 */
abstract class Menu implements InventoryHolder {

    private record Button(String permission, Consumer<ClickType> action) {
    }

    protected final Services services;
    protected final Player player;
    private final String permission;
    private final Inventory inventory;
    private final Map<Integer, Button> buttons = new HashMap<>();

    Menu(Services services, Player player, String permission, int rows, Component title) {
        this(services, player, permission, rows, title, Background.plain(rows));
    }

    /** @param background for players who use the resource pack */
    Menu(Services services, Player player, String permission, int rows, Component title, Background background) {
        this.services = services;
        this.player = player;
        this.permission = permission;
        this.inventory = Bukkit.createInventory(this, rows * 9, services.pack().title(player, background, title));
    }

    /** Fills the empty menu. */
    protected abstract void draw();

    /** Called when the player closes the menu without choosing another one. */
    protected void onClosed() {
    }

    @Override
    public final Inventory getInventory() {
        return inventory;
    }

    final void open() {
        if (allowed(permission)) {
            redraw();
            player.openInventory(inventory);
        }
    }

    final void redraw() {
        inventory.clear();
        buttons.clear();
        draw();
    }

    final void click(int slot, ClickType click) {
        Button button = buttons.get(slot);
        if (button != null && allowed(permission) && allowed(button.permission())) {
            button.action().accept(click);
        }
    }

    private boolean allowed(String required) {
        if (player.hasPermission(required)) {
            return true;
        }
        player.closeInventory();
        services.send(player, MessageKey.NO_PERMISSION);
        return false;
    }

    protected final void show(int slot, ItemStack icon) {
        inventory.setItem(slot, icon);
    }

    protected final void button(int slot, ItemStack icon, Consumer<ClickType> action) {
        button(slot, permission, icon, action);
    }

    /** Adds a button, unless the player lacks the additional permission. */
    protected final void button(int slot, String required, ItemStack icon, Consumer<ClickType> action) {
        if (player.hasPermission(required)) {
            inventory.setItem(slot, icon);
            buttons.put(slot, new Button(required, action));
        }
    }

    protected final Component text(MessageKey key, TagResolver... placeholders) {
        return Text.upright(services.messages().render(key, placeholders));
    }

    protected final Component value(MessageKey key, Object value) {
        return text(key, Placeholder.unparsed("value", String.valueOf(value)));
    }

    protected final Component yesNo(boolean value) {
        return text(MessageKey.GUI_VALUE,
                Placeholder.component("value", text(value ? MessageKey.GUI_YES : MessageKey.GUI_NO)));
    }

    /** A button that looks different with the resource pack. */
    protected final ItemStack icon(Icon icon, Component name, Component... lore) {
        return services.pack().isUsedBy(player)
                ? pictured(icon(Material.ENCHANTED_BOOK, name, lore), icon.model())
                : icon(icon.material(), name, lore);
    }

    /** An enchantment as the book of its rarity. */
    protected final ItemStack bookIcon(Rarity rarity, Component name, List<Component> lore) {
        ItemStack book = icon(Material.ENCHANTED_BOOK, name, lore);
        return services.pack().isUsedBy(player) ? pictured(book, ResourcePack.bookModel(rarity)) : book;
    }

    /** The glint would cover the picture. */
    private static ItemStack pictured(ItemStack item, int model) {
        item.editMeta(meta -> {
            ResourcePack.setModel(meta, model);
            meta.setEnchantmentGlintOverride(false);
        });
        return item;
    }

    protected static ItemStack icon(Material material, Component name, Component... lore) {
        return icon(material, name, List.of(lore));
    }

    protected static ItemStack icon(Material material, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.upright(name));
        meta.lore(new ArrayList<>(lore.stream().map(Text::upright).toList()));
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    protected static ItemStack glowing(ItemStack item, boolean glow) {
        if (glow) {
            item.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
        }
        return item;
    }

    /** The value after or before the current one, starting over at the end. */
    protected static <T> T cycle(List<T> values, T current, ClickType click) {
        int step = click.isRightClick() ? -1 : 1;
        return values.get(Math.floorMod(values.indexOf(current) + step, values.size()));
    }
}
