package io.github.azenenen.burenchant.item;

import io.github.azenenen.burenchant.core.ConfigurationService;
import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Messages;
import io.github.azenenen.burenchant.core.PluginSettings;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.item.EnchantmentItems.Problem;
import io.github.azenenen.burenchant.item.EnchantmentItems.Result;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;

/** Lets players put BurEnchant books on items, in an anvil or by clicking the book onto the item. */
public final class ApplicationListener implements Listener {

    /** The game refuses anvil costs of 40 and more. */
    private static final int MAX_ANVIL_COST = 39;

    /** Everything from one book or item merged into another item. */
    private record Merge(ItemStack item, int addedLevels, Result firstProblem) {
        private boolean changed() {
            return addedLevels > 0;
        }
    }

    private final ConfigurationService configuration;
    private final EnchantmentRegistry registry;
    private final EnchantmentItems items;

    public ApplicationListener(ConfigurationService configuration, EnchantmentRegistry registry,
                               EnchantmentItems items) {
        this.configuration = configuration;
        this.registry = registry;
        this.items = items;
    }

    /** Builds on the vanilla result, so ordinary enchantments and repairs keep working. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent event) {
        ItemStack first = event.getInventory().getFirstItem();
        ItemStack second = event.getInventory().getSecondItem();
        if (!settings().anvil() || first == null || second == null
                || second.getType() != Material.ENCHANTED_BOOK && second.getType() != first.getType()) {
            return;
        }
        Map<EnchantmentId, Integer> added = ItemEnchantments.read(second).levels();
        if (added.isEmpty()) {
            return;
        }
        ItemStack vanilla = event.getResult();
        boolean hasVanilla = vanilla != null && !vanilla.isEmpty();
        Merge merge = merge(hasVanilla ? vanilla : first, added);
        if (merge.changed()) {
            int cost = merge.addedLevels() * settings().costPerLevel()
                    + (hasVanilla ? event.getView().getRepairCost() : 0);
            event.setResult(merge.item());
            event.getView().setRepairCost(Math.max(1, Math.min(MAX_ANVIL_COST, cost)));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!settings().dragAndDrop() || event.getClick() != ClickType.LEFT
                || !(event.getWhoClicked() instanceof Player player) || player.getGameMode() == GameMode.CREATIVE
                || event.getClickedInventory() != player.getInventory()) {
            return;
        }
        ItemStack book = event.getCursor();
        ItemStack target = event.getCurrentItem();
        if (!EnchantmentItems.isBook(book) || book.getAmount() != 1 || target == null || target.isEmpty()
                || target.getType() == Material.ENCHANTED_BOOK) {
            return;
        }
        Merge merge = merge(target, ItemEnchantments.read(book).levels());
        if (!merge.changed()) {
            if (merge.firstProblem() != null && merge.firstProblem().problem() != Problem.WRONG_ITEM) {
                event.setCancelled(true);
                player.sendMessage(describe(messages(), merge.firstProblem()));
            }
            return;
        }
        event.setCancelled(true);
        int cost = merge.addedLevels() * settings().costPerLevel();
        if (player.getLevel() < cost) {
            player.sendMessage(messages().renderPrefixed(MessageKey.PROBLEM_COST,
                    Placeholder.unparsed("cost", Integer.toString(cost))));
            return;
        }
        player.setLevel(player.getLevel() - cost);
        event.setCurrentItem(merge.item());
        event.getView().setCursor(null);
    }

    /** Explains why an enchantment could not be put on an item. */
    public static Component describe(Messages messages, Result result) {
        MessageKey key = switch (result.problem()) {
            case DISABLED -> MessageKey.PROBLEM_DISABLED;
            case WRONG_ITEM -> MessageKey.PROBLEM_WRONG_ITEM;
            case STACKED -> MessageKey.PROBLEM_STACKED;
            case CONFLICT -> MessageKey.PROBLEM_CONFLICT;
            case SECOND_SUPREME -> MessageKey.PROBLEM_SECOND_SUPREME;
            case NO_IMPROVEMENT -> MessageKey.PROBLEM_NO_IMPROVEMENT;
            case LEVEL_OUT_OF_RANGE, NONE ->
                    throw new IllegalArgumentException("Not a player-facing problem: " + result.problem());
        };
        return messages.renderPrefixed(key, Placeholder.unparsed("other",
                result.blocker() == null ? "" : Text.plain(result.blocker().displayName())));
    }

    private Merge merge(ItemStack target, Map<EnchantmentId, Integer> added) {
        ItemStack item = target;
        int levels = 0;
        Result problem = null;
        for (Map.Entry<EnchantmentId, Integer> entry : added.entrySet()) {
            EnchantmentDefinition definition = registry.snapshot().definition(entry.getKey()).orElse(null);
            if (definition == null) {
                continue;
            }
            Result result = items.merge(item, definition, entry.getValue());
            if (result.success()) {
                item = result.item();
                levels += ItemEnchantments.read(item).levels().get(definition.id());
            } else if (problem == null) {
                problem = result;
            }
        }
        return new Merge(item, levels, problem);
    }

    private PluginSettings settings() {
        return configuration.active().settings();
    }

    private Messages messages() {
        return configuration.active().messages();
    }
}
