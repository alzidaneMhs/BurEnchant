package io.github.azenenen.burenchant.hook;

import io.github.azenenen.burcore.api.BurCoreApi;
import io.github.azenenen.burcore.api.damage.DamageContext;
import io.github.azenenen.burcore.api.damage.DamageContributor;
import io.github.azenenen.burcore.api.damage.DamageDetails;
import io.github.azenenen.burcore.api.damage.DamageModifier;
import io.github.azenenen.burcore.api.damage.DamageScene;
import io.github.azenenen.burcore.api.damage.DamageStage;
import io.github.azenenen.burcore.api.version.ApiVersion;
import io.github.azenenen.burenchant.api.BurEnchantApi;
import io.github.azenenen.burenchant.core.ApiImplementation;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.engine.RegistrySnapshot;
import io.github.azenenen.burenchant.item.ItemEnchantments;
import java.util.Collection;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * Tells other plugins through BurCore which enchantments are on the weapon of a hit. The enchantments themselves change
 * the damage as they do without BurCore. Only load this class while BurCore runs.
 */
public final class BurCoreHook implements DamageContributor {

    /** The version of the package {@code api}. Raise it when something is added there. */
    private static final ApiVersion API_VERSION = ApiVersion.parse("1.0.0");

    private final EnchantmentRegistry registry;

    private BurCoreHook(EnchantmentRegistry registry) {
        this.registry = registry;
    }

    /**
     * Connects the plugins. {@link BurEnchantApi} has to be registered already.
     *
     * @return {@code false} if the installed BurCore does not fit
     */
    public static boolean connect(Plugin plugin, EnchantmentRegistry registry) {
        BurCoreApi core = plugin.getServer().getServicesManager().load(BurCoreApi.class);
        ApiVersion builtAgainst = ApiVersion.parse(BurCoreApi.API_VERSION);
        if (core == null || !core.version().supports(builtAgainst)) {
            return false;
        }
        core.integrations().announce(plugin, BurEnchantApi.class, API_VERSION, builtAgainst);
        core.damage().register(plugin, new BurCoreHook(registry));
        return true;
    }

    @Override
    public DamageStage stage() {
        return DamageStage.ENCHANTMENT;
    }

    /** Enchantments only work for players, and not while they are turned off. */
    @Override
    public void describe(DamageScene scene, DamageDetails details) {
        ItemStack weapon = scene.weapon().orElse(null);
        if (weapon == null || !(scene.attacker().orElse(null) instanceof Player)) {
            return;
        }
        RegistrySnapshot loaded = registry.snapshot();
        ItemEnchantments.read(weapon).levels().keySet().stream()
                .filter(id -> loaded.definition(id).filter(EnchantmentDefinition::enabled).isPresent())
                .forEach(id -> details.enchantment(ApiImplementation.toKey(id)));
    }

    @Override
    public Collection<DamageModifier> modifiers(DamageScene scene, DamageContext context) {
        return List.of();
    }
}
