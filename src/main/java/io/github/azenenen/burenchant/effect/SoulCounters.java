package io.github.azenenen.burenchant.effect;

import io.github.azenenen.burenchant.definition.EnchantmentId;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/** Named counters stored on the player, so they survive restarts. */
public final class SoulCounters {

    private SoulCounters() {
    }

    public static boolean isValidName(String name) {
        return name.matches("[a-z0-9_]{1,32}");
    }

    public static int get(Player player, String name) {
        return player.getPersistentDataContainer().getOrDefault(key(name), PersistentDataType.INTEGER, 0);
    }

    static void set(Player player, String name, int value) {
        player.getPersistentDataContainer().set(key(name), PersistentDataType.INTEGER, value);
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey(EnchantmentId.DEFAULT_NAMESPACE, "counter_" + name);
    }
}
