package io.github.azenenen.burenchant.engine;

import io.github.azenenen.burenchant.definition.CooldownScope;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/** Cooldowns in memory. They survive a reload and end with the server. Main thread only. */
public final class CooldownService {

    private static final long NANOS_PER_TICK = 50_000_000L;
    private static final int CLEANUP_SIZE = 1024;

    private record Key(CooldownScope scope, EnchantmentId enchantment, String owner) {
    }

    private final Map<Key, Long> expiry = new HashMap<>();
    private final LongSupplier nanoTime;
    private int cleanupSize = CLEANUP_SIZE;

    public CooldownService(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
    }

    public boolean isReady(CooldownScope scope, EnchantmentId id, UUID player, String itemId) {
        Long end = expiry.get(key(scope, id, player, itemId));
        return end == null || end - nanoTime.getAsLong() <= 0;
    }

    public void start(CooldownScope scope, EnchantmentId id, UUID player, String itemId, long ticks) {
        if (ticks <= 0) {
            return;
        }
        if (expiry.size() >= cleanupSize) {
            removeExpired();
            // Avoids scanning on every start while many cooldowns are genuinely running.
            cleanupSize = Math.max(CLEANUP_SIZE, expiry.size() * 2);
        }
        expiry.put(key(scope, id, player, itemId), nanoTime.getAsLong() + ticks * NANOS_PER_TICK);
    }

    public void removeExpired() {
        long now = nanoTime.getAsLong();
        expiry.values().removeIf(end -> end - now <= 0);
    }

    int size() {
        return expiry.size();
    }

    private static Key key(CooldownScope scope, EnchantmentId id, UUID player, String itemId) {
        return switch (scope) {
            case PLAYER -> new Key(scope, id, player.toString());
            case ITEM -> new Key(scope, id, itemId);
            case ENCHANTMENT -> new Key(scope, id, "");
            case GLOBAL -> new Key(scope, null, "");
        };
    }
}
