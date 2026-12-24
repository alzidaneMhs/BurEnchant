package io.github.azenenen.burenchant.gui;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Player;

/** One unsaved draft per administrator. Kept in memory until it is saved or discarded. */
public final class DraftStore {

    private final Map<UUID, EnchantmentDraft> drafts = new HashMap<>();

    /** Returns {@code null} if the player has none. */
    public EnchantmentDraft get(Player player) {
        return drafts.get(player.getUniqueId());
    }

    public void put(Player player, EnchantmentDraft draft) {
        drafts.put(player.getUniqueId(), draft);
    }

    public void remove(Player player) {
        drafts.remove(player.getUniqueId());
    }
}
