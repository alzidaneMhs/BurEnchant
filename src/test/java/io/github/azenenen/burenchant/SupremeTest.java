package io.github.azenenen.burenchant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.entity.ZombieMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

/** Plaguebringer, Final Cataclysm, Chrono Shift and the rule of one Supreme enchantment for each item. */
class SupremeTest extends PluginTestBase {

    /** MockBukkit cannot show particles. */
    private static final class QuietWorld extends WorldMock {
        @Override
        public void spawnParticle(Particle particle, Location location, int count) {
        }

        @Override
        public void spawnParticle(Particle particle, Location location, int count, double x, double y, double z,
                                  double extra) {
        }
    }

    private final List<String> actionBars = new ArrayList<>();
    /** Whether each damage to a zombie counted as done by an enchantment. */
    private final List<Boolean> activating = new ArrayList<>();
    private WorldMock world;

    @BeforeEach
    void enterWorld() {
        world = new QuietWorld();
        server.addWorld(world);
        player = new PlayerMock(server, "Fighter") {
            @Override
            public void sendActionBar(Component message) {
                actionBars.add(PlainTextComponentSerializer.plainText().serialize(message));
            }
        };
        server.addPlayer(player);
        player.teleport(new Location(world, 0, 10, 0));
    }

    private BurEnchantApi api() {
        return server.getServicesManager().load(BurEnchantApi.class);
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey("burenchant", name);
    }

    private ItemStack enchanted(Material material, String enchantment, int level) {
        return api().apply(new ItemStack(material), key(enchantment), level).orElseThrow();
    }

    private <E extends Entity> E at(double x, Class<E> type) {
        return world.spawn(new Location(world, x, 10, 0), type);
    }

    /** Remembers the last damage, which MockBukkit does not. */
    private Zombie zombie(double x) {
        ZombieMock zombie = new ZombieMock(server, UUID.randomUUID()) {
            private double last;

            @Override
            public void damage(double amount, Entity source) {
                activating.add(api().isActivating());
                super.damage(amount, source);
            }

            @Override
            public double getLastDamage() {
                return last;
            }

            @Override
            public void setLastDamage(double damage) {
                last = damage;
            }
        };
        zombie.setLocation(new Location(world, x, 10, 0));
        server.registerEntity(zombie);
        return zombie;
    }

    @SuppressWarnings({"deprecation", "removal"})
    private double attack(LivingEntity target, double damage) {
        EntityDamageByEntityEvent event =
                new EntityDamageByEntityEvent(player, target, DamageCause.ENTITY_ATTACK, damage);
        event.callEvent();
        return event.getDamage();
    }

    @Test
    void corruptionHurtsEverySecondAndSpreadsToMonstersOnly() {
        player.getInventory().setItemInMainHand(enchanted(Material.IRON_SWORD, "plaguebringer", 1));
        Zombie target = zombie(1);
        Zombie near = zombie(4);
        Zombie chained = zombie(7);
        Zombie far = zombie(30);
        Cow cow = at(2, Cow.class);
        double cowHealth = cow.getHealth();
        attack(target, 5);
        server.getScheduler().performTicks(19);
        assertEquals(20, target.getHealth());
        server.getScheduler().performTicks(1);
        assertEquals(18, target.getHealth(), 1e-9);
        server.getScheduler().performTicks(300);
        assertEquals(8, target.getHealth(), 1e-9, "six times, and it never comes back");
        assertEquals(8, near.getHealth(), 1e-9);
        assertEquals(8, chained.getHealth(), 1e-9, "from one monster to the next");
        assertEquals(20, far.getHealth());
        assertEquals(cowHealth, cow.getHealth());
    }

    @Test
    void anotherHitOnlyStartsTheTimeOver() {
        player.getInventory().setItemInMainHand(enchanted(Material.IRON_SWORD, "plaguebringer", 1));
        Zombie target = zombie(1);
        attack(target, 1);
        server.getScheduler().performTicks(40);
        assertEquals(16, target.getHealth(), 1e-9);
        attack(target, 1);
        attack(target, 1);
        server.getScheduler().performTicks(300);
        assertEquals(4, target.getHealth(), 1e-9);
    }

    @Test
    void corruptionIsNoHitOfThePlayerAndEndsWhenTheyLeave() {
        player.getInventory().setItemInMainHand(enchanted(Material.IRON_SWORD, "plaguebringer", 1));
        Zombie target = zombie(1);
        attack(target, 1);
        server.getScheduler().performTicks(20);
        assertEquals(List.of(true), activating);
        player.disconnect();
        server.getScheduler().performTicks(60);
        assertEquals(18, target.getHealth(), 1e-9);
    }

    @Test
    void cataclysmChargesThenReleasesOneWave() {
        player.getInventory().setItemInMainHand(enchanted(Material.IRON_SWORD, "final_cataclysm", 1));
        Zombie target = at(1, Zombie.class);
        Warden near = at(3, Warden.class);
        Zombie far = at(20, Zombie.class);
        Cow cow = at(2, Cow.class);
        double boss = near.getHealth();
        double cowHealth = cow.getHealth();
        for (int i = 0; i < 9; i++) {
            assertEquals(10, attack(target, 10));
        }
        assertEquals(List.of(), actionBars);
        assertEquals(10, attack(target, 10), "this hit only finishes the charge");
        assertEquals(List.of("Final Cataclysm is ready"), actionBars);
        assertEquals(boss, near.getHealth());
        assertEquals(30, attack(target, 10), 1e-9);
        assertEquals(boss - 20, near.getHealth(), 1e-9);
        assertEquals(20, far.getHealth());
        assertEquals(cowHealth, cow.getHealth());
        assertEquals(10, attack(target, 10), "it has to charge again");
    }

    @Test
    void cataclysmExecutesWeakMonstersButNoBosses() {
        player.getInventory().setItemInMainHand(enchanted(Material.IRON_SWORD, "final_cataclysm", 1));
        Zombie weak = at(1, Zombie.class);
        weak.setHealth(5);
        attack(weak, 100);
        assertTrue(attack(weak, 1) >= 500);
        Warden boss = at(2, Warden.class);
        boss.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(500);
        boss.setHealth(100);
        attack(boss, 100);
        assertEquals(21, attack(boss, 1), 1e-9);
    }

    @Test
    void chronoShiftSpeedsUpAfterAKill() {
        player.getInventory().setItemInMainHand(enchanted(Material.DIAMOND_AXE, "chrono_shift", 2));
        Zombie target = at(1, Zombie.class);
        attack(target, 1);
        assertFalse(player.hasPotionEffect(PotionEffectType.SPEED));
        target.setKiller(player);
        target.setHealth(0);
        assertNotNull(player.getPotionEffect(PotionEffectType.SPEED));
        assertEquals(2, player.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
        assertEquals(140, player.getPotionEffect(PotionEffectType.SPEED).getDuration());
    }

    @Test
    void anItemTakesOneSupremeEnchantment() {
        player.setOp(true);
        ItemStack sword = enchanted(Material.IRON_SWORD, "plaguebringer", 1);
        assertTrue(api().apply(sword, key("final_cataclysm"), 1).isEmpty());
        assertTrue(api().apply(sword, key("chain_lightning"), 1).isEmpty());
        ItemStack mixed = api().apply(sword, key("chrono_shift"), 1).orElseThrow();
        assertEquals(Map.of(key("plaguebringer"), 1, key("chrono_shift"), 1), api().enchantmentsOn(mixed));
        player.getInventory().setItemInMainHand(mixed);
        String answer = run("be apply final_cataclysm");
        assertTrue(answer.contains("already has the Supreme enchantment Plaguebringer"), answer);
        assertTrue(api().apply(enchanted(Material.ENCHANTED_BOOK, "meteor", 1), key("plaguebringer"), 1).isEmpty(),
                "books as well");
        ItemStack changed = api().remove(mixed, key("plaguebringer")).orElseThrow();
        assertTrue(api().apply(changed, key("final_cataclysm"), 1).isPresent());
    }

    @Test
    void enchantmentsWithOneLevelShowNoNumber() {
        assertEquals("Plaguebringer", PlainTextComponentSerializer.plainText().serialize(
                enchanted(Material.IRON_SWORD, "plaguebringer", 1).lore().getFirst()));
        assertEquals("Chrono Shift I", PlainTextComponentSerializer.plainText().serialize(
                enchanted(Material.IRON_SWORD, "chrono_shift", 1).lore().getFirst()));
    }
}
