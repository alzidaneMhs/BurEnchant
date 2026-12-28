package io.github.azenenen.burenchant.obtaining;

import io.github.azenenen.burenchant.core.ConfigurationService;
import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.ObtainingSettings;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.definition.Rarity;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.item.EnchantmentItems;
import io.github.azenenen.burenchant.item.ItemEnchantments;
import io.papermc.paper.event.player.PlayerTradeEvent;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.plugin.Plugin;

/** Adds the enchantments to chest loot, librarians and the enchanting table. */
public final class ObtainingListener implements Listener {

    /** The most levels an enchanting table asks for. */
    private static final int BEST_TABLE_OFFER = 30;

    private final Plugin plugin;
    private final ConfigurationService configuration;
    private final EnchantmentItems items;
    private final BookSource source;

    /** @param random numbers from 0 (included) to 1 (excluded) */
    public ObtainingListener(Plugin plugin, ConfigurationService configuration, EnchantmentRegistry registry,
                             EnchantmentItems items, DoubleSupplier random) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.items = items;
        this.source = new BookSource(configuration, registry, random);
    }

    /** Called once for each chest, when it is opened or broken for the first time. */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onLoot(LootGenerateEvent event) {
        if (source.roll(source.settings().lootChance(event.getLootTable().getKey()))) {
            source.pick(ObtainSource.LOOTING, definition -> true).ifPresent(definition ->
                    event.getLoot().add(items.createBook(definition, source.level(definition.maxLevel()))));
        }
    }

    /** Replaces an enchanted book a villager is about to offer. Only librarians have such offers. */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onNewOffer(VillagerAcquireTradeEvent event) {
        MerchantRecipe old = event.getRecipe();
        if (!(event.getEntity() instanceof Villager) || old.getResult().getType() != Material.ENCHANTED_BOOK
                || EnchantmentItems.isBook(old.getResult()) || !source.roll(source.settings().tradeChance())) {
            return;
        }
        source.pick(ObtainSource.TRADING, definition -> true).ifPresent(definition -> {
            int level = source.level(definition.maxLevel());
            MerchantRecipe offer = new MerchantRecipe(items.createBook(definition, level), 0, old.getMaxUses(),
                    old.hasExperienceReward(), old.getVillagerExperience(), old.getPriceMultiplier());
            offer.setIngredients(List.of(new ItemStack(Material.EMERALD, price(definition, level)),
                    new ItemStack(Material.BOOK)));
            event.setRecipe(offer);
        });
    }

    /** Rarity matters most, and the level decides within a rarity. */
    private int price(EnchantmentDefinition definition, int level) {
        ObtainingSettings settings = source.settings();
        double share = (definition.rarity().ordinal() + (double) level / definition.maxLevel())
                / Rarity.values().length;
        return (int) Math.round(settings.minPrice() + (settings.maxPrice() - settings.minPrice()) * share);
    }

    /** Villagers keep their offers for good, so one made before a source was switched off is refused here. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTrade(PlayerTradeEvent event) {
        ItemStack result = event.getTrade().getResult();
        if (EnchantmentItems.isBook(result) && !source.allows(ObtainSource.TRADING, result)) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(configuration.active().messages().renderPrefixed(MessageKey.NOT_SOLD));
        }
    }

    /** The table puts its own enchantments on the item after this event, so ours follow one tick later. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        if (!source.settings().enabled().contains(ObtainSource.ENCHANTING_TABLE)
                || !source.roll(source.settings().tableChance())) {
            return;
        }
        Inventory table = event.getInventory();
        Material before = event.getItem().getType();
        Material after = before == Material.BOOK ? Material.ENCHANTED_BOOK : before;
        Map<Enchantment, Integer> added = Map.copyOf(event.getEnchantsToAdd());
        int offer = event.getExpLevelCost();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            ItemStack item = table.getItem(0);
            // The player may already have taken the item or put in another one.
            if (item != null && item.getType() == after && hasAny(item, added)) {
                enchant(table, item, offer);
            }
        });
    }

    private void enchant(Inventory table, ItemStack item, int offer) {
        var present = ItemEnchantments.read(item).levels().keySet();
        source.pick(ObtainSource.ENCHANTING_TABLE, definition -> !present.contains(definition.id())
                && items.merge(item, definition, 1).success()).ifPresent(definition -> {
                    int highest = (int) Math.ceil(definition.maxLevel() * Math.min(1.0,
                            (double) offer / BEST_TABLE_OFFER));
                    table.setItem(0, items.merge(item, definition, source.level(Math.max(1, highest))).item());
                });
    }

    private static boolean hasAny(ItemStack item, Map<Enchantment, Integer> enchantments) {
        Map<Enchantment, Integer> present = item.getItemMeta() instanceof EnchantmentStorageMeta book
                ? book.getStoredEnchants() : item.getEnchantments();
        return enchantments.keySet().stream().anyMatch(present::containsKey);
    }
}
