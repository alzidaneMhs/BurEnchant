package io.github.azenenen.burenchant.effect;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** Hurts corrupted entities every second and lets the corruption spread. Main thread only. */
public final class Corruption {

    private static final int PULSE_TICKS = 20;

    /** What one hit started. It never comes back to somebody it already reached. */
    private static final class Outbreak {
        private final Player attacker;
        private final double damage;
        private final int pulses;
        private final double radius;
        private final boolean players;
        private final Set<UUID> reached = new HashSet<>();
        private int spreadsLeft;

        private Outbreak(Player attacker, double damage, int pulses, double radius, int spreads, boolean players) {
            this.attacker = attacker;
            this.damage = damage;
            this.pulses = pulses;
            this.radius = radius;
            this.spreadsLeft = spreads;
            this.players = players;
        }
    }

    private static final class Infection {
        private final LivingEntity victim;
        private final Outbreak outbreak;
        private int pulsesLeft;
        private int ticks;

        private Infection(LivingEntity victim, Outbreak outbreak) {
            this.victim = victim;
            this.outbreak = outbreak;
            this.pulsesLeft = outbreak.pulses;
        }
    }

    private final Map<UUID, Infection> infections = new HashMap<>();

    /** Corrupts the victim, or starts its time over if the same player already did. */
    void infect(LivingEntity victim, Player attacker, double damage, int durationTicks, double radius, int spreads,
                boolean players) {
        Infection present = infections.get(victim.getUniqueId());
        if (present != null && present.outbreak.attacker.equals(attacker)) {
            present.pulsesLeft = present.outbreak.pulses;
            return;
        }
        add(victim, new Outbreak(attacker, damage, Math.max(1, durationTicks / PULSE_TICKS), radius, spreads, players));
    }

    /** Called every tick, in a way that the damage does not count as a hit of the player. */
    public void tick() {
        for (Infection infection : List.copyOf(infections.values())) {
            LivingEntity victim = infection.victim;
            if (victim.isDead() || !victim.isValid() || !infection.outbreak.attacker.isOnline()) {
                infections.remove(victim.getUniqueId());
            } else if (++infection.ticks % PULSE_TICKS == 0) {
                pulse(infection);
            }
        }
    }

    public boolean isEmpty() {
        return infections.isEmpty();
    }

    private void add(LivingEntity victim, Outbreak outbreak) {
        outbreak.reached.add(victim.getUniqueId());
        infections.put(victim.getUniqueId(), new Infection(victim, outbreak));
    }

    private void pulse(Infection infection) {
        LivingEntity victim = infection.victim;
        Outbreak outbreak = infection.outbreak;
        if (--infection.pulsesLeft <= 0) {
            infections.remove(victim.getUniqueId());
        }
        // Before the damage, because the victim may die from it.
        spread(victim, outbreak);
        Location middle = Effects.middle(victim);
        victim.getWorld().spawnParticle(Particle.SCULK_SOUL, middle, 4, 0.3, 0.4, 0.3, 0.02);
        victim.getWorld().spawnParticle(Particle.WITCH, middle, 8, 0.3, 0.4, 0.3, 0.02);
        hurt(victim, outbreak);
    }

    private void spread(LivingEntity victim, Outbreak outbreak) {
        if (outbreak.spreadsLeft <= 0) {
            return;
        }
        Location center = victim.getLocation();
        victim.getNearbyEntities(outbreak.radius, outbreak.radius, outbreak.radius).stream()
                .filter(entity -> Effects.isVictim(entity, outbreak.attacker, outbreak.players))
                .filter(entity -> !outbreak.reached.contains(entity.getUniqueId())
                        && !infections.containsKey(entity.getUniqueId()))
                .map(LivingEntity.class::cast)
                .min(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(center)))
                .ifPresent(next -> {
                    outbreak.spreadsLeft--;
                    add(next, outbreak);
                });
    }

    /** Neither pushes the victim nor protects it from the next hit of a sword. */
    private static void hurt(LivingEntity victim, Outbreak outbreak) {
        int protection = victim.getNoDamageTicks();
        double lastDamage = victim.getLastDamage();
        Vector velocity = victim.getVelocity();
        victim.setNoDamageTicks(0);
        victim.damage(outbreak.damage, outbreak.attacker);
        if (!victim.isDead()) {
            victim.setNoDamageTicks(protection);
            victim.setLastDamage(lastDamage);
            victim.setVelocity(velocity);
        }
    }
}
