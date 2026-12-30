package io.github.azenenen.burenchant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

class BurEnchantPluginTest extends PluginTestBase {

    private static final String CUSTOM = """
            # A comment that must survive.
            schema-version: 1
            id: t:custom
            display: {name: Custom}
            settings: {enabled: true, max-level: 2}
            targets: {groups: [SWORDS]}
            activation: {trigger: player_attack}
            effects: [{type: ignite, duration-ticks: 40}]
            """;

    private BurEnchantApi api() {
        return server.getServicesManager().load(BurEnchantApi.class);
    }

    private boolean isLoaded(String id) {
        return api().enchantment(NamespacedKey.fromString(id)).isPresent();
    }

    @Test
    void enablesCreatesFilesAndDisables() {
        assertTrue(plugin.isEnabled());
        assertTrue(Files.exists(file("config.yml")));
        assertTrue(Files.exists(file("messages.yml")));
        assertTrue(Files.exists(file("enchantments/builtin/inferno.yml")));
        assertEquals(57, api().enchantments().size());
        server.getPluginManager().disablePlugin(plugin);
        assertFalse(plugin.isEnabled());
    }

    @Test
    void metadataDeclaresSupportedApiAndExpandedVersion() {
        assertEquals("BurEnchant", plugin.getPluginMeta().getName());
        assertEquals("1.21", plugin.getPluginMeta().getAPIVersion());
        assertTrue(plugin.getPluginMeta().getVersion().matches("\\d+\\.\\d+\\.\\d+"));
    }

    @Test
    void ordinaryPlayersOnlyGetPlayerCommands() {
        String help = run("be help");
        assertTrue(help.contains("/be list"), help);
        assertFalse(help.contains("/be give"), help);
        for (String command : List.of("give x inferno", "apply inferno", "remove inferno", "create", "editor",
                "enable inferno", "disable inferno", "delete t:custom", "validate", "reload", "export inferno",
                "import x.yml", "debug")) {
            assertTrue(run("be " + command).contains("You do not have permission"), command);
        }
        assertEquals(List.of("help", "menu", "list", "info", "rarities"), server.getCommandTabComplete(player, "be "));
    }

    @Test
    void giveApplyAndRemove() {
        player.setOp(true);
        assertTrue(run("be give " + player.getName() + " inferno 3").contains("Gave"));
        ItemStack book = player.getInventory().getItem(0);
        assertEquals(Material.ENCHANTED_BOOK, book.getType());
        assertEquals(Map.of(new NamespacedKey("burenchant", "inferno"), 3), api().enchantmentsOn(book));

        player.getInventory().setItemInMainHand(new ItemStack(Material.DIAMOND_SWORD));
        assertTrue(run("be apply inferno 9").contains("from 1 to 5"));
        assertTrue(run("be apply swift").contains("does not fit"));
        assertTrue(run("be apply inferno 2").contains("Applied Inferno"));
        assertTrue(run("be apply frostbite").contains("conflicts with Inferno"));
        assertTrue(run("be remove inferno").contains("Removed Inferno"));
        assertTrue(run("be remove inferno").contains("does not have"));
        assertTrue(run("be give Nobody inferno").contains("Player not found"));
        assertTrue(run("be give x").contains("Usage: /be give"));
        assertTrue(run("be apply ../x").contains("Unknown enchantment"));
    }

    @Test
    void reloadIsAllOrNothing() throws IOException {
        player.setOp(true);
        Files.writeString(file("enchantments/custom/a.yml"), CUSTOM);
        assertTrue(run("be reload").contains("Reloaded. 58 enchantments"));
        assertTrue(isLoaded("t:custom"));

        // A broken definition also holds back a valid change to the messages.
        Files.writeString(file("enchantments/custom/a.yml"), CUSTOM.replace("ignite", "ignit"));
        Files.writeString(file("messages.yml"), "prefix: 'CHANGED '\n");
        String output = run("be reload");
        assertTrue(output.contains("Reload failed"), output);
        assertTrue(output.contains("custom/a.yml -> effects[1].type"), output);
        assertFalse(output.contains("CHANGED"), output);
        assertTrue(isLoaded("t:custom"));

        // A broken setting holds back a valid definition.
        Files.writeString(file("enchantments/custom/a.yml"), CUSTOM.replace("t:custom", "t:other"));
        Files.writeString(file("config.yml"), "config-version: 9\n");
        assertTrue(run("be reload").contains("Reload failed"));
        assertFalse(isLoaded("t:other"));
    }

    @Test
    void duplicateIdIsReported() throws IOException {
        player.setOp(true);
        Files.writeString(file("enchantments/custom/a.yml"), CUSTOM.replace("t:custom", "burenchant:inferno"));
        assertTrue(run("be validate").contains("already used by enchantments/builtin/inferno.yml"));
    }

    @Test
    void enableAndDisableKeepTheRestOfTheFile() throws IOException {
        player.setOp(true);
        Files.writeString(file("enchantments/custom/a.yml"), CUSTOM);
        run("be reload");
        assertTrue(run("be disable t:custom").contains("Turned off"));
        assertTrue(Files.readString(file("enchantments/custom/a.yml")).contains("# A comment that must survive."));
        run("be reload");
        assertFalse(api().enchantment(new NamespacedKey("t", "custom")).orElseThrow().enabled());
        assertTrue(run("be enable t:custom").contains("Turned on"));
        assertTrue(run("be disable inferno").contains("Turned off"));
    }

    @Test
    void deleteNeedsConfirmationAndKeepsABackup() throws IOException {
        player.setOp(true);
        Files.writeString(file("enchantments/custom/a.yml"), CUSTOM);
        run("be reload");
        assertTrue(run("be delete t:custom").contains("confirm"));
        assertTrue(isLoaded("t:custom"));
        assertTrue(run("be delete t:custom confirm").contains("Deleted"));
        assertFalse(isLoaded("t:custom"));
        assertFalse(Files.exists(file("enchantments/custom/a.yml")));
        try (var backups = Files.list(file("backups"))) {
            assertEquals(1, backups.count());
        }
        assertTrue(run("be delete inferno confirm").contains("built in"));
    }

    @Test
    void exportAndImport() throws IOException {
        player.setOp(true);
        assertTrue(run("be export inferno").contains("exports/burenchant.inferno.yml"));
        String exported = Files.readString(file("exports/burenchant.inferno.yml"));
        Files.writeString(file("imports/copy.yml"), exported.replace("burenchant:inferno", "t:copy"));
        assertTrue(run("be import copy.yml").contains("Imported t:copy"));
        assertTrue(isLoaded("t:copy"));
        assertTrue(run("be import copy.yml").contains("already exists"));
        assertTrue(run("be import copy.yml replace").contains("Imported"));
        assertTrue(run("be import ../config.yml").contains("plain file name"));
        assertTrue(run("be import missing.yml").contains("ERROR"));
    }
}
