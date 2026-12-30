package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Permissions;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.Category;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.definition.Rarity;
import io.github.azenenen.burenchant.engine.RegisteredEnchantment;
import io.github.azenenen.burenchant.pack.Background;
import io.github.azenenen.burenchant.pack.Icon;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

/** Lists enchantments with filters, new ones first. Only administrators see those that are turned off. */
final class BrowserMenu extends PagedMenu<RegisteredEnchantment> {

    /** The first slot below the entries. */
    private static final int FILTERS = 36;

    private final boolean customOnly;
    private Category category;
    private Rarity rarity;
    private String search = "";
    private boolean heldOnly;
    private ObtainSource source;
    private boolean newOnly;

    BrowserMenu(Services services, Player player, Menu parent, boolean customOnly) {
        super(services, player, Permissions.USE, services.messages().render(MessageKey.BROWSER_TITLE), parent,
                Background.BROWSER);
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
                .filter(entry -> source == null || services.configuration().active().settings().obtaining()
                        .allows(source, entry.definition()))
                .filter(entry -> !newOnly || Descriptions.isNew(services, entry.definition()))
                .filter(entry -> matches(entry.definition()))
                .sorted(Comparator.comparing(entry -> !Descriptions.isNew(services, entry.definition())))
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
        Component name = Descriptions.nameWithBadge(services, definition);
        return definition.enabled() ? bookIcon(definition.rarity(), name, lore) : icon(Material.BOOK, name, lore);
    }

    @Override
    protected void onEntry(RegisteredEnchantment entry, ClickType click) {
        new DetailMenu(services, player, this, entry.definition().id()).open();
    }

    /** The row below the entries holds the filters. */
    @Override
    protected int pageSize() {
        return FILTERS;
    }

    @Override
    protected void drawExtra() {
        button(FILTERS + 1, icon(Icon.CATEGORY, text(MessageKey.BROWSER_CATEGORY), current(category),
                text(MessageKey.GUI_CLICK_CYCLE)), click -> {
                    category = cycle(withAny(Category.values()), category, click);
                    refilter();
                });
        button(FILTERS + 2, icon(rarity == null ? Icon.RARITY : Icon.gem(rarity), text(MessageKey.BROWSER_RARITY), current(rarity),
                text(MessageKey.GUI_CLICK_CYCLE)), click -> {
                    rarity = cycle(withAny(Rarity.values()), rarity, click);
                    refilter();
                });
        button(FILTERS + 7, icon(Icon.SEARCH, text(MessageKey.BROWSER_SEARCH), current(search.isEmpty() ? null : search),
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
        Component chosen = text(MessageKey.GUI_VALUE, Placeholder.component("value",
                source == null ? text(MessageKey.GUI_ANY) : Descriptions.source(services, source)));
        button(FILTERS + 3, source == null
                ? icon(Icon.SOURCE, text(MessageKey.BROWSER_SOURCE), chosen, text(MessageKey.GUI_CLICK_CYCLE))
                : icon(Descriptions.icon(source), text(MessageKey.BROWSER_SOURCE), chosen,
                        text(MessageKey.GUI_CLICK_CYCLE)), click -> {
                    source = cycle(withAny(ObtainSource.values()), source, click);
                    refilter();
                });
        button(FILTERS + 5, icon(Icon.NEW, text(MessageKey.BROWSER_NEW), yesNo(newOnly),
                text(MessageKey.GUI_CLICK_CHANGE)), click -> {
                    newOnly = !newOnly;
                    refilter();
                });
        button(FILTERS + 6, icon(Icon.HELD, text(MessageKey.BROWSER_HELD), yesNo(heldOnly),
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
