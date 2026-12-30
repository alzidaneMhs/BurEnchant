package io.github.azenenen.burenchant.item;

import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.papermc.paper.persistence.PersistentDataContainerView;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Reads and writes the enchantments stored in an item's persistent data. Layout below
 * {@code burenchant:data}: {@code version} (int), {@code item_id} (string, not on books) and
 * {@code levels}, a container that maps each enchantment ID to its level.
 */
public final class ItemEnchantments {

    static final int DATA_VERSION = 1;

    private static final NamespacedKey DATA = key("data");
    private static final NamespacedKey VERSION = key("version");
    private static final NamespacedKey ITEM_ID = key("item_id");
    private static final NamespacedKey LEVELS = key("levels");
    private static final ItemData NONE = new ItemData(Map.of(), "");

    /** @param itemId identifies the item for item cooldowns, or empty */
    public record ItemData(Map<EnchantmentId, Integer> levels, String itemId) {
    }

    private ItemEnchantments() {
    }

    /** Never fails: data from a newer plugin version or damaged entries are treated as absent. */
    public static ItemData read(ItemStack item) {
        // Read without the item meta, which would copy the whole item for every hit and every block.
        return item == null || item.isEmpty() ? NONE : read(item.getPersistentDataContainer());
    }

    private static ItemData read(PersistentDataContainerView root) {
        PersistentDataContainer data = root.get(DATA, PersistentDataType.TAG_CONTAINER);
        if (data == null || data.getOrDefault(VERSION, PersistentDataType.INTEGER, 0) != DATA_VERSION) {
            return NONE;
        }
        PersistentDataContainer stored = data.get(LEVELS, PersistentDataType.TAG_CONTAINER);
        if (stored == null) {
            return NONE;
        }
        Map<EnchantmentId, Integer> levels = new TreeMap<>();
        for (NamespacedKey key : stored.getKeys()) {
            Integer level = stored.get(key, PersistentDataType.INTEGER);
            if (level != null && level > 0) {
                try {
                    levels.put(new EnchantmentId(key.getNamespace(), key.getKey()), level);
                } catch (IllegalArgumentException ignored) {
                    // Not written by this plugin.
                }
            }
        }
        return new ItemData(Collections.unmodifiableMap(levels),
                data.getOrDefault(ITEM_ID, PersistentDataType.STRING, ""));
    }

    /** Replaces the stored enchantments. An empty map removes all BurEnchant data. */
    static void write(ItemMeta meta, Map<EnchantmentId, Integer> levels, boolean book) {
        PersistentDataContainer root = meta.getPersistentDataContainer();
        if (levels.isEmpty()) {
            root.remove(DATA);
            return;
        }
        String itemId = read(root).itemId();
        PersistentDataContainer data = root.getAdapterContext().newPersistentDataContainer();
        PersistentDataContainer stored = root.getAdapterContext().newPersistentDataContainer();
        levels.forEach((id, level) ->
                stored.set(new NamespacedKey(id.namespace(), id.key()), PersistentDataType.INTEGER, level));
        data.set(VERSION, PersistentDataType.INTEGER, DATA_VERSION);
        data.set(LEVELS, PersistentDataType.TAG_CONTAINER, stored);
        if (!book) {
            data.set(ITEM_ID, PersistentDataType.STRING, itemId.isEmpty() ? UUID.randomUUID().toString() : itemId);
        }
        root.set(DATA, PersistentDataType.TAG_CONTAINER, data);
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey(EnchantmentId.DEFAULT_NAMESPACE, name);
    }
}
