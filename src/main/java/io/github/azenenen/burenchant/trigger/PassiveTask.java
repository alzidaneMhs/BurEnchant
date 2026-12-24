package io.github.azenenen.burenchant.trigger;

import io.github.azenenen.burenchant.engine.EnchantmentEngine;
import io.github.azenenen.burenchant.engine.TriggerContext;
import java.util.function.IntSupplier;
import org.bukkit.GameMode;
import org.bukkit.Server;
import org.bukkit.entity.Player;

/** Fires {@code passive_tick}. Scheduled once per second; the interval may change on reload. */
public final class PassiveTask implements Runnable {

    private final Server server;
    private final EnchantmentEngine engine;
    private final IntSupplier intervalSeconds;
    private int elapsed;

    public PassiveTask(Server server, EnchantmentEngine engine, IntSupplier intervalSeconds) {
        this.server = server;
        this.engine = engine;
        this.intervalSeconds = intervalSeconds;
    }

    @Override
    public void run() {
        if (++elapsed < intervalSeconds.getAsInt()) {
            return;
        }
        elapsed = 0;
        if (engine.isUsed(Triggers.PASSIVE_TICK)) {
            for (Player player : server.getOnlinePlayers()) {
                if (!player.isDead() && player.getGameMode() != GameMode.SPECTATOR) {
                    engine.fire(new TriggerContext(Triggers.PASSIVE_TICK, player));
                }
            }
        }
    }
}
