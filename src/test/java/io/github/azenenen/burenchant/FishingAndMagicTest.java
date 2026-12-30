package io.github.azenenen.burenchant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Comparator;
import java.util.UUID;
import java.util.function.Predicate;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Zombie;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerFishEvent.State;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.ArrowMock;
import org.mockbukkit.mockbukkit.entity.FishHookMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

/** The included enchantments of the categories FISHING and MAGIC. */
class FishingAndMagicTest extends PluginTestBase {

    /** Offers the experience total and the healing that MockBukkit lacks. */
    private static final class Mage extends PlayerMock {
        private int points;

        Mage(org.mockbukkit.mockbukkit.ServerMock server, int points) {
            super(server, "Mage", UUID.randomUUID());
            this.points = points;
        }

        @Override
        public int calculateTotalExperiencePoints() {
            return points;
        }

        @Override
        public int getLevel() {
            return points > 0 ? 1 : 0;
        }

        @Override
        public void heal(double amount, EntityRegainHealthEvent.RegainReason reason) {
            setHealth(getHealth() + amount);
        }

        @Override
        public void giveExp(int amount) {
            points += amount;
        }
    }

    /** A world in which every ray hits the closest entity that the filter accepts. */
    private static final class RayWorld extends WorldMock {
        @Override
        public void spawnParticle(Particle particle, Location location, int count) {
            // MockBukkit cannot show particles.
        }

        @Override
        public void spawnParticle(Particle particle, Location location, int count, double x, double y, double z,
                                  double extra) {
            // MockBukkit cannot show particles.
        }

        @Override
        public RayTraceResult rayTrace(Location start, Vector direction, double range, FluidCollisionMode fluids,
                                       boolean ignorePassable, double size, Predicate<? super Entity> filter) {
            return getEntities().stream().filter(filter)
                    .min(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(start)))
                    .map(entity -> new RayTraceResult(entity.getLocation().toVector(), entity)).orElse(null);
        }
    }

    private ItemStack enchanted(Material material, String enchantment, int level) {
        return server.getServicesManager().load(BurEnchantApi.class)
                .apply(new ItemStack(material), new NamespacedKey("burenchant", enchantment), level).orElseThrow();
    }

    private void alwaysActivate(String enchantment) throws IOException {
        var file = file("enchantments/builtin/" + enchantment + ".yml");
        Files.writeString(file, Files.readString(file).replaceFirst("chance: .*", "chance: 100"));
        player.setOp(true);
        assertTrue(run("be reload").contains("Reloaded"));
    }

    private PlayerFishEvent fish(Entity caught, State state) {
        PlayerFishEvent event = new PlayerFishEvent(player, caught, new FishHookMock(server, UUID.randomUUID()), state);
        event.callEvent();
        return event;
    }

    private Item caught(Material material) {
        return player.getWorld().dropItem(player.getLocation().add(3, 0, 0), new ItemStack(material));
    }

    private List<ItemStack> itemsInWorld() {
        return player.getWorld().getEntitiesByClass(Item.class).stream().map(Item::getItemStack).toList();
    }

    @SuppressWarnings({"deprecation", "removal"})
    private EntityDamageByEntityEvent hitBy(Entity attacker, PlayerMock victim, double damage) {
        EntityDamageByEntityEvent event =
                new EntityDamageByEntityEvent(attacker, victim, DamageCause.ENTITY_ATTACK, damage);
        event.callEvent();
        return event;
    }

    @Test
    void quickBiteShortensTheWait() {
        FishHookMock hook = new FishHookMock(server, UUID.randomUUID());
        hook.setWaitTime(100, 600);
        player.getInventory().setItemInMainHand(enchanted(Material.FISHING_ROD, "quick_bite", 3));
        new PlayerFishEvent(player, null, hook, State.FISHING).callEvent();
        assertEquals(65, hook.getMinWaitTime());
        assertEquals(390, hook.getMaxWaitTime());
    }

    @Test
    void doubleCatchDoublesFishButNotEquipment() throws IOException {
        alwaysActivate("double_catch");
        player.getInventory().setItemInMainHand(enchanted(Material.FISHING_ROD, "double_catch", 1));
        fish(caught(Material.COD), State.CAUGHT_FISH);
        assertEquals(List.of(new ItemStack(Material.COD), new ItemStack(Material.COD)), itemsInWorld());
        player.getWorld().getEntitiesByClass(Item.class).forEach(Entity::remove);
        fish(caught(Material.BOW), State.CAUGHT_FISH);
        assertEquals(1, itemsInWorld().size());
    }

    @Test
    void grilledCatchWorksFromTheOffHandToo() {
        player.getInventory().setItemInOffHand(enchanted(Material.FISHING_ROD, "grilled_catch", 1));
        Item fish = caught(Material.SALMON);
        fish(fish, State.CAUGHT_FISH);
        assertEquals(Material.COOKED_SALMON, fish.getItemStack().getType());
        Item other = caught(Material.PUFFERFISH);
        fish(other, State.CAUGHT_FISH);
        assertEquals(Material.PUFFERFISH, other.getItemStack().getType());
    }

    @Test
    void onlyTheRodInUseCounts() {
        player.getInventory().setItemInMainHand(new ItemStack(Material.FISHING_ROD));
        player.getInventory().setItemInOffHand(enchanted(Material.FISHING_ROD, "grilled_catch", 1));
        Item fish = caught(Material.COD);
        fish(fish, State.CAUGHT_FISH);
        assertEquals(Material.COD, fish.getItemStack().getType());
    }

    @Test
    void sunkenTreasureComesOnTopOfTheCatch() throws IOException {
        alwaysActivate("sunken_treasure");
        player.getInventory().setItemInMainHand(enchanted(Material.FISHING_ROD, "sunken_treasure", 1));
        fish(caught(Material.COD), State.CAUGHT_FISH);
        assertEquals(List.of(Material.COD, Material.NAUTILUS_SHELL),
                itemsInWorld().stream().map(ItemStack::getType).sorted().toList());
    }

    @Test
    void harpoonHurtsAndPullsTheMob() {
        LivingEntity zombie = player.getWorld().spawn(player.getLocation().add(5, 0, 0), Zombie.class);
        double health = zombie.getHealth();
        player.getInventory().setItemInMainHand(enchanted(Material.FISHING_ROD, "harpoon", 1));
        fish(zombie, State.CAUGHT_ENTITY);
        assertEquals(health - 2, zombie.getHealth(), 1e-9);
        assertTrue(zombie.getVelocity().getX() < 0);
    }

    @Test
    void hexCursesTheTarget() throws IOException {
        alwaysActivate("hex");
        LivingEntity zombie = player.getWorld().spawn(player.getLocation(), Zombie.class);
        player.getInventory().setItemInMainHand(enchanted(Material.IRON_SWORD, "hex", 1));
        attack(zombie);
        assertTrue(zombie.hasPotionEffect(PotionEffectType.WITHER));
        assertTrue(zombie.hasPotionEffect(PotionEffectType.WEAKNESS));
    }

    @SuppressWarnings({"deprecation", "removal"})
    private void attack(LivingEntity target) {
        new EntityDamageByEntityEvent(player, target, DamageCause.ENTITY_ATTACK, 1).callEvent();
    }

    @Test
    void weightlessFloatsOnlyFromTheAir() {
        player.getInventory().setLeggings(enchanted(Material.IRON_LEGGINGS, "weightless", 1));
        player.setOnGround(true);
        new PlayerToggleSneakEvent(player, true).callEvent();
        assertFalse(player.hasPotionEffect(PotionEffectType.SLOW_FALLING));
        player.setOnGround(false);
        new PlayerToggleSneakEvent(player, true).callEvent();
        assertEquals(60, player.getPotionEffect(PotionEffectType.SLOW_FALLING).getDuration());
    }

    /** Knows who and what shot it, unlike the arrows of MockBukkit. */
    private Projectile arrow(ItemStack bow) {
        return new ArrowMock(server, UUID.randomUUID()) {
            @Override
            public ProjectileSource getShooter() {
                return player;
            }

            @Override
            public ItemStack getWeapon() {
                return bow;
            }
        };
    }

    @Test
    void blastShotHurtsMonstersAroundTheTarget() {
        WorldMock world = new RayWorld();
        server.addWorld(world);
        player.teleport(new Location(world, 0, 10, 0));
        LivingEntity target = player.getWorld().spawn(player.getLocation(), Zombie.class);
        LivingEntity near = player.getWorld().spawn(player.getLocation().add(2, 0, 0), Zombie.class);
        LivingEntity far = player.getWorld().spawn(player.getLocation().add(9, 0, 0), Zombie.class);
        LivingEntity cow = player.getWorld().spawn(player.getLocation().add(2, 0, 0), Cow.class);
        double health = near.getHealth();
        double cowHealth = cow.getHealth();
        ItemStack bow = enchanted(Material.BOW, "blast_shot", 1);
        player.getInventory().setItemInMainHand(bow);
        Snowball snowball = player.getWorld().spawn(player.getLocation(), Snowball.class);
        snowball.setShooter(player);
        new ProjectileHitEvent(snowball, target).callEvent();
        new ProjectileHitEvent(arrow(new ItemStack(Material.BOW)), target).callEvent();
        assertEquals(health, near.getHealth(), "not shot by this bow");
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
        new ProjectileHitEvent(arrow(bow), target).callEvent();
        assertEquals(health - 8, near.getHealth(), 1e-9);
        assertEquals(health, far.getHealth());
        assertEquals(cowHealth, cow.getHealth());
    }

    @Test
    void manaShieldCostsExperienceAndEndsWithoutIt() {
        Mage mage = new Mage(server, 7);
        server.addPlayer(mage);
        mage.getInventory().setChestplate(enchanted(Material.IRON_CHESTPLATE, "mana_shield", 1));
        LivingEntity zombie = mage.getWorld().spawn(mage.getLocation(), Zombie.class);
        assertEquals(9, hitBy(zombie, mage, 10).getDamage(), 1e-9);
        assertEquals(4, mage.points);
        assertEquals(20 - 4 / 3.0, hitBy(zombie, mage, 20).getDamage(), 1e-9);
        assertEquals(0, mage.points);
        assertEquals(10, hitBy(zombie, mage, 10).getDamage());
    }

    @Test
    void gravityShotLiftsMobs() throws IOException {
        alwaysActivate("gravity_shot");
        LivingEntity zombie = player.getWorld().spawn(player.getLocation(), Zombie.class);
        new ProjectileHitEvent(arrow(enchanted(Material.BOW, "gravity_shot", 1)), zombie).callEvent();
        assertNotNull(zombie.getPotionEffect(PotionEffectType.LEVITATION));
    }

    @Test
    void arcaneBoltNeedsSneakingAndSparesAnimals() {
        WorldMock world = new RayWorld();
        server.addWorld(world);
        player.teleport(new Location(world, 0, 10, 0));
        LivingEntity cow = world.spawn(new Location(world, 2, 10, 0), Cow.class);
        LivingEntity zombie = world.spawn(new Location(world, 5, 10, 0), Zombie.class);
        double cowHealth = cow.getHealth();
        double health = zombie.getHealth();
        ItemStack sword = enchanted(Material.IRON_SWORD, "arcane_bolt", 1);
        player.getInventory().setItemInMainHand(sword);
        rightClick(sword);
        assertEquals(health, zombie.getHealth(), "not sneaking");
        player.setSneaking(true);
        rightClick(sword);
        assertEquals(health - 4, zombie.getHealth(), 1e-9);
        assertEquals(cowHealth, cow.getHealth());
        rightClick(sword);
        assertEquals(health - 4, zombie.getHealth(), 1e-9, "on cooldown");
    }

    @Test
    void meteorHitsAndBurnsMonstersAtTheImpact() {
        WorldMock world = new RayWorld();
        server.addWorld(world);
        player.teleport(new Location(world, 0, 10, 0));
        LivingEntity first = world.spawn(new Location(world, 8, 10, 0), Zombie.class);
        LivingEntity second = world.spawn(new Location(world, 9, 10, 0), Zombie.class);
        LivingEntity far = world.spawn(new Location(world, 15, 10, 0), Zombie.class);
        LivingEntity cow = world.spawn(new Location(world, 8, 10, 1), Cow.class);
        double health = first.getHealth();
        double cowHealth = cow.getHealth();
        ItemStack axe = enchanted(Material.IRON_AXE, "meteor", 1);
        player.getInventory().setItemInMainHand(axe);
        player.setSneaking(true);
        rightClick(axe);
        assertEquals(health - 5, first.getHealth(), 1e-9);
        assertEquals(health - 5, second.getHealth(), 1e-9);
        assertEquals(60, second.getFireTicks());
        assertEquals(health, far.getHealth());
        assertEquals(cowHealth, cow.getHealth());
    }

    @Test
    void lifeDrainHealsByTheMonstersAroundTheTarget() throws IOException {
        alwaysActivate("life_drain");
        player = new Mage(server, 0);
        server.addPlayer(player);
        LivingEntity target = player.getWorld().spawn(player.getLocation(), Zombie.class);
        LivingEntity other = player.getWorld().spawn(player.getLocation().add(1, 0, 0), Zombie.class);
        double health = other.getHealth();
        player.setHealth(10);
        player.getInventory().setItemInMainHand(enchanted(Material.IRON_SWORD, "life_drain", 1));
        attack(target);
        assertEquals(health - 2, other.getHealth(), 1e-9);
        assertEquals(11, player.getHealth(), 1e-9);
    }

    @Test
    void gravityWellPullsMonstersWhenSneaking() {
        LivingEntity zombie = player.getWorld().spawn(player.getLocation().add(4, 0, 0), Zombie.class);
        LivingEntity cow = player.getWorld().spawn(player.getLocation().add(4, 0, 0), Cow.class);
        player.getInventory().setChestplate(enchanted(Material.IRON_CHESTPLATE, "gravity_well", 1));
        new PlayerToggleSneakEvent(player, true).callEvent();
        assertEquals(-0.8, zombie.getVelocity().getX(), 1e-9);
        assertEquals(0, cow.getVelocity().getX(), 1e-9);
    }

    @Test
    void arcaneMendingRepairsEveryWornItemOnItsOwn() {
        player.getInventory().setBoots(damaged(enchanted(Material.IRON_BOOTS, "arcane_mending", 1)));
        player.getInventory().setItemInMainHand(damaged(enchanted(Material.IRON_SWORD, "arcane_mending", 1)));
        server.getScheduler().performTicks(45);
        assertEquals(9, damage(player.getInventory().getBoots()));
        assertEquals(9, damage(player.getInventory().getItemInMainHand()));
    }

    private static ItemStack damaged(ItemStack item) {
        item.editMeta(Damageable.class, meta -> meta.setDamage(10));
        return item;
    }

    private static int damage(ItemStack item) {
        return ((Damageable) item.getItemMeta()).getDamage();
    }

    @Test
    void spellWardTurnsPoisonIntoRegeneration() throws IOException {
        alwaysActivate("spell_ward");
        player.getInventory().setHelmet(enchanted(Material.IRON_HELMET, "spell_ward", 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 0));
        assertFalse(player.hasPotionEffect(PotionEffectType.POISON));
        assertTrue(player.hasPotionEffect(PotionEffectType.REGENERATION));
    }

    private void rightClick(ItemStack item) {
        new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR, item, null, org.bukkit.block.BlockFace.SELF,
                EquipmentSlot.HAND).callEvent();
    }
}
