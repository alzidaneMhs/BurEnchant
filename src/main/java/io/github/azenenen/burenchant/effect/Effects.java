package io.github.azenenen.burenchant.effect;

import static io.github.azenenen.burenchant.engine.ContextKey.CANCEL;
import static io.github.azenenen.burenchant.engine.ContextKey.DAMAGE;
import static io.github.azenenen.burenchant.engine.ContextKey.DURABILITY;
import static io.github.azenenen.burenchant.engine.ContextKey.EXPERIENCE;
import static io.github.azenenen.burenchant.engine.ContextKey.ITEM_LOSS;
import static io.github.azenenen.burenchant.engine.ContextKey.TARGET;

import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.Binding;
import io.github.azenenen.burenchant.definition.Parameter;
import io.github.azenenen.burenchant.engine.Activation;
import io.github.azenenen.burenchant.engine.ContextKey;
import io.github.azenenen.burenchant.engine.EffectType;
import io.github.azenenen.burenchant.engine.EffectType.Executor;
import io.github.azenenen.burenchant.engine.TriggerContext;
import io.github.azenenen.burenchant.engine.TypeRegistry;
import java.time.Duration;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.title.Title;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Built-in effects, except those that work on blocks and drops ({@link GatheringEffects}). */
public final class Effects {

    private static final Set<ContextKey> NOTHING = Set.of();
    private static final double MAX_SPEED = 3;
    private static final int MAX_DURATION = 20 * 60 * 10;

    private final TypeRegistry<EffectType> registry;

    private Effects(TypeRegistry<EffectType> registry) {
        this.registry = registry;
    }

    public static void register(TypeRegistry<EffectType> registry, Corruption corruption) {
        Effects effects = new Effects(registry);
        effects.registerDamage();
        effects.registerMagic();
        effects.registerSurvival();
        effects.registerPotions();
        effects.registerMovement();
        effects.registerItem();
        effects.registerPresentation();
        GatheringEffects.register(registry);
        SupremeEffects.register(registry, corruption);
    }

    private void registerDamage() {
        add("bonus_damage", "Add damage", Set.of(DAMAGE), List.of(Parameter.number("amount", null, 0, 1000)),
                (activation, settings) -> activation.context().damage(
                        activation.context().damage() + settings.number("amount", activation.level())));
        add("damage_multiplier", "Multiply the damage; below 1 reduces it", Set.of(DAMAGE),
                List.of(Parameter.number("multiplier", null, 0, 10)),
                (activation, settings) -> activation.context().damage(
                        activation.context().damage() * settings.number("multiplier", activation.level())));
        add("reflect_damage", "Hurt the target with a part of the damage", Set.of(TARGET, DAMAGE),
                List.of(Parameter.number("percent", null, 0, 100), Parameter.number("max", 10.0, 0, 100)),
                (activation, settings) -> hurt(activation.context().target(), activation, Math.min(
                        settings.number("max", activation.level()),
                        activation.context().damage() * settings.number("percent", activation.level()) / 100)));
        add("explosion_damage", "Hurt entities around the target, without breaking blocks", Set.of(TARGET),
                List.of(Parameter.number("damage", null, 0, 100), Parameter.number("radius", 3.0, 0.5, 8),
                        Parameter.integer("max-targets", 8, 1, 32), Parameter.bool("affect-players", false)),
                (activation, settings) -> {
                    activation.context().target().getWorld().spawnParticle(Particle.EXPLOSION,
                            middle(activation.context().target()), 1);
                    nearbyVictims(activation, settings, activation.context().target()).forEach(victim ->
                            hurt(victim, activation, settings.number("damage", activation.level())));
                });
        add("chain_lightning", "Strike entities around the target", Set.of(TARGET),
                List.of(Parameter.number("damage", null, 0, 100), Parameter.number("radius", 5.0, 0.5, 12),
                        Parameter.integer("max-targets", 3, 1, 16), Parameter.bool("affect-players", false)),
                (activation, settings) ->
                        nearbyVictims(activation, settings, activation.context().target()).forEach(victim -> {
                    victim.getWorld().strikeLightningEffect(victim.getLocation());
                    hurt(victim, activation, settings.number("damage", activation.level()));
                }));
        add("lightning_strike", "Strike the target; real lightning burns and can change mobs", Set.of(TARGET),
                List.of(Parameter.bool("visual-only", true)), (activation, settings) -> {
                    LivingEntity target = activation.context().target();
                    if (settings.bool("visual-only")) {
                        target.getWorld().strikeLightningEffect(target.getLocation());
                    } else {
                        target.getWorld().strikeLightning(target.getLocation());
                    }
                });
        add("ignite", "Set the target on fire", Set.of(TARGET),
                List.of(Parameter.integer("duration-ticks", null, 1, 1200)), (activation, settings) -> {
                    LivingEntity target = activation.context().target();
                    target.setFireTicks(Math.max(target.getFireTicks(),
                            settings.integer("duration-ticks", activation.level())));
                });
        add("freeze", "Cover the target in frost", Set.of(TARGET),
                List.of(Parameter.integer("ticks", null, 1, 1200), Parameter.integer("max-ticks", 300, 1, 1200)),
                (activation, settings) -> {
                    LivingEntity target = activation.context().target();
                    int frozen = Math.min(settings.integer("max-ticks", activation.level()),
                            target.getFreezeTicks() + settings.integer("ticks", activation.level()));
                    target.setFreezeTicks(Math.max(target.getFreezeTicks(), frozen));
                });
    }

    private void registerMagic() {
        add("damage_target", "Hurt the target", Set.of(TARGET), List.of(Parameter.number("amount", null, 0, 100)),
                (activation, settings) -> hurt(activation.context().target(), activation,
                        settings.number("amount", activation.level())));
        add("arcane_bolt", "Shoot a bolt of magic where you look; walls stop it", NOTHING,
                List.of(Parameter.number("damage", null, 0, 100), Parameter.number("range", 16.0, 1, 32),
                        Parameter.bool("affect-players", false)), Effects::shootBolt);
        add("meteor", "Drop a meteor where you look; it burns but breaks no blocks", NOTHING,
                List.of(Parameter.number("damage", null, 0, 100), Parameter.integer("burn-ticks", 60, 1, 1200),
                        Parameter.number("range", 16.0, 1, 32), Parameter.number("radius", 3.0, 0.5, 8),
                        Parameter.integer("max-targets", 8, 1, 32), Parameter.bool("affect-players", false)),
                Effects::dropMeteor);
        add("life_drain", "Hurt the entities around the target and heal by a part of that", Set.of(TARGET),
                List.of(Parameter.number("damage", null, 0, 100), Parameter.number("heal-percent", 50.0, 0, 100),
                        Parameter.number("radius", 4.0, 0.5, 12), Parameter.integer("max-targets", 3, 1, 16),
                        Parameter.bool("affect-players", false)), (activation, settings) -> {
                    double damage = settings.number("damage", activation.level());
                    List<LivingEntity> victims =
                            nearbyVictims(activation, settings, activation.context().target());
                    victims.forEach(victim -> hurt(victim, activation, damage));
                    heal(activation, victims.size() * damage
                            * settings.number("heal-percent", activation.level()) / 100);
                });
        add("pull_nearby", "Pull the entities around you towards you", NOTHING,
                List.of(Parameter.number("strength", null, 0, MAX_SPEED), Parameter.number("vertical", 0.2, 0, 1.5),
                        Parameter.number("radius", 6.0, 0.5, 12), Parameter.integer("max-targets", 8, 1, 32),
                        Parameter.bool("affect-players", false)), (activation, settings) ->
                        nearbyVictims(activation, settings, activation.context().player())
                                .forEach(victim -> push(victim, activation, settings, -1)));
        add("mana_shield", "Pay experience points to take less damage", Set.of(DAMAGE),
                List.of(Parameter.number("percent", null, 0, 100), Parameter.number("max", 10.0, 0, 100),
                        Parameter.number("cost-per-damage", 3.0, 0.1, 100)), (activation, settings) -> {
                    Player player = activation.context().player();
                    double damage = activation.context().damage();
                    double cost = settings.number("cost-per-damage", activation.level());
                    int available = player.calculateTotalExperiencePoints();
                    double absorbed = Math.min(available / cost, Math.min(settings.number("max", activation.level()),
                            damage * settings.number("percent", activation.level()) / 100));
                    if (absorbed > 0) {
                        player.giveExp(-Math.min(available, (int) Math.ceil(absorbed * cost)));
                        activation.context().damage(damage - absorbed);
                    }
                });
    }

    private void registerSurvival() {
        add("heal", "Restore your health", NOTHING, List.of(Parameter.number("amount", null, 0, 1000)),
                (activation, settings) -> heal(activation, settings.number("amount", activation.level())));
        add("lifesteal", "Heal by a part of the damage, before armor", Set.of(DAMAGE),
                List.of(Parameter.number("percent", null, 0, 100), Parameter.number("max", 4.0, 0, 100)),
                (activation, settings) -> heal(activation, Math.min(settings.number("max", activation.level()),
                        activation.context().damage() * settings.number("percent", activation.level()) / 100)));
        add("prevent_death", "Survive the damage with some health", Set.of(DAMAGE, CANCEL),
                List.of(Parameter.number("health", null, 1, 100)), (activation, settings) -> {
                    Player player = activation.context().player();
                    activation.context().cancel();
                    player.setHealth(Math.min(maxHealth(player), settings.number("health", activation.level())));
                    player.setFireTicks(0);
                    player.setFallDistance(0);
                });
        add("cancel_event", "Prevent what started the enchantment", Set.of(CANCEL), List.of(),
                (activation, settings) -> activation.context().cancel());
        add("bonus_exp", "Gain extra experience", NOTHING,
                List.of(Parameter.integer("amount", null, 0, 10000)), (activation, settings) -> {
                    int amount = settings.integer("amount", activation.level());
                    if (activation.context().has(Set.of(EXPERIENCE))) {
                        activation.context().experience(activation.context().experience() + amount);
                    } else {
                        activation.context().player().giveExp(amount);
                    }
                });
        add("soul_collection", "Add to a soul counter you keep", NOTHING,
                List.of(Parameter.text("counter", "souls", SoulCounters::isValidName),
                        Parameter.integer("amount", 1, -1000, 1000), Parameter.integer("cap", 100, 1, 1_000_000)),
                (activation, settings) -> {
                    Player player = activation.context().player();
                    String counter = settings.text("counter");
                    int value = SoulCounters.get(player, counter) + settings.integer("amount", activation.level());
                    SoulCounters.set(player, counter,
                            Math.max(0, Math.min(settings.integer("cap", activation.level()), value)));
                });
    }

    private void registerPotions() {
        addPotion("poison", "Poison the target", PotionEffectType.POISON, true);
        addPotion("wither", "Wither the target", PotionEffectType.WITHER, true);
        addPotion("slow", "Slow the target", PotionEffectType.SLOWNESS, true);
        addPotion("weakness", "Weaken the target", PotionEffectType.WEAKNESS, true);
        addPotion("blindness", "Blind the target", PotionEffectType.BLINDNESS, true);
        addPotion("levitation", "Lift the target into the air", PotionEffectType.LEVITATION, true);
        addPotion("regeneration", "Regenerate health", PotionEffectType.REGENERATION, false);
        addPotion("absorption", "Gain absorption hearts", PotionEffectType.ABSORPTION, false);
        addPotion("strength", "Gain strength", PotionEffectType.STRENGTH, false);
        addPotion("resistance", "Gain resistance", PotionEffectType.RESISTANCE, false);
        addPotion("haste", "Gain haste", PotionEffectType.HASTE, false);
        addPotion("speed", "Gain speed", PotionEffectType.SPEED, false);
        addPotion("jump_boost", "Gain jump boost", PotionEffectType.JUMP_BOOST, false);
        addPotion("slow_falling", "Fall slowly", PotionEffectType.SLOW_FALLING, false);
        addPotion("night_vision", "Gain night vision", PotionEffectType.NIGHT_VISION, false);
        addPotion("water_breathing", "Breathe under water", PotionEffectType.WATER_BREATHING, false);
        addPotion("fire_resistance", "Gain fire resistance", PotionEffectType.FIRE_RESISTANCE, false);
    }

    private void addPotion(String id, String description, PotionEffectType type, boolean onTarget) {
        add(id, description, onTarget ? Set.of(TARGET) : NOTHING,
                List.of(Parameter.integer("duration-ticks", null, 1, MAX_DURATION),
                        Parameter.integer("amplifier", 0, 0, 9)),
                (activation, settings) -> {
                    LivingEntity entity = onTarget ? activation.context().target() : activation.context().player();
                    entity.addPotionEffect(new PotionEffect(type,
                            settings.integer("duration-ticks", activation.level()),
                            settings.integer("amplifier", activation.level()), true, onTarget, true));
                });
    }

    private void registerMovement() {
        add("knockback", "Push the target away", Set.of(TARGET),
                List.of(Parameter.number("strength", null, 0, MAX_SPEED), Parameter.number("vertical", 0.3, 0, 1.5)),
                (activation, settings) -> push(activation.context().target(), activation, settings, 1));
        add("pull_target", "Pull the target towards you", Set.of(TARGET),
                List.of(Parameter.number("strength", null, 0, MAX_SPEED), Parameter.number("vertical", 0.2, 0, 1.5)),
                (activation, settings) -> push(activation.context().target(), activation, settings, -1));
        add("dash", "Launch yourself where you look", NOTHING,
                List.of(Parameter.number("strength", null, 0, MAX_SPEED), Parameter.number("vertical", 0.3, 0, 1.5)),
                (activation, settings) -> {
                    Player player = activation.context().player();
                    Vector velocity = flatDirection(player.getLocation().getDirection())
                            .multiply(settings.number("strength", activation.level()));
                    player.setVelocity(velocity.setY(settings.number("vertical", activation.level())));
                });
        add("teleport_forward", "Blink to a free spot where you look, never through walls", NOTHING,
                List.of(Parameter.integer("distance", null, 1, 16)), (activation, settings) ->
                        blink(activation.context().player(), settings.integer("distance", activation.level())));
    }

    private void registerItem() {
        add("item_repair", "Repair the enchanted item", NOTHING, List.of(Parameter.integer("amount", null, 1, 10000)),
                (activation, settings) -> {
                    ItemStack item = activation.source().item();
                    if (item.getItemMeta() instanceof Damageable meta && meta.hasDamage()) {
                        meta.setDamage(Math.max(0, meta.getDamage() - settings.integer("amount", activation.level())));
                        item.setItemMeta(meta);
                        if (activation.source().slot() != null) {
                            activation.context().player().getInventory().setItem(activation.source().slot(), item);
                        }
                    }
                });
        add("durability_protection", "Reduce the durability loss", Set.of(DURABILITY),
                List.of(Parameter.number("percent", null, 0, 100)), (activation, settings) -> {
                    TriggerContext context = activation.context();
                    context.durabilityLoss((int) Math.floor(context.durabilityLoss()
                            * (1 - settings.number("percent", activation.level()) / 100)));
                });
        add("keep_item", "Keep the item after death", Set.of(ITEM_LOSS), List.of(),
                (activation, settings) -> activation.context().keepItem());
    }

    private void registerPresentation() {
        add("particle", "Show particles at the target, or at you", NOTHING,
                List.of(Parameter.text("particle", null, Effects::isSimpleParticle),
                        Parameter.integer("count", 10, 1, 100), Parameter.number("spread", 0.4, 0, 3)),
                (activation, settings) -> {
                    LivingEntity center = center(activation);
                    double spread = settings.number("spread", activation.level());
                    center.getWorld().spawnParticle(
                            Particle.valueOf(settings.text("particle").toUpperCase(Locale.ROOT)), middle(center),
                            settings.integer("count", activation.level()), spread, spread, spread, 0.02);
                });
        add("sound", "Play a sound at the target, or at you", NOTHING,
                List.of(Parameter.text("sound", null, Key::parseable), Parameter.number("volume", 1.0, 0, 4),
                        Parameter.number("pitch", 1.0, 0.5, 2)), (activation, settings) -> {
                    Location location = center(activation).getLocation();
                    location.getWorld().playSound(Sound.sound(Key.key(settings.text("sound")), Sound.Source.PLAYER,
                            (float) settings.number("volume", activation.level()),
                            (float) settings.number("pitch", activation.level())),
                            location.getX(), location.getY(), location.getZ());
                });
        Parameter message = Parameter.text("message", null, text -> true);
        add("message", "Send you a chat message", NOTHING, List.of(message), (activation, settings) ->
                activation.context().player().sendMessage(Text.parse(settings.text("message"))));
        add("action_bar", "Show you text above the hotbar", NOTHING, List.of(message), (activation, settings) ->
                activation.context().player().sendActionBar(Text.parse(settings.text("message"))));
        add("title", "Show you a title", NOTHING,
                List.of(Parameter.text("title", null, text -> true), Parameter.text("subtitle", "", text -> true),
                        Parameter.integer("stay-ticks", 40, 1, 200)), (activation, settings) ->
                        activation.context().player().showTitle(Title.title(Text.parse(settings.text("title")),
                                Text.parse(settings.text("subtitle")), Title.Times.times(Duration.ofMillis(250),
                                        Duration.ofMillis(50L * settings.integer("stay-ticks", activation.level())),
                                        Duration.ofMillis(500)))));
    }

    private void add(String id, String description, Set<ContextKey> needs, List<Parameter> parameters,
                     Executor executor) {
        registry.register(new EffectType(id, description, needs, parameters, false, executor));
    }

    /** Damages through the normal event, so protection plugins can stop it. */
    static void hurt(LivingEntity victim, Activation activation, double amount) {
        if (amount > 0 && !victim.isDead()) {
            victim.damage(amount, activation.context().player());
        }
    }

    /** The first block or possible victim where the player looks, or {@code null}. */
    private static RayTraceResult aim(Player player, double range, boolean players) {
        Location eye = player.getEyeLocation();
        return player.getWorld().rayTrace(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true, 0.3,
                entity -> isVictim(entity, player, players));
    }

    private static void dropMeteor(Activation activation, Binding settings) {
        Player player = activation.context().player();
        RayTraceResult hit =
                aim(player, settings.number("range", activation.level()), settings.bool("affect-players"));
        if (hit == null) {
            return;
        }
        World world = player.getWorld();
        Location impact = hit.getHitPosition().toLocation(world);
        double radius = settings.number("radius", activation.level());
        for (double height = 0; height < 6; height += 0.5) {
            world.spawnParticle(Particle.FLAME, impact.clone().add(0, height, 0), 4, 0.2, 0.2, 0.2, 0.02);
        }
        world.spawnParticle(Particle.EXPLOSION, impact, 3, radius / 3, 0.3, radius / 3, 0);
        int burning = settings.integer("burn-ticks", activation.level());
        for (LivingEntity victim : closestVictims(activation, settings,
                world.getNearbyEntities(impact, radius, radius, radius), impact)) {
            victim.setFireTicks(Math.max(victim.getFireTicks(), burning));
            hurt(victim, activation, settings.number("damage", activation.level()));
        }
    }

    private static void shootBolt(Activation activation, Binding settings) {
        Player player = activation.context().player();
        boolean players = settings.bool("affect-players");
        double range = settings.number("range", activation.level());
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();
        RayTraceResult hit = aim(player, range, players);
        double length = hit == null ? range : hit.getHitPosition().distance(eye.toVector());
        for (double way = 1; way < length; way += 0.75) {
            player.getWorld().spawnParticle(Particle.END_ROD,
                    eye.clone().add(direction.clone().multiply(way)), 1, 0, 0, 0, 0);
        }
        if (hit != null && hit.getHitEntity() instanceof LivingEntity victim) {
            hurt(victim, activation, settings.number("damage", activation.level()));
        }
    }

    /** Only hostile mobs: animals, villagers and pets are never hit by accident. */
    static boolean isVictim(Entity entity, Player attacker, boolean players) {
        return (entity instanceof Enemy || players && entity instanceof Player) && !entity.equals(attacker);
    }

    static List<LivingEntity> nearbyVictims(Activation activation, Binding settings, LivingEntity center) {
        double radius = settings.number("radius", activation.level());
        return closestVictims(activation, settings, center.getNearbyEntities(radius, radius, radius),
                center.getLocation());
    }

    private static List<LivingEntity> closestVictims(Activation activation, Binding settings,
                                                     Collection<Entity> nearby, Location center) {
        boolean players = settings.bool("affect-players");
        return nearby.stream().filter(entity -> isVictim(entity, activation.context().player(), players))
                .map(LivingEntity.class::cast)
                .sorted(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(center)))
                .limit(settings.integer("max-targets", activation.level()))
                .toList();
    }

    private static void heal(Activation activation, double amount) {
        Player player = activation.context().player();
        if (amount > 0 && !player.isDead()) {
            player.heal(amount);
        }
    }

    @SuppressWarnings("deprecation") // The attribute constant was renamed in 1.21.3; this works everywhere.
    static double maxHealth(LivingEntity entity) {
        return entity.getMaxHealth();
    }

    private static void push(LivingEntity target, Activation activation, Binding settings, int sign) {
        Vector away = target.getLocation().toVector()
                .subtract(activation.context().player().getLocation().toVector());
        Vector velocity = flatDirection(away).multiply(sign * settings.number("strength", activation.level()));
        target.setVelocity(velocity.setY(settings.number("vertical", activation.level())));
    }

    /** Horizontal unit vector, or zero when there is no horizontal direction. */
    private static Vector flatDirection(Vector direction) {
        Vector flat = new Vector(direction.getX(), 0, direction.getZ());
        return flat.lengthSquared() < 1.0E-6 ? new Vector() : flat.normalize();
    }

    private static void blink(Player player, int distance) {
        Location start = player.getLocation();
        Vector step = flatDirection(start.getDirection());
        Location destination = null;
        for (int i = 1; i <= distance; i++) {
            Location next = start.clone().add(step.clone().multiply(i));
            Block feet = next.getBlock();
            if (!next.getWorld().getWorldBorder().isInside(next) || !next.isChunkLoaded()
                    || !feet.isPassable() || !feet.getRelative(0, 1, 0).isPassable()) {
                break;
            }
            destination = next;
        }
        if (destination != null) {
            player.teleport(destination);
            player.setFallDistance(0);
        }
    }

    private static LivingEntity center(Activation activation) {
        LivingEntity target = activation.context().target();
        return target == null ? activation.context().player() : target;
    }

    static Location middle(LivingEntity entity) {
        return entity.getLocation().add(0, entity.getHeight() / 2, 0);
    }

    /** Particles that need extra data, such as a color, are not supported. */
    private static boolean isSimpleParticle(String name) {
        try {
            return Particle.valueOf(name.toUpperCase(Locale.ROOT)).getDataType() == Void.class;
        } catch (IllegalArgumentException unknown) {
            return false;
        }
    }
}
