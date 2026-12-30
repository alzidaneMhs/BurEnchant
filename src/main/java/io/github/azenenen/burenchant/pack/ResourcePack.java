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
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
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

    private static final int FIRST_BOOK = 861001;

    private final ConfigurationService configuration;
    private final Logger logger;
    private final Set<UUID> users = new HashSet<>();
    private String includedHash = "";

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
            case AUTO -> users.contains(player.getUniqueId());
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
        if (!ID.equals(event.getID())) {
            return;
        }
        if (event.getStatus() == Status.SUCCESSFULLY_LOADED) {
            users.add(event.getPlayer().getUniqueId());
        } else {
            users.remove(event.getPlayer().getUniqueId());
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
