package io.github.azenenen.burenchant.trigger;

import io.github.azenenen.burenchant.engine.EnchantmentEngine;
import io.github.azenenen.burenchant.engine.ItemSource;
import io.github.azenenen.burenchant.engine.TriggerContext;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;

/** Turns combat events into triggers. Events cancelled by protection plugins are ignored. */
public final class CombatListener implements Listener {

    private final EnchantmentEngine engine;

    public CombatListener(EnchantmentEngine engine) {
        this.engine = engine;
    }

    /** Only the direct hit counts. Sweep damage has its own cause, so one swing activates once. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getCause() != DamageCause.ENTITY_ATTACK || !(event.getDamager() instanceof Player player)
                || !(event.getEntity() instanceof LivingEntity target) || target instanceof ArmorStand) {
            return;
        }
        fireDamage(Triggers.PLAYER_ATTACK, player, target, event);
        if (event.isCritical()) {
            fireDamage(Triggers.CRITICAL_HIT, player, target, event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamaged(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        fireDamage(Triggers.PLAYER_DAMAGED, player, attacker(event), event);
        switch (event.getCause()) {
            case FALL -> fireDamage(Triggers.PLAYER_FALL, player, null, event);
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> fireDamage(Triggers.PLAYER_BURN, player, null, event);
            case FREEZE -> fireDamage(Triggers.PLAYER_FREEZE, player, null, event);
            default -> { }
        }
    }

    /** Runs late to see the damage after other plugins and enchantments changed it. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFatalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !engine.isUsed(Triggers.FATAL_DAMAGE)
                || event.getFinalDamage() < player.getHealth()
                || event.getCause() == DamageCause.VOID || event.getCause() == DamageCause.KILL
                || holdsTotem(player)) {
            return;
        }
        TriggerContext context = new TriggerContext(Triggers.FATAL_DAMAGE, player)
                .withTarget(attacker(event)).withDamage(event.getDamage()).cancellable();
        engine.fire(context);
        if (context.cancelled()) {
            event.setCancelled(true);
        } else if (context.damage() != event.getDamage()) {
            event.setDamage(context.damage());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || killer.equals(event.getEntity()) || event.getEntity() instanceof ArmorStand
                || !engine.isUsed(Triggers.ENTITY_KILL)) {
            return;
        }
        List<ItemStack> drops = new ArrayList<>(event.getDrops());
        TriggerContext context = new TriggerContext(Triggers.ENTITY_KILL, killer)
                .withTarget(event.getEntity()).withDrops(drops).withExperience(event.getDroppedExp());
        engine.fire(context);
        if (!drops.equals(event.getDrops())) {
            event.getDrops().clear();
            event.getDrops().addAll(drops);
        }
        event.setDroppedExp(context.experience());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        fireProjectile(Triggers.PROJECTILE_LAUNCH, event.getEntity(), null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(ProjectileHitEvent event) {
        fireProjectile(Triggers.PROJECTILE_HIT, event.getEntity(), event.getHitEntity() instanceof LivingEntity living
                && !(living instanceof ArmorStand) ? living : null);
    }

    /**
     * Arrows and tridents know what shot them. For everything else the item in the hand counts, but a bow has nothing
     * to do with a snowball thrown by the other hand.
     */
    private void fireProjectile(String trigger, Projectile projectile, LivingEntity target) {
        if (!engine.isUsed(trigger) || !(projectile.getShooter() instanceof Player player)) {
            return;
        }
        TriggerContext context = new TriggerContext(trigger, player).withTarget(target);
        ItemStack weapon = projectile instanceof AbstractArrow arrow ? arrow.getWeapon() : null;
        if (weapon != null) {
            engine.fire(context, List.of(new ItemSource(null, weapon)));
            return;
        }
        Material held = player.getInventory().getItemInMainHand().getType();
        if (projectile instanceof AbstractArrow || projectile instanceof Firework
                || held != Material.BOW && held != Material.CROSSBOW) {
            engine.fire(context);
        }
    }

    private void fireDamage(String trigger, Player player, LivingEntity target, EntityDamageEvent event) {
        if (!engine.isUsed(trigger)) {
            return;
        }
        TriggerContext context =
                new TriggerContext(trigger, player).withTarget(target).withDamage(event.getDamage());
        engine.fire(context);
        if (context.damage() != event.getDamage()) {
            event.setDamage(context.damage());
        }
    }

    private static LivingEntity attacker(EntityDamageEvent event) {
        if (!(event instanceof EntityDamageByEntityEvent byEntity)) {
            return null;
        }
        Entity source = byEntity.getDamager();
        if (source instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            source = shooter;
        }
        return source instanceof LivingEntity living && !living.equals(event.getEntity()) ? living : null;
    }

    private static boolean holdsTotem(Player player) {
        return player.getInventory().getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                || player.getInventory().getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING;
    }
}
