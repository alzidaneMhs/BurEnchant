package io.github.azenenen.burenchant.effect;

import static io.github.azenenen.burenchant.engine.ContextKey.DAMAGE;
import static io.github.azenenen.burenchant.engine.ContextKey.TARGET;

import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.Binding;
import io.github.azenenen.burenchant.definition.Parameter;
import io.github.azenenen.burenchant.engine.Activation;
import io.github.azenenen.burenchant.engine.EffectType;
import io.github.azenenen.burenchant.engine.TypeRegistry;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Boss;
import org.bukkit.entity.ElderGuardian;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Warden;

/** The two effects that keep going after the hit that started them. */
final class SupremeEffects {

    private static final String CHARGE = "cataclysm";
    /** Enough to get through every armor. */
    private static final int EXECUTION = 100;

    private SupremeEffects() {
    }

    static void register(TypeRegistry<EffectType> registry, Corruption corruption) {
        registry.register(new EffectType("corruption",
                "Hurt the target every second and spread to monsters close to it", Set.of(TARGET),
                List.of(Parameter.number("damage", null, 0, 100), Parameter.integer("duration-ticks", null, 20, 1200),
                        Parameter.number("spread-radius", 4.0, 0.5, 12), Parameter.integer("spread-targets", 6, 0, 32),
                        Parameter.bool("affect-players", false)), false, (activation, settings) -> corruption.infect(
                                activation.context().target(), activation.context().player(),
                                settings.number("damage", activation.level()),
                                settings.integer("duration-ticks", activation.level()),
                                settings.number("spread-radius", activation.level()),
                                settings.integer("spread-targets", activation.level()),
                                settings.bool("affect-players"))));
        registry.register(new EffectType("cataclysm",
                "Charge up with the damage you deal, then release a wave with the next hit", Set.of(TARGET, DAMAGE),
                List.of(Parameter.integer("charge", 100, 1, 10_000), Parameter.number("damage", null, 0, 100),
                        Parameter.number("radius", 6.0, 0.5, 12), Parameter.integer("max-targets", 16, 1, 32),
                        Parameter.number("execute-percent", 30.0, 0, 100), Parameter.bool("affect-players", false),
                        Parameter.text("ready-message", "", text -> true)), false, SupremeEffects::cataclysm));
    }

    private static void cataclysm(Activation activation, Binding settings) {
        Player player = activation.context().player();
        int needed = settings.integer("charge", activation.level());
        int charge = SoulCounters.get(player, CHARGE);
        if (charge < needed) {
            int dealt = (int) Math.max(1, Math.min(needed, Math.round(activation.context().damage())));
            SoulCounters.set(player, CHARGE, Math.min(needed, charge + dealt));
            if (charge + dealt >= needed) {
                ready(player, settings.text("ready-message"));
            }
            return;
        }
        SoulCounters.set(player, CHARGE, 0);
        LivingEntity target = activation.context().target();
        showWave(target, settings.number("radius", activation.level()));
        Effects.nearbyVictims(activation, settings, target).stream().filter(victim -> !victim.equals(target))
                .forEach(victim -> Effects.hurt(victim, activation, waveDamage(victim, activation, settings)));
        activation.context().damage(activation.context().damage() + waveDamage(target, activation, settings));
    }

    private static double waveDamage(LivingEntity victim, Activation activation, Binding settings) {
        double damage = settings.number("damage", activation.level());
        boolean spared = victim instanceof Player || victim instanceof Boss || victim instanceof Warden
                || victim instanceof ElderGuardian;
        boolean weak = victim.getHealth()
                < Effects.maxHealth(victim) * settings.number("execute-percent", activation.level()) / 100;
        return weak && !spared ? Math.max(damage, victim.getHealth() * EXECUTION) : damage;
    }

    private static void ready(Player player, String message) {
        if (!message.isEmpty()) {
            player.sendActionBar(Text.parse(message));
        }
        play(player.getLocation(), "minecraft:block.respawn_anchor.charge", 0.7f);
        player.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, Effects.middle(player), 30, 0.4, 0.6, 0.4, 0.05);
    }

    private static void showWave(LivingEntity target, double radius) {
        World world = target.getWorld();
        Location ground = target.getLocation().add(0, 0.3, 0);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, ground, 1);
        world.spawnParticle(Particle.SONIC_BOOM, Effects.middle(target), 1);
        for (double ring = 1.5; ring <= radius; ring += 1.5) {
            int points = (int) (ring * 5);
            for (int i = 0; i < points; i++) {
                double angle = 2 * Math.PI * i / points;
                world.spawnParticle(Particle.SOUL_FIRE_FLAME,
                        ground.clone().add(Math.cos(angle) * ring, 0, Math.sin(angle) * ring), 1);
            }
        }
        play(ground, "minecraft:entity.warden.sonic_boom", 0.6f);
        play(ground, "minecraft:entity.generic.explode", 0.6f);
    }

    private static void play(Location place, String sound, float pitch) {
        place.getWorld().playSound(Sound.sound(Key.key(sound), Sound.Source.PLAYER, 1, pitch),
                place.getX(), place.getY(), place.getZ());
    }
}
