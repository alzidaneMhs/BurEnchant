package io.github.azenenen.burenchant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import io.github.azenenen.burenchant.item.EnchantmentItems;
import io.papermc.paper.event.player.PlayerTradeEvent;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Villager;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.loot.LootTable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Chest loot, librarians and the enchanting table. The tests fire the events a server would. */
class ObtainingTest extends PluginTestBase {

    private static final String DUNGEON = "minecraft:chests/simple_dungeon";
    private BurEnchantApi api;

    @BeforeEach
    void alwaysSucceed() throws IOException {
        api = server.getServicesManager().load(BurEnchantApi.class);
        player.setOp(true);
        settings("chance: 100", "chance: 100", "chance: 100");
    }

    /** Replaces the config by one with these settings for each source. */
    private void settings(String looting, String trading, String table, String... more) throws IOException {
        Files.writeString(file("config.yml"), "config-version: 1\nobtaining:\n  looting: {" + looting
                + "}\n  trading: {" + trading + "}\n  enchanting-table: {" + table + "}\n"
                + String.join("\n", more) + "\n");
        assertTrue(run("be reload").contains("Reloaded"));
    }

    /** Allows only one enchantment in the world. */
    private void only(String name) throws IOException {
        try (Stream<Path> files = Files.list(file("enchantments/builtin"))) {
            for (Path path : files.toList()) {
                if (!path.getFileName().toString().equals(name + ".yml")) {
                    Files.writeString(path, Files.readString(path).replace("looting: true", "looting: false")
                            .replace("trading: true", "trading: false")
                            .replace("enchanting-table: true", "enchanting-table: false"));
                }
            }
        }
        assertTrue(run("be reload").contains("Reloaded"));
    }

    private static <T> T fake(Class<T> type, Map<String, Object> answers) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (proxy, method, arguments) -> answers.get(method.getName())));
    }

    private List<ItemStack> loot(String table) {
        LootTable lootTable = fake(LootTable.class, Map.of("getKey", NamespacedKey.fromString(table)));
        List<ItemStack> loot = new ArrayList<>(List.of(new ItemStack(Material.BREAD)));
        LootGenerateEvent event =
                new LootGenerateEvent(player.getWorld(), null, null, lootTable, null, loot, false);
        event.callEvent();
        return event.getLoot();
    }

    private MerchantRecipe offer(Class<? extends AbstractVillager> seller, Material result) {
        MerchantRecipe vanilla = new MerchantRecipe(new ItemStack(result), 0, 12, true, 5, 0.2f);
        vanilla.setIngredients(List.of(new ItemStack(Material.EMERALD, 20)));
        VillagerAcquireTradeEvent event = new VillagerAcquireTradeEvent(fake(seller, Map.of()), vanilla);
        event.callEvent();
        return event.getRecipe();
    }

    private boolean canBuy(MerchantRecipe offer) {
        PlayerTradeEvent event = new PlayerTradeEvent(player, fake(Villager.class, Map.of()), offer, true, true);
        return event.callEvent();
    }

    /** Enchants like the table does and returns what lies in it afterwards. */
    private ItemStack enchant(ItemStack item, int levels, ItemStack swappedFor) {
        Inventory table = server.createInventory(null, InventoryType.DISPENSER);
        InventoryView view = fake(InventoryView.class, new HashMap<>(Map.of("getTopInventory", table)));
        table.setItem(0, item);
        new EnchantItemEvent(player, view, player.getLocation().getBlock(), item, levels,
                new HashMap<>(Map.of(Enchantment.UNBREAKING, 1)), Enchantment.UNBREAKING, 1, 0).callEvent();
        ItemStack enchanted = item;
        if (item.getType() == Material.BOOK) {
            enchanted = new ItemStack(Material.ENCHANTED_BOOK);
            enchanted.editMeta(EnchantmentStorageMeta.class,
                    meta -> meta.addStoredEnchant(Enchantment.UNBREAKING, 1, true));
        } else {
            enchanted.addUnsafeEnchantment(Enchantment.UNBREAKING, 1);
        }
        table.setItem(0, swappedFor == null ? enchanted : swappedFor);
        server.getScheduler().performOneTick();
        return table.getItem(0);
    }

    private Map<NamespacedKey, Integer> on(ItemStack item) {
        return api.enchantmentsOn(item);
    }

    @Test
    void chestsGetOneUsableBook() {
        TreeSet<String> found = new TreeSet<>();
        for (int i = 0; i < 300; i++) {
            List<ItemStack> loot = loot(DUNGEON);
            assertEquals(2, loot.size());
            assertEquals(Material.BREAD, loot.getFirst().getType());
            assertTrue(EnchantmentItems.isBook(loot.getLast()));
            on(loot.getLast()).forEach((id, level) -> {
                assertTrue(level >= 1 && level <= 5);
                found.add(id.getKey());
            });
        }
        assertTrue(found.size() > 15, found.toString());
    }

    @Test
    void onlyChestsWithAChanceGetBooks() throws IOException {
        assertEquals(1, loot("minecraft:pots/trial_chambers/corridor").size());
        assertEquals(1, loot("minecraft:chests/jungle_temple_dispenser").size());
        assertEquals(2, loot("mypack:castle/treasure").size());
        settings("chance: 0, chances: {'chests/village/*': 100, 'chests/village/village_temple': 0}", "", "");
        assertEquals(1, loot(DUNGEON).size());
        assertEquals(2, loot("minecraft:chests/village/village_fisher").size());
        assertEquals(1, loot("minecraft:chests/village/village_temple").size());
    }

    @Test
    void everySourceHasItsOwnSwitch() throws IOException {
        settings("enabled: false, chance: 100", "chance: 100", "chance: 100");
        assertEquals(1, loot(DUNGEON).size());
        assertTrue(EnchantmentItems.isBook(offer(Villager.class, Material.ENCHANTED_BOOK).getResult()));

        settings("chance: 100", "enabled: false, chance: 100", "chance: 100");
        assertEquals(2, loot(DUNGEON).size());
        assertFalse(EnchantmentItems.isBook(offer(Villager.class, Material.ENCHANTED_BOOK).getResult()));
        assertFalse(on(enchant(new ItemStack(Material.DIAMOND_SWORD), 30, null)).isEmpty());

        settings("chance: 100", "chance: 100", "enabled: false, chance: 100");
        assertTrue(on(enchant(new ItemStack(Material.DIAMOND_SWORD), 30, null)).isEmpty());
    }

    @Test
    void enchantmentsCanBeLeftOutOfASource() throws IOException {
        only("inferno");
        for (int i = 0; i < 20; i++) {
            assertEquals("inferno", on(loot(DUNGEON).getLast()).keySet().iterator().next().getKey());
        }
        run("be disable inferno");
        assertEquals(1, loot(DUNGEON).size());
    }

    @Test
    void filesFromOlderVersionsAllowEverySource() throws IOException {
        only("inferno");
        Path inferno = file("enchantments/builtin/inferno.yml");
        Files.writeString(inferno, Files.readString(inferno)
                .replaceFirst("(?s)obtaining:.*?\n\n", ""));
        assertFalse(Files.readString(inferno).contains("obtaining"));
        assertTrue(run("be reload").contains("Reloaded"));
        assertEquals(2, loot(DUNGEON).size());
    }

    @Test
    void raritiesWithoutWeightNeverAppear() throws IOException {
        settings("chance: 100", "", "", "  rarity-weights: {COMMON: 0, UNCOMMON: 0, RARE: 0, EPIC: 0, LEGENDARY: 0,"
                + " MYTHIC: 0, DIVINE: 1}");
        NamespacedKey first = on(loot(DUNGEON).getLast()).keySet().iterator().next();
        for (int i = 0; i < 20; i++) {
            assertEquals(List.of(first), List.copyOf(on(loot(DUNGEON).getLast()).keySet()));
        }
    }

    @Test
    void librariansSellBooksForEmeraldsAndABook() throws IOException {
        MerchantRecipe offer = offer(Villager.class, Material.ENCHANTED_BOOK);
        assertTrue(EnchantmentItems.isBook(offer.getResult()));
        assertEquals(List.of(Material.EMERALD, Material.BOOK),
                offer.getIngredients().stream().map(ItemStack::getType).toList());
        assertEquals(12, offer.getMaxUses());
        assertEquals(5, offer.getVillagerExperience());

        only("inferno");
        settings("", "chance: 100, min-price: 10, max-price: 24", "");
        for (int i = 0; i < 50; i++) {
            MerchantRecipe inferno = offer(Villager.class, Material.ENCHANTED_BOOK);
            int level = on(inferno.getResult()).values().iterator().next();
            // Legendary is the fifth of seven rarities, each worth two emeralds here.
            assertEquals(Math.round(18 + 2 * level / 5.0), inferno.getIngredients().getFirst().getAmount());
        }
    }

    @Test
    void otherOffersStayAsTheyAre() throws IOException {
        assertEquals(Material.BOOKSHELF, offer(Villager.class, Material.BOOKSHELF).getResult().getType());
        assertFalse(EnchantmentItems.isBook(offer(WanderingTrader.class, Material.ENCHANTED_BOOK).getResult()));
        settings("", "chance: 0", "");
        assertFalse(EnchantmentItems.isBook(offer(Villager.class, Material.ENCHANTED_BOOK).getResult()));
    }

    @Test
    void oldOffersCannotBeBoughtOnceTradingIsOff() throws IOException {
        MerchantRecipe offer = offer(Villager.class, Material.ENCHANTED_BOOK);
        assertTrue(canBuy(offer));
        settings("", "enabled: false", "");
        chat();
        assertFalse(canBuy(offer));
        assertTrue(chat().contains("not sold"));
        assertTrue(canBuy(new MerchantRecipe(new ItemStack(Material.ENCHANTED_BOOK), 12)));
    }

    @Test
    void tableAddsAFittingEnchantmentAndKeepsTheVanillaOne() {
        for (int i = 0; i < 50; i++) {
            ItemStack boots = enchant(new ItemStack(Material.DIAMOND_BOOTS), 30, null);
            assertEquals(1, boots.getEnchantmentLevel(Enchantment.UNBREAKING));
            assertEquals(1, on(boots).size());
            NamespacedKey id = on(boots).keySet().iterator().next();
            assertTrue(api.apply(new ItemStack(Material.DIAMOND_BOOTS), id, 1).isPresent(), id.toString());
        }
    }

    @Test
    void cheapOffersGiveLowLevels() throws IOException {
        only("inferno");
        boolean high = false;
        for (int i = 0; i < 200; i++) {
            assertEquals(List.of(1), List.copyOf(on(enchant(new ItemStack(Material.IRON_SWORD), 5, null)).values()));
            high |= on(enchant(new ItemStack(Material.IRON_SWORD), 30, null)).values().iterator().next() > 1;
        }
        assertTrue(high);
    }

    @Test
    void tableRespectsConflictsAndWhatIsAlreadyThere() throws IOException {
        only("inferno");
        ItemStack frost = api.apply(new ItemStack(Material.IRON_SWORD),
                new NamespacedKey("burenchant", "frostbite"), 1).orElseThrow();
        assertEquals(1, on(enchant(frost, 30, null)).size());
        ItemStack inferno = api.apply(new ItemStack(Material.IRON_SWORD),
                new NamespacedKey("burenchant", "inferno"), 1).orElseThrow();
        assertEquals(List.of(1), List.copyOf(on(enchant(inferno, 30, null)).values()));
    }

    @Test
    void booksFromTheTableHoldBothKinds() {
        ItemStack book = enchant(new ItemStack(Material.BOOK), 30, null);
        assertTrue(EnchantmentItems.isBook(book));
        assertEquals(1, ((EnchantmentStorageMeta) book.getItemMeta()).getStoredEnchantLevel(Enchantment.UNBREAKING));
    }

    @Test
    void anItemPutInAfterwardsIsNotEnchanted() {
        assertTrue(on(enchant(new ItemStack(Material.IRON_SWORD), 30, new ItemStack(Material.IRON_SWORD))).isEmpty());
        assertTrue(on(enchant(new ItemStack(Material.IRON_SWORD), 30, new ItemStack(Material.STONE))).isEmpty());
    }

    @Test
    void wrongSettingsAreReported() throws IOException {
        Files.writeString(file("config.yml"), "config-version: 1\nobtaining:\n  looting: {enabled: maybe, chance: 101}\n"
                + "  trading: {min-price: 20, max-price: 10}\n");
        String answer = run("be reload");
        assertTrue(answer.contains("obtaining.looting.enabled") && answer.contains("obtaining.looting.chance")
                && answer.contains("obtaining.trading.min-price"), answer);
        assertEquals(2, loot(DUNGEON).size(), "the previous settings stay");
    }
}
