package io.github.azenenen.burenchant.pack;

import io.github.azenenen.burenchant.core.ConfigurationService;
import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.definition.Rarity;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipFile;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.bukkit.inventory.meta.ItemMeta;

/** Puts the resource pack into the plugin folder, offers it to players and remembers who uses it. */
public final class ResourcePack implements Listener {

    public static final String FILE = "BurEnchant-ResourcePack.zip";
    /** Lets players keep other packs of the server, such as that of Akashic, at the same time. */
    static final UUID ID = UUID.fromString("b7c1f3d2-58e4-4c0b-9a6d-2f7e81d045c9");

    /** The plugin ResourcePackManager merges the packs of all plugins into one, which always has this ID. */
    static final UUID MERGED_ID = UUID.fromString("a1b2c3d4-e5f6-4a5b-8c9d-0e1f2a3b4c5d");
    static final String MERGED_FILE = "ResourcePackManager/output/ResourcePackManager_RSP.zip";
    /** Found in every pack that includes this one. */
    private static final String MARK = "assets/burenchant/font/menu.json";

    private static final int FIRST_BOOK = 861001;

    private final ConfigurationService configuration;
    private final Logger logger;
    /** The packs with our pictures that each player has loaded. */
    private final Map<UUID, Set<UUID>> users = new HashMap<>();
    private String includedHash = "";
    private Path merged;

    public ResourcePack(ConfigurationService configuration, Logger logger) {
        this.configuration = configuration;
        this.logger = logger;
    }

    /** The custom model data of a book. Without the pack it changes nothing. */
    public static int bookModel(Rarity rarity) {
        return FIRST_BOOK + rarity.ordinal();
    }

    /**
     * Chooses the picture of an item, or that of the game for {@code null}. The newer way to do this does not exist
     * before 1.21.4, and this one still works there.
     */
    @SuppressWarnings("deprecation")
    public static void setModel(ItemMeta meta, Integer model) {
        meta.setCustomModelData(model);
    }

    /** Writes the included pack, replacing one of an older plugin version. */
    public void extract(Path folder, Function<String, InputStream> bundled) {
        merged = folder.resolveSibling(MERGED_FILE);
        try (InputStream stream = bundled.apply(FILE)) {
            if (stream == null) {
                logger.warning(FILE + " is missing from the plugin JAR");
                return;
            }
            byte[] included = stream.readAllBytes();
            includedHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(included));
            Path target = folder.resolve(FILE);
            if (Files.notExists(target) || !Arrays.equals(Files.readAllBytes(target), included)) {
                Files.write(target, included);
            }
        } catch (IOException | NoSuchAlgorithmException exception) {
            logger.log(Level.WARNING, "Could not write " + FILE, exception);
        }
    }

    public boolean isUsedBy(Player player) {
        return switch (settings().menus()) {
            case AUTO -> users.containsKey(player.getUniqueId());
            case ALWAYS -> true;
            case NEVER -> false;
        };
    }

    /** The title with the picture, or unchanged for players without the pack. */
    public Component title(Player player, Background background, Component title) {
        return isUsedBy(player) ? background.behind(title) : title;
    }

    /** What to send, or {@code null} if no link is configured. */
    ResourcePackRequest request() {
        PackSettings settings = settings();
        if (settings.url() == null) {
            return null;
        }
        String hash = settings.sha1().isEmpty() ? includedHash : settings.sha1();
        return ResourcePackRequest.resourcePackRequest()
                .packs(ResourcePackInfo.resourcePackInfo(ID, settings.url(), hash))
                .prompt(configuration.active().messages().render(MessageKey.PACK_PROMPT))
                .required(settings.required()).replace(false).build();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        ResourcePackRequest request = request();
        if (request != null) {
            event.getPlayer().sendResourcePacks(request);
        }
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent event) {
        UUID pack = event.getID();
        if (!ID.equals(pack) && !MERGED_ID.equals(pack)) {
            return;
        }
        boolean loaded = event.getStatus() == Status.SUCCESSFULLY_LOADED && (ID.equals(pack) || isMerged());
        users.compute(event.getPlayer().getUniqueId(), (player, before) -> {
            Set<UUID> packs = before == null ? new HashSet<>() : before;
            if (loaded) {
                packs.add(pack);
            } else {
                packs.remove(pack);
            }
            return packs.isEmpty() ? null : packs;
        });
    }

    /** Whether the administrator gave our pack to ResourcePackManager. */
    private boolean isMerged() {
        if (merged == null || Files.notExists(merged)) {
            return false;
        }
        try (ZipFile zip = new ZipFile(merged.toFile())) {
            return zip.getEntry(MARK) != null;
        } catch (IOException exception) {
            logger.log(Level.WARNING, "Could not read " + merged, exception);
            return false;
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        users.remove(event.getPlayer().getUniqueId());
    }

    private PackSettings settings() {
        return configuration.active().settings().resourcePack();
    }
}
