package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Permissions;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.Category;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.Rarity;
import io.github.azenenen.burenchant.engine.RegisteredEnchantment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

/** Lists enchantments with filters. Only administrators see those that are turned off. */
final class BrowserMenu extends PagedMenu<RegisteredEnchantment> {

    private final boolean customOnly;
    private Category category;
    private Rarity rarity;
    private String search = "";
    private boolean heldOnly;

    BrowserMenu(Services services, Player player, Menu parent, boolean customOnly) {
        super(services, player, Permissions.USE, services.messages().render(MessageKey.BROWSER_TITLE), parent);
        this.customOnly = customOnly;
    }

    @Override
    protected List<RegisteredEnchantment> entries() {
        boolean admin = player.hasPermission(Permissions.ADMIN);
        Material held = player.getInventory().getItemInMainHand().getType();
        return services.registry().snapshot().all().stream()
                .filter(entry -> admin || entry.definition().enabled())
                .filter(entry -> !customOnly || !entry.builtin())
                .filter(entry -> category == null || entry.definition().category() == category)
                .filter(entry -> rarity == null || entry.definition().rarity() == rarity)
                .filter(entry -> !heldOnly || entry.definition().targets().contains(held))
                .filter(entry -> matches(entry.definition()))
                .toList();
    }

    private boolean matches(EnchantmentDefinition definition) {
        return definition.id().toString().contains(search)
                || Text.plain(definition.displayName()).toLowerCase(Locale.ROOT).contains(search);
    }

    @Override
    protected ItemStack iconOf(RegisteredEnchantment entry) {
        EnchantmentDefinition definition = entry.definition();
        List<Component> lore = new ArrayList<>(Descriptions.summary(services, definition));
        if (!definition.enabled()) {
            lore.add(text(MessageKey.INFO_STATE_OFF));
        }
        lore.add(text(MessageKey.GUI_CLICK_OPEN));
        return icon(definition.enabled() ? Material.ENCHANTED_BOOK : Material.BOOK,
                Descriptions.name(definition), lore);
    }

    @Override
    protected void onEntry(RegisteredEnchantment entry, ClickType click) {
        new DetailMenu(services, player, this, entry.definition().id()).open();
    }

    @Override
    protected void drawExtra() {
        button(46, icon(Material.CHEST, text(MessageKey.BROWSER_CATEGORY), current(category),
                text(MessageKey.GUI_CLICK_CYCLE)), click -> {
                    category = cycle(withAny(Category.values()), category, click);
                    refilter();
                });
        button(47, icon(Material.DIAMOND, text(MessageKey.BROWSER_RARITY), current(rarity),
                text(MessageKey.GUI_CLICK_CYCLE)), click -> {
                    rarity = cycle(withAny(Rarity.values()), rarity, click);
                    refilter();
                });
        button(51, icon(Material.NAME_TAG, text(MessageKey.BROWSER_SEARCH), current(search.isEmpty() ? null : search),
                text(MessageKey.GUI_CLICK_CHANGE), text(MessageKey.BROWSER_SEARCH_HINT)), click -> {
                    if (click.isRightClick()) {
                        search = "";
                        refilter();
                        return;
                    }
                    services.prompts().ask(player, input -> {
                        search = input.toLowerCase(Locale.ROOT);
                        firstPage();
                        open();
                    }, this::open, MessageKey.PROMPT_SEARCH);
                });
        button(52, icon(Material.DIAMOND_SWORD, text(MessageKey.BROWSER_HELD), yesNo(heldOnly),
                text(MessageKey.GUI_CLICK_CHANGE)), click -> {
                    heldOnly = !heldOnly;
                    refilter();
                });
    }

    private void refilter() {
        firstPage();
        redraw();
    }

    /** {@code null} stands for "any". */
    private static <T> List<T> withAny(T[] values) {
        List<T> result = new ArrayList<>();
        result.add(null);
        result.addAll(Arrays.asList(values));
        return result;
    }

    private Component current(Object value) {
        return value == null
                ? text(MessageKey.GUI_VALUE, Placeholder.component("value", text(MessageKey.GUI_ANY)))
                : value(MessageKey.GUI_VALUE, value);
    }
}
