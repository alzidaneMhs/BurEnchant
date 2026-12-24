package io.github.azenenen.burenchant;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Starts the whole plugin on a mocked server with one player. */
public abstract class PluginTestBase {

    protected ServerMock server;
    protected BurEnchantPlugin plugin;
    protected PlayerMock player;

    @BeforeEach
    void startPlugin() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(BurEnchantPlugin.class);
        player = server.addPlayer();
    }

    @AfterEach
    void stopPlugin() {
        MockBukkit.unmock();
    }

    protected Path file(String name) {
        return plugin.getDataFolder().toPath().resolve(name);
    }

    /** All chat messages since the last call, without colors. */
    protected String chat() {
        List<String> lines = new ArrayList<>();
        for (Component line = player.nextComponentMessage(); line != null; line = player.nextComponentMessage()) {
            lines.add(PlainTextComponentSerializer.plainText().serialize(line));
        }
        return String.join("\n", lines);
    }

    protected String run(String command) {
        chat();
        player.performCommand(command);
        return chat();
    }
}
