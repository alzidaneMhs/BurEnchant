package io.github.azenenen.burenchant.core;

import io.github.azenenen.burenchant.engine.DebugLog;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Server;
import org.bukkit.entity.Player;

/** Sends activation decisions to the log and to the players who asked for them. */
public final class DebugViewers implements DebugLog {

    private final Server server;
    private final Logger logger;
    private final BooleanSupplier logEnabled;
    private final Set<UUID> viewers = new HashSet<>();

    public DebugViewers(Server server, Logger logger, BooleanSupplier logEnabled) {
        this.server = server;
        this.logger = logger;
        this.logEnabled = logEnabled;
    }

    /** Returns whether the player sees decisions from now on. */
    public boolean toggle(Player player) {
        return viewers.add(player.getUniqueId()) || !viewers.remove(player.getUniqueId());
    }

    public void remove(Player player) {
        viewers.remove(player.getUniqueId());
    }

    @Override
    public void log(Supplier<String> message) {
        boolean toLog = logEnabled.getAsBoolean();
        if (!toLog && viewers.isEmpty()) {
            return;
        }
        String text = message.get();
        if (toLog) {
            logger.info(text);
        }
        for (UUID id : viewers) {
            Player viewer = server.getPlayer(id);
            if (viewer != null) {
                viewer.sendMessage(Component.text(text, NamedTextColor.GRAY));
            }
        }
    }
}
