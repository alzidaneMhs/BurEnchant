package io.github.azenenen.burenchant.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.definition.CooldownScope;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CooldownServiceTest {

    private static final EnchantmentId A = EnchantmentId.parse("t:a");
    private static final EnchantmentId B = EnchantmentId.parse("t:b");
    private static final UUID ONE = new UUID(0, 1);
    private static final UUID TWO = new UUID(0, 2);

    /** Starts just before the clock overflows, which System.nanoTime may do. */
    private long now = Long.MAX_VALUE - 1000;
    private final CooldownService cooldowns = new CooldownService(() -> now);

    @Test
    void endsAfterItsDuration() {
        cooldowns.start(CooldownScope.PLAYER, A, ONE, "", 20);
        now += 999_999_999L;
        assertFalse(cooldowns.isReady(CooldownScope.PLAYER, A, ONE, ""));
        now += 1;
        assertTrue(cooldowns.isReady(CooldownScope.PLAYER, A, ONE, ""));
    }

    @Test
    void scopesDoNotCollide() {
        cooldowns.start(CooldownScope.PLAYER, A, ONE, "x", 20);
        assertTrue(cooldowns.isReady(CooldownScope.PLAYER, A, TWO, "x"));
        assertTrue(cooldowns.isReady(CooldownScope.PLAYER, B, ONE, "x"));
        assertTrue(cooldowns.isReady(CooldownScope.ITEM, A, ONE, "x"));

        cooldowns.start(CooldownScope.ITEM, A, ONE, "x", 20);
        assertFalse(cooldowns.isReady(CooldownScope.ITEM, A, TWO, "x"));
        assertTrue(cooldowns.isReady(CooldownScope.ITEM, A, ONE, "y"));

        cooldowns.start(CooldownScope.ENCHANTMENT, A, ONE, "x", 20);
        assertFalse(cooldowns.isReady(CooldownScope.ENCHANTMENT, A, TWO, "y"));
        assertTrue(cooldowns.isReady(CooldownScope.ENCHANTMENT, B, ONE, "x"));

        cooldowns.start(CooldownScope.GLOBAL, A, ONE, "x", 20);
        assertFalse(cooldowns.isReady(CooldownScope.GLOBAL, B, TWO, "y"));
    }

    @Test
    void expiredEntriesAreRemovedWhileRunning() {
        for (int i = 0; i < 100_000; i++) {
            cooldowns.start(CooldownScope.PLAYER, A, new UUID(1, i), "", 1);
            now += 50_000_000L;
        }
        assertTrue(cooldowns.size() <= 2048, () -> "still " + cooldowns.size());
        cooldowns.removeExpired();
        assertEquals(0, cooldowns.size());
    }
}
