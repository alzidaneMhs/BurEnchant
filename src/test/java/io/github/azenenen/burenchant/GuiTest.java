package io.github.azenenen.burenchant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import java.nio.file.Files;
import java.util.Map;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

class GuiTest extends PluginTestBase {

    private Inventory menu() {
        return player.getOpenInventory().getTopInventory();
    }

    private static String name(ItemStack item) {
        return item == null || item.getItemMeta() == null || item.getItemMeta().displayName() == null ? ""
                : PlainTextComponentSerializer.plainText().serialize(item.getItemMeta().displayName());
    }

    private InventoryClickEvent click(int rawSlot, ClickType click) {
        InventoryClickEvent event = new InventoryClickEvent(player.getOpenInventory(), InventoryType.SlotType.CONTAINER,
                rawSlot, click, InventoryAction.PICKUP_ALL);
        event.callEvent();
        server.getScheduler().performOneTick();
        return event;
    }

    private int slotOf(String name) {
        for (int slot = 0; slot < menu().getSize(); slot++) {
            if (name(menu().getItem(slot)).equals(name)) {
                return slot;
            }
        }
        throw new AssertionError("No button '" + name + "' in " + java.util.Arrays.stream(menu().getContents())
                .map(GuiTest::name).filter(text -> !text.isEmpty()).toList());
    }

    private void press(String name) {
        assertTrue(click(slotOf(name), ClickType.LEFT).isCancelled());
    }

    private void type(String text) throws Exception {
        player.chat(text);
        server.getScheduler().waitAsyncEventsFinished();
        server.getScheduler().performOneTick();
    }

    @Test
    void playersBrowseButSeeNoAdministration() {
        player.performCommand("be");
        assertThrowsNoButton("Administration");
        press("Browse enchantments");
        assertEquals("Aquatic", name(menu().getItem(0)));
        press("Inferno");
        assertThrowsNoButton("Technical view");
        assertThrowsNoButton("Get a book");
        press("Back");
        press("Category");
        assertEquals("Berserker", name(menu().getItem(0)));
    }

    private void assertThrowsNoButton(String name) {
        for (ItemStack item : menu().getContents()) {
            assertFalse(name(item).equals(name), name);
        }
    }

    @Test
    void itemsCannotBeMovedInAnyWay() {
        player.performCommand("be");
        for (ClickType type : ClickType.values()) {
            for (int slot : new int[] {11, 0, menu().getSize() + 3}) {
                player.performCommand("be");
                assertTrue(click(slot, type).isCancelled(), type + " " + slot);
            }
        }
    }

    @Test
    void losingThePermissionStopsAnOpenMenu() {
        player.setOp(true);
        player.performCommand("be info inferno");
        int slot = slotOf("Turn on or off");
        player.setOp(false);
        click(slot, ClickType.LEFT);
        assertTrue(chat().contains("You do not have permission"));
        assertTrue(server.getServicesManager().load(BurEnchantApi.class)
                .enchantment(new NamespacedKey("burenchant", "inferno")).orElseThrow().enabled());
    }

    @Test
    void createsAnEnchantmentWithoutTouchingAFile() throws Exception {
        player.setOp(true);
        player.performCommand("be create");
        type("Not Valid!");
        assertTrue(chat().contains("Not valid"));
        type("burenchant:inferno");
        assertTrue(chat().contains("already exists"));
        type("test:storm");

        press("Highest level");
        type("3");
        press("Items");
        press("SWORDS");
        press("Back");
        press("Effects");
        press("Add an effect");
        press("bonus_damage");
        press("Back");
        press("Back");

        // The required amount is missing, so the draft must not be saved yet.
        press("Review and save");
        assertNotNull(menu().getItem(slotOf("Fix the errors first")));
        press("Back");
        press("Effects");
        press("bonus_damage");
        press("amount");
        type("2 1.5");
        press("Back");
        press("Back");
        press("Conditions");
        press("Add a condition");
        press("target_is_mob");
        press("Back");
        press("Review and save");
        press("Save and activate");
        assertTrue(chat().contains("Saved and activated test:storm"));

        String yaml = Files.readString(file("enchantments/custom/test.storm.yml"));
        assertTrue(yaml.contains("per-level: 1.5"), yaml);
        assertTrue(run("be reload").contains("Reloaded. 41"));
        assertFalse(chat().contains("ERROR"));
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
        assertTrue(run("be apply test:storm 3").contains("Applied Storm"));
    }

    @Test
    void unsavedDraftIsNotLost() throws Exception {
        player.setOp(true);
        player.performCommand("be create");
        type("test:one");
        player.closeInventory();
        run("be create");
        press("Continue editing test:one");
        press("Back");
        press("Discard the changes to test:one");
        assertTrue(run("be editor").contains("no draft"));
    }

    @Test
    void bookIsAppliedByClickingItOntoAnItem() {
        BurEnchantApi api = server.getServicesManager().load(BurEnchantApi.class);
        NamespacedKey inferno = new NamespacedKey("burenchant", "inferno");
        player.getInventory().setItem(9, new ItemStack(Material.IRON_SWORD));
        player.openInventory(server.createInventory(null, 9));
        // MockBukkit does not convert slots in getItem: raw slot 18 is where it finds inventory slot 9.
        int rawSlot = 18;
        player.setItemOnCursor(api.createBook(inferno, 2).orElseThrow());

        player.setLevel(5);
        assertTrue(click(rawSlot, ClickType.LEFT).isCancelled());
        assertEquals(Map.of(), api.enchantmentsOn(player.getInventory().getItem(9)), "costs 6 levels");
        assertTrue(chat().contains("You need 6 experience levels"));

        player.setLevel(10);
        click(rawSlot, ClickType.LEFT);
        assertEquals(Map.of(inferno, 2), api.enchantmentsOn(player.getInventory().getItem(9)));
        assertEquals(4, player.getLevel());
        assertTrue(player.getItemOnCursor().isEmpty());
    }
}
