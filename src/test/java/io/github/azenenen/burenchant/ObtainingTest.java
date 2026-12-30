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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Item;
import org.bukkit.entity.Piglin;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Villager;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.PiglinBarterEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.view.EnchantmentView;
import org.bukkit.loot.LootTable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.FishHookMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Chest loot, librarians and the enchanting table. The tests fire the events a server would. */
class ObtainingTest extends PluginTestBase {

    private static final String ONLY_SUPREME =
            "  rarity-weights: {COMMON: 0, RARE: 0, EPIC: 0, SAINT: 0, SUPREME: 1}";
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
        settings("chance: 100", "chance: 100", "", ONLY_SUPREME);
        assertEquals(1, loot(DUNGEON).size(), "no other rarity is possible in chests");
        for (int i = 0; i < 20; i++) {
            assertEquals(Set.of("SUPREME"), rarities(offer(Villager.class, Material.ENCHANTED_BOOK).getResult()));
        }
    }

    private Set<String> rarities(ItemStack item) {
        return on(item).keySet().stream().map(id -> api.enchantment(id).orElseThrow().rarity())
                .collect(Collectors.toSet());
    }

    @Test
    void everyRarityOnlyAppearsWhereItBelongs() {
        Set<String> chests = new TreeSet<>();
        Set<String> librarians = new TreeSet<>();
        Set<String> table = new TreeSet<>();
        for (int i = 0; i < 1500; i++) {
            chests.addAll(rarities(loot(DUNGEON).getLast()));
            librarians.addAll(rarities(offer(Villager.class, Material.ENCHANTED_BOOK).getResult()));
        }
        for (int i = 0; i < 300; i++) {
            table.addAll(rarities(enchant(new ItemStack(Material.BOOK), 30, null)));
        }
        assertEquals(Set.of("COMMON", "RARE", "EPIC", "SAINT"), chests);
        assertEquals(Set.of("COMMON", "RARE", "EPIC", "SAINT", "SUPREME"), librarians);
        assertEquals(Set.of("COMMON", "RARE", "EPIC"), table);
    }

    private static ItemStack vanillaBook(Enchantment enchantment) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        book.editMeta(EnchantmentStorageMeta.class, meta -> meta.addStoredEnchant(enchantment, 1, true));
        return book;
    }

    private static Set<Enchantment> stored(ItemStack book) {
        return ((EnchantmentStorageMeta) book.getItemMeta()).getStoredEnchants().keySet();
    }

    private ItemStack inChest(ItemStack item) {
        LootTable table = fake(LootTable.class, Map.of("getKey", NamespacedKey.fromString(DUNGEON)));
        LootGenerateEvent event = new LootGenerateEvent(player.getWorld(), null, null, table, null,
                new ArrayList<>(List.of(item)), false);
        event.callEvent();
        return event.getLoot().getFirst();
    }

    @Test
    void chestsNeverHoldMending() throws IOException {
        for (int i = 0; i < 50; i++) {
            ItemStack book = inChest(vanillaBook(Enchantment.MENDING));
            assertEquals(1, stored(book).size());
            assertFalse(stored(book).contains(Enchantment.MENDING));
        }
        assertEquals(Set.of(Enchantment.SWIFT_SNEAK), stored(inChest(vanillaBook(Enchantment.SWIFT_SNEAK))));

        ItemStack sword = new ItemStack(Material.IRON_SWORD);
        sword.addUnsafeEnchantment(Enchantment.MENDING, 1);
        sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 3);
        assertEquals(Map.of(Enchantment.SHARPNESS, 3), inChest(sword).getEnchantments());
        assertEquals(2, sword.getEnchantments().size(), "the original is not changed");

        settings("", "", "", "  vanilla: {enabled: false}");
        assertEquals(Set.of(Enchantment.MENDING), stored(inChest(vanillaBook(Enchantment.MENDING))));
    }

    @Test
    void fishingAndBarteringGiveNeitherSaintNorSupreme() {
        Item caught = player.getWorld().dropItem(player.getLocation(), vanillaBook(Enchantment.INFINITY));
        new PlayerFishEvent(player, caught, new FishHookMock(server, UUID.randomUUID()),
                PlayerFishEvent.State.CAUGHT_FISH).callEvent();
        assertFalse(stored(caught.getItemStack()).contains(Enchantment.INFINITY));

        List<ItemStack> outcome = new ArrayList<>(List.of(vanillaBook(Enchantment.SOUL_SPEED),
                vanillaBook(Enchantment.MENDING)));
        new PiglinBarterEvent(fake(Piglin.class, Map.of()), new ItemStack(Material.GOLD_INGOT), outcome).callEvent();
        assertEquals(Set.of(Enchantment.SOUL_SPEED), stored(outcome.getFirst()));
        assertFalse(stored(outcome.getLast()).contains(Enchantment.MENDING));
    }

    @Test
    void mobsDoNotSpawnWithSaintEquipment() {
        Skeleton skeleton = player.getWorld().spawn(player.getLocation(), Skeleton.class);
        ItemStack bow = new ItemStack(Material.BOW);
        bow.addEnchantment(Enchantment.INFINITY, 1);
        bow.addEnchantment(Enchantment.POWER, 2);
        skeleton.getEquipment().setItemInMainHand(bow);
        new CreatureSpawnEvent(skeleton, CreatureSpawnEvent.SpawnReason.DROWNED).callEvent();
        assertEquals(2, skeleton.getEquipment().getItemInMainHand().getEnchantments().size(), "may be a player's");
        new CreatureSpawnEvent(skeleton, CreatureSpawnEvent.SpawnReason.NATURAL).callEvent();
        assertEquals(Map.of(Enchantment.POWER, 2), skeleton.getEquipment().getItemInMainHand().getEnchantments());
    }

    @Test
    void librariansChooseVanillaBooksByRarity() throws IOException {
        settings("", "chance: 0, min-price: 10, max-price: 60", "", ONLY_SUPREME);
        MerchantRecipe mending = offer(Villager.class, Material.ENCHANTED_BOOK);
        assertEquals(Set.of(Enchantment.MENDING), stored(mending.getResult()));
        assertEquals(60, mending.getIngredients().getFirst().getAmount());

        settings("", "chance: 0", "");
        Set<Enchantment> sold = new HashSet<>();
        for (int i = 0; i < 300; i++) {
            sold.addAll(stored(offer(Villager.class, Material.ENCHANTED_BOOK).getResult()));
        }
        assertTrue(sold.size() > 15, sold.toString());
    }

    @Test
    void tableShowsAndGivesOnlyWhatTheRarityAllows() {
        EnchantmentOffer[] offers = {null, new EnchantmentOffer(Enchantment.INFINITY, 1, 20),
                new EnchantmentOffer(Enchantment.POWER, 3, 30)};
        ItemStack book = new ItemStack(Material.BOOK);
        new PrepareItemEnchantEvent(seeded(), fake(EnchantmentView.class, Map.of()),
                player.getLocation().getBlock(), book, offers, 15).callEvent();
        assertEquals(Enchantment.POWER, offers[2].getEnchantment());
        Enchantment shown = offers[1].getEnchantment();
        assertFalse(shown.equals(Enchantment.INFINITY));
        assertEquals(20, offers[1].getCost());

        Inventory table = server.createInventory(null, InventoryType.DISPENSER);
        EnchantItemEvent result = new EnchantItemEvent(player, fake(InventoryView.class, Map.of("getTopInventory", table)),
                player.getLocation().getBlock(), book, 20, Map.of(Enchantment.INFINITY, 1), shown,
                offers[1].getEnchantmentLevel(), 1);
        result.callEvent();
        assertEquals(Map.of(shown, offers[1].getEnchantmentLevel()), result.getEnchantsToAdd());
    }

    /** MockBukkit has no enchantment seed. */
    private PlayerMock seeded() {
        return new PlayerMock(server, "Seeded", UUID.randomUUID()) {
            @Override
            public int getEnchantmentSeed() {
                return -7;
            }
        };
    }

    @Test
    void oldRaritiesAreReplaced() throws IOException {
        Path builtin = file("enchantments/builtin/arcane_mending.yml");
        Files.writeString(builtin, Files.readString(builtin).replace("rarity: SUPREME", "rarity: LEGENDARY")
                .replace("max-level: 3", "max-level: 4"));
        Files.writeString(file("enchantments/custom/old.yml"), """
                schema-version: 1
                id: t:old
                display: {name: Old}
                settings: {max-level: 1, rarity: LEGENDARY}
                targets: {groups: [SWORDS]}
                activation: {trigger: player_attack}
                effects: [{type: ignite, duration-ticks: 40}]
                """);
        String answer = run("be reload");
        assertTrue(answer.contains("Reloaded") && answer.contains("'LEGENDARY' no longer exists, SAINT"), answer);
        assertFalse(answer.contains("arcane_mending"), answer);
        var mending = api.enchantment(new NamespacedKey("burenchant", "arcane_mending")).orElseThrow();
        assertEquals("SUPREME", mending.rarity());
        assertEquals(4, mending.maxLevel(), "other changes stay");
        assertEquals("SAINT", api.enchantment(new NamespacedKey("t", "old")).orElseThrow().rarity());
    }

    @Test
    void raritiesCanBeLookedUpAndChanged() throws IOException {
        String answer = run("be rarities");
        assertTrue(answer.contains("SUPREME (2%): librarian trades\n  BurEnchant: 7\n  Vanilla: Mending"), answer);
        settings("", "", "", "  vanilla: {rarities: {SUPREME: [mending, minecraft:sharpness]}}");
        assertTrue(run("be rarities").contains("Vanilla: Mending, Sharpness"));
        assertFalse(stored(inChest(vanillaBook(Enchantment.SHARPNESS))).contains(Enchantment.SHARPNESS));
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
        settings("", "chance: 100, min-price: 10, max-price: 20", "");
        for (int i = 0; i < 50; i++) {
            MerchantRecipe inferno = offer(Villager.class, Material.ENCHANTED_BOOK);
            int level = on(inferno.getResult()).values().iterator().next();
            // Epic is the third of five rarities, each worth two emeralds here.
            assertEquals(Math.round(14 + 2 * level / 5.0), inferno.getIngredients().getFirst().getAmount());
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
                + "  trading: {min-price: 20, max-price: 10}\n"
                + "  vanilla: {rarities: {EPIC: [mending], SAINT: [mending]}}\n");
        String answer = run("be reload");
        assertTrue(answer.contains("obtaining.looting.enabled") && answer.contains("obtaining.looting.chance")
                && answer.contains("obtaining.trading.min-price")
                && answer.contains("obtaining.vanilla.rarities.SAINT"), answer);
        assertEquals(2, loot(DUNGEON).size(), "the previous settings stay");
    }
}
