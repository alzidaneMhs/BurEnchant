package io.github.azenenen.burenchant.pack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.azenenen.burenchant.PluginTestBase;
import io.github.azenenen.burenchant.api.BurEnchantApi;
import io.github.azenenen.burenchant.core.ConfigurationService;
import io.github.azenenen.burenchant.definition.Rarity;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

class ResourcePackTest extends PluginTestBase {

    private static final Path PACK = Path.of("resourcepack");

    private static JsonObject json(String file) throws IOException {
        return JsonParser.parseString(Files.readString(PACK.resolve(file))).getAsJsonObject();
    }

    private static Path asset(String kind, String id, String extension) {
        return PACK.resolve("assets/burenchant/" + kind + "/" + id.replace("burenchant:", "") + extension);
    }

    private void loads(UUID pack, Status status) {
        new PlayerResourcePackStatusEvent(player, pack, status).callEvent();
    }

    private String openMenu(String command) {
        player.performCommand(command);
        return PlainTextComponentSerializer.plainText().serialize(player.getOpenInventory().title());
    }

    /** The class behind the running plugin is not reachable, so this reads the same files again. */
    private ResourcePack pack() throws IOException {
        ConfigurationService configuration =
                new ConfigurationService(plugin.getDataFolder().toPath(), plugin::getResource);
        configuration.loadInitial();
        ResourcePack pack = new ResourcePack(configuration, plugin.getLogger());
        pack.extract(plugin.getDataFolder().toPath(), plugin::getResource);
        return pack;
    }

    private void configure(String from, String to) throws IOException {
        String text = Files.readString(file("config.yml")).replace("\r\n", "\n");
        assertTrue(text.contains(from), text);
        Files.writeString(file("config.yml"), text.replace(from, to));
    }

    @Test
    void everyNumberHasItsPictureInOldAndNewGames() throws IOException {
        Map<Integer, String> expected = new TreeMap<>();
        for (Rarity rarity : Rarity.values()) {
            expected.put(ResourcePack.bookModel(rarity), "burenchant:item/book_" + rarity.name().toLowerCase());
        }
        for (Icon icon : Icon.values()) {
            expected.put(icon.model(), "burenchant:item/icon_" + icon.name().toLowerCase());
        }
        Map<Integer, String> before = new HashMap<>();
        for (JsonElement entry : json("assets/minecraft/models/item/enchanted_book.json").getAsJsonArray("overrides")) {
            before.put(entry.getAsJsonObject().getAsJsonObject("predicate").get("custom_model_data").getAsInt(),
                    entry.getAsJsonObject().get("model").getAsString());
        }
        Map<Integer, String> since = new HashMap<>();
        for (JsonElement entry : json("assets/minecraft/items/enchanted_book.json").getAsJsonObject("model")
                .getAsJsonArray("entries")) {
            since.put(entry.getAsJsonObject().get("threshold").getAsInt(),
                    entry.getAsJsonObject().getAsJsonObject("model").get("model").getAsString());
        }
        expected.forEach((number, model) -> {
            assertEquals(model, before.get(number));
            assertEquals(model, since.get(number));
            assertTrue(Files.exists(asset("models", model, ".json")), model);
            assertTrue(Files.exists(asset("textures", model, ".png")), model);
        });
        assertEquals(expected.size() + 2, before.size(), "and the end of both ranges");
        assertEquals("minecraft:item/enchanted_book", since.get(861001 + Rarity.values().length));
        assertEquals("minecraft:item/enchanted_book", since.get(861101 + Icon.values().length));
    }

    @Test
    void booksAndGemsAreAnimated() throws IOException {
        for (Rarity rarity : Rarity.values()) {
            for (String kind : new String[] {"book_", "icon_gem_"}) {
                Path texture = asset("textures", "item/" + kind + rarity.name().toLowerCase(), ".png");
                var image = ImageIO.read(texture.toFile());
                assertEquals(24 * image.getWidth(), image.getHeight(), texture.toString());
                assertTrue(Files.exists(texture.resolveSibling(texture.getFileName() + ".mcmeta")));
            }
        }
    }

    @Test
    void backgroundsCoverTheWholeMenu() throws IOException {
        Map<String, JsonObject> pictures = new HashMap<>();
        for (JsonElement provider : json("assets/burenchant/font/menu.json").getAsJsonArray("providers")) {
            if (provider.getAsJsonObject().has("chars")) {
                pictures.put(provider.getAsJsonObject().getAsJsonArray("chars").get(0).getAsString(),
                        provider.getAsJsonObject());
            }
        }
        for (Background background : Background.values()) {
            JsonObject picture = pictures.get(String.valueOf(background.letter()));
            assertEquals("burenchant:gui/" + background.name().toLowerCase() + ".png",
                    picture.get("file").getAsString());
            var image = ImageIO.read(asset("textures", picture.get("file").getAsString(), "").toFile());
            int rows = background.name().startsWith("ROWS_") ? background.name().charAt(5) - '0'
                    : background == Background.BROWSER ? 6 : 3;
            assertEquals(176, image.getWidth());
            assertEquals(114 + 18 * rows, image.getHeight());
            assertEquals(image.getHeight(), picture.get("height").getAsInt());
            for (int x = 0; x < image.getWidth(); x++) {
                for (int y = 0; y < image.getHeight(); y++) {
                    assertEquals(255, image.getRGB(x, y) >>> 24, background + " lets the old menu shine through");
                }
            }
        }
    }

    @Test
    void thePackIsWrittenToThePluginFolder() throws IOException {
        Path zip = file(ResourcePack.FILE);
        try (ZipFile file = new ZipFile(zip.toFile())) {
            assertTrue(file.getEntry("pack.mcmeta") != null && file.getEntry("pack.png") != null);
            assertTrue(file.getEntry("assets/burenchant/font/menu.json") != null);
        }
        Files.writeString(zip, "old");
        pack();
        assertTrue(Files.size(zip) > 10_000, "an old one is replaced");
    }

    @Test
    void theBookShowsTheHighestRarity() {
        BurEnchantApi api = server.getServicesManager().load(BurEnchantApi.class);
        ItemStack book = api.apply(new ItemStack(Material.ENCHANTED_BOOK), key("inferno"), 1).orElseThrow();
        assertEquals(ResourcePack.bookModel(Rarity.EPIC), model(book));
        ItemStack both = api.apply(book, key("meteor"), 1).orElseThrow();
        assertEquals(ResourcePack.bookModel(Rarity.SUPREME), model(both));
        assertEquals(ResourcePack.bookModel(Rarity.EPIC), model(api.remove(both, key("meteor")).orElseThrow()));
        assertFalse(api.remove(book, key("inferno")).orElseThrow().getItemMeta().hasCustomModelData());
        ItemStack sword = api.apply(new ItemStack(Material.IRON_SWORD), key("inferno"), 1).orElseThrow();
        assertFalse(sword.getItemMeta().hasCustomModelData(), "pictures of other plugins stay");
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey("burenchant", name);
    }

    @SuppressWarnings("deprecation")
    private static int model(ItemStack item) {
        return item.getItemMeta().getCustomModelData();
    }

    @Test
    void onlyPlayersWithThePackSeeThePictures() {
        assertEquals("BurEnchant", openMenu("be"));
        assertEquals(Material.BOOK, player.getOpenInventory().getTopInventory().getItem(13).getType());
        loads(UUID.randomUUID(), Status.SUCCESSFULLY_LOADED);
        assertEquals("BurEnchant", openMenu("be"), "another pack");
        loads(ResourcePack.ID, Status.ACCEPTED);
        assertEquals("BurEnchant", openMenu("be"));
        loads(ResourcePack.ID, Status.SUCCESSFULLY_LOADED);
        assertEquals("\uE000" + Background.MAIN.letter() + "\uE001BurEnchant", openMenu("be"));
        ItemStack help = player.getOpenInventory().getTopInventory().getItem(13);
        assertEquals(Icon.HELP.model(), model(help));
        assertTrue(openMenu("be info meteor").startsWith("\uE000" + Background.DETAIL_SUPREME.letter()));
        player.setOp(true);
        assertTrue(openMenu("be").startsWith("\uE000" + Background.MAIN_ADMIN.letter()));
        loads(ResourcePack.ID, Status.DISCARDED);
        assertEquals("BurEnchant", openMenu("be"));
    }

    @Test
    void thePackMayBePartOfTheOneFromResourcePackManager() throws IOException {
        Path merged = plugin.getDataFolder().toPath().resolveSibling(ResourcePack.MERGED_FILE);
        loads(ResourcePack.MERGED_ID, Status.SUCCESSFULLY_LOADED);
        assertEquals("BurEnchant", openMenu("be"), "nothing merged");
        Files.createDirectories(merged.getParent());
        try (ZipOutputStream other = new ZipOutputStream(Files.newOutputStream(merged))) {
            other.putNextEntry(new ZipEntry("pack.mcmeta"));
        }
        loads(ResourcePack.MERGED_ID, Status.SUCCESSFULLY_LOADED);
        assertEquals("BurEnchant", openMenu("be"), "merged without our pack");
        Files.copy(file(ResourcePack.FILE), merged, StandardCopyOption.REPLACE_EXISTING);
        loads(ResourcePack.MERGED_ID, Status.SUCCESSFULLY_LOADED);
        assertTrue(openMenu("be").startsWith("\uE000"));
        loads(ResourcePack.ID, Status.DECLINED);
        assertTrue(openMenu("be").startsWith("\uE000"), "still has the merged one");
        loads(ResourcePack.MERGED_ID, Status.DISCARDED);
        assertEquals("BurEnchant", openMenu("be"));
    }

    @Test
    void menusCanBeForcedOrSwitchedOff() throws IOException {
        player.setOp(true);
        configure("menus: AUTO", "menus: ALWAYS");
        assertTrue(run("be reload").contains("Reloaded"));
        assertTrue(openMenu("be").startsWith("\uE000"));
        configure("menus: ALWAYS", "menus: NEVER");
        assertTrue(run("be reload").contains("Reloaded"));
        loads(ResourcePack.ID, Status.SUCCESSFULLY_LOADED);
        assertEquals("BurEnchant", openMenu("be"));
    }

    @Test
    void thePackIsOnlySentWithALink() throws Exception {
        assertNull(pack().request());
        configure("url: \"\"", "url: https://example.com/pack.zip");
        var request = pack().request();
        assertEquals("https://example.com/pack.zip", request.packs().getFirst().uri().toString());
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1")
                .digest(Files.readAllBytes(file(ResourcePack.FILE)))), request.packs().getFirst().hash());
        assertFalse(request.required() || request.replace());
        assertTrue(PlainTextComponentSerializer.plainText().serialize(request.prompt()).contains("BurEnchant"));
        player.setOp(true);
        configure("url: https://example.com/pack.zip", "url: ftp://example.com");
        assertTrue(run("be reload").contains("must be a link"));
    }

    @Test
    void configurationsWithoutTheSectionStillWork() throws IOException {
        String text = Files.readString(file("config.yml"));
        Files.writeString(file("config.yml"), text.substring(0, text.indexOf("resource-pack:")));
        player.setOp(true);
        assertTrue(run("be reload").contains("Reloaded"));
        assertEquals(Component.text("x"), pack().title(player, Background.MAIN, Component.text("x")));
    }
}
