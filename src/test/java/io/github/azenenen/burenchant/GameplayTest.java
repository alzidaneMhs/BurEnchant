package io.github.azenenen.burenchant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import io.github.azenenen.burenchant.api.EnchantmentActivateEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Real events through the real plugin, with the shipped definitions set to 100 percent chance. */
class GameplayTest extends PluginTestBase {

    private LivingEntity zombie;

    @BeforeEach
    void setUp() {
        zombie = player.getWorld().spawn(player.getLocation().add(1, 0, 0), Zombie.class);
    }

    private ItemStack enchanted(Material material, String enchantment, int level) {
        return server.getServicesManager().load(BurEnchantApi.class)
                .apply(new ItemStack(material), new NamespacedKey("burenchant", enchantment), level).orElseThrow();
    }

    /** Edits a built-in file like an administrator would. */
    private void change(String enchantment, String from, String to) throws IOException {
        var file = file("enchantments/builtin/" + enchantment + ".yml");
        String text = Files.readString(file);
        assertTrue(text.contains(from), text);
        Files.writeString(file, text.replace(from, to));
        player.setOp(true);
        assertTrue(run("be reload").contains("Reloaded"));
    }

    @SuppressWarnings({"deprecation", "removal"})
    private EntityDamageByEntityEvent attack(double damage) {
        EntityDamageByEntityEvent event = new EntityDamageByEntityEvent(player, zombie, DamageCause.ENTITY_ATTACK,
                damage);
        event.callEvent();
        return event;
    }

    @SuppressWarnings({"deprecation", "removal"})
    private EntityDamageEvent hurtPlayer(DamageCause cause, double damage) {
        EntityDamageEvent event = new EntityDamageEvent(player, cause, damage);
        event.callEvent();
        return event;
    }

    @Test
    void infernoIgnitesFromYamlToGameplay() throws IOException {
        change("inferno", "{base: 15, per-level: 5}", "100");
        attack(5);
        assertEquals(0, Math.max(0, zombie.getFireTicks()), "plain hand");
        player.getInventory().setItemInMainHand(enchanted(Material.DIAMOND_SWORD, "inferno", 3));
        attack(5);
        assertEquals(80, zombie.getFireTicks());

        zombie.setFireTicks(0);
        attack(5);
        assertEquals(0, zombie.getFireTicks(), "on cooldown");
    }

    @Test
    void otherPluginsCanCancelAnActivation() throws IOException {
        change("inferno", "{base: 15, per-level: 5}", "100");
        player.getInventory().setItemInMainHand(enchanted(Material.DIAMOND_SWORD, "inferno", 1));
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void on(EnchantmentActivateEvent event) {
                assertEquals("burenchant:inferno", event.getEnchantment().toString());
                assertEquals("player_attack", event.getTrigger());
                event.setCancelled(true);
            }
        }, plugin);
        attack(5);
        assertTrue(zombie.getFireTicks() <= 0);
    }

    @Test
    void executionerNeedsAWeakTarget() {
        player.getInventory().setItemInMainHand(enchanted(Material.DIAMOND_SWORD, "executioner", 1));
        assertEquals(10, attack(10).getDamage());
        zombie.setHealth(4);
        assertEquals(11, attack(10).getDamage(), 1e-9);
    }

    @Test
    void bossSlayerOnlyHurtsBossesMore() {
        player.getInventory().setItemInMainHand(enchanted(Material.DIAMOND_SWORD, "boss_slayer", 3));
        assertEquals(10, attack(10).getDamage());
        zombie = player.getWorld().spawn(player.getLocation(), Warden.class);
        assertEquals(15.5, attack(10).getDamage(), 1e-9);
    }

    @Test
    void removedEnchantmentsAreMovedToTheBackups() throws IOException {
        for (String name : List.of("soulbound", "void_walker", "phoenix", "frost_nova", "timber")) {
            Files.writeString(file("enchantments/builtin/" + name + ".yml"),
                    Files.readString(file("enchantments/builtin/inferno.yml")).replace("burenchant:inferno",
                            "burenchant:" + name));
        }
        Files.writeString(file("enchantments/builtin/last_stand.yml"), "conflicts: [burenchant:phoenix]\n",
                StandardOpenOption.APPEND);
        player.setOp(true);
        String answer = run("be reload");
        assertTrue(answer.contains("Reloaded. 57") && !answer.contains("phoenix"), answer);
        assertFalse(Files.exists(file("enchantments/builtin/soulbound.yml")));
        try (var backups = Files.list(file("backups"))) {
            assertEquals(5, backups.count());
        }
    }

    @Test
    void featherfallOnlyReducesFallDamage() {
        player.getInventory().setBoots(enchanted(Material.IRON_BOOTS, "featherfall", 4));
        assertEquals(4, hurtPlayer(DamageCause.FALL, 10).getDamage(), 1e-9);
        assertEquals(10, hurtPlayer(DamageCause.CONTACT, 10).getDamage());
    }

    @Test
    void deathCanBePreventedButNotInTheVoid() throws IOException {
        Files.writeString(file("enchantments/custom/saved.yml"), """
                schema-version: 1
                id: burenchant:saved
                display: {name: Saved}
                settings: {max-level: 1}
                targets: {groups: [CHESTPLATES]}
                activation: {trigger: fatal_damage, cooldown: {duration-ticks: 1000}}
                effects: [{type: prevent_death, health: 6}]
                """);
        player.setOp(true);
        assertTrue(run("be reload").contains("Reloaded"));
        player.getInventory().setChestplate(enchanted(Material.IRON_CHESTPLATE, "saved", 1));
        assertFalse(hurtPlayer(DamageCause.CONTACT, 3).isCancelled());
        assertFalse(hurtPlayer(DamageCause.VOID, 100).isCancelled());
        assertTrue(hurtPlayer(DamageCause.CONTACT, 100).isCancelled());
        assertEquals(6, player.getHealth());
        assertFalse(hurtPlayer(DamageCause.CONTACT, 100).isCancelled(), "on cooldown");
    }

    @Test
    void swiftWorksWhileWorn() {
        ItemStack boots = enchanted(Material.IRON_BOOTS, "swift", 2);
        player.getInventory().setItemInMainHand(boots);
        server.getScheduler().performTicks(45);
        assertFalse(player.hasPotionEffect(PotionEffectType.SPEED));
        player.getInventory().setBoots(boots);
        server.getScheduler().performTicks(45);
        assertEquals(1, player.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
    }

    @Test
    void durabilityMasterPreventsTheLoss() throws IOException {
        change("durability_master", "{base: 10, per-level: 10}", "100");
        PlayerItemDamageEvent event =
                new PlayerItemDamageEvent(player, enchanted(Material.IRON_PICKAXE, "durability_master", 1), 2, 2);
        event.callEvent();
        assertTrue(event.isCancelled());
    }
}
