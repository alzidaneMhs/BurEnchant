package io.github.azenenen.burenchant;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import io.github.azenenen.burenchant.api.EnchantmentActivateEvent;
import io.github.azenenen.burenchant.command.BurEnchantCommand;
import io.github.azenenen.burenchant.condition.Conditions;
import io.github.azenenen.burenchant.core.ApiImplementation;
import io.github.azenenen.burenchant.core.ConfigIssue;
import io.github.azenenen.burenchant.core.ConfigurationService;
import io.github.azenenen.burenchant.core.ConfigurationService.ReloadResult;
import io.github.azenenen.burenchant.core.DebugViewers;
import io.github.azenenen.burenchant.core.ReloadService;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.custom.DefinitionCodec;
import io.github.azenenen.burenchant.custom.DefinitionManager;
import io.github.azenenen.burenchant.effect.CarriedItems;
import io.github.azenenen.burenchant.effect.Corruption;
import io.github.azenenen.burenchant.effect.Effects;
import io.github.azenenen.burenchant.engine.ComponentTypes;
import io.github.azenenen.burenchant.engine.CooldownService;
import io.github.azenenen.burenchant.engine.EnchantmentEngine;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.gui.ChatPrompts;
import io.github.azenenen.burenchant.gui.DraftStore;
import io.github.azenenen.burenchant.gui.MenuListener;
import io.github.azenenen.burenchant.hook.BurCoreHook;
import io.github.azenenen.burenchant.item.ApplicationListener;
import io.github.azenenen.burenchant.item.EnchantmentItems;
import io.github.azenenen.burenchant.obtaining.ObtainingListener;
import io.github.azenenen.burenchant.obtaining.VanillaListener;
import io.github.azenenen.burenchant.pack.ResourcePack;
import io.github.azenenen.burenchant.trigger.BlockListener;
import io.github.azenenen.burenchant.trigger.FishingListener;
import io.github.azenenen.burenchant.trigger.CombatListener;
import io.github.azenenen.burenchant.trigger.PassiveTask;
import io.github.azenenen.burenchant.trigger.PlayerListener;
import io.github.azenenen.burenchant.trigger.Triggers;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** Plugin entry point. Wires the services together and owns their lifecycle. */
public class BurEnchantPlugin extends JavaPlugin {

    private static final long TICKS_PER_SECOND = 20;

    private MenuListener menus;

    @Override
    public void onEnable() {
        ComponentTypes types = new ComponentTypes();
        Triggers.register(types.triggers());
        Conditions.register(types.conditions());
        Corruption corruption = new Corruption();
        Effects.register(types.effects(), corruption);

        EnchantmentRegistry registry = new EnchantmentRegistry();
        DefinitionCodec codec = new DefinitionCodec(types);
        DefinitionManager definitions =
                new DefinitionManager(getDataFolder().toPath(), this::getResource, codec, registry);
        ConfigurationService configuration;
        try {
            configuration = new ConfigurationService(getDataFolder().toPath(), this::getResource);
            logIssues(configuration.loadInitial());
            logIssues(definitions.loadInitial());
        } catch (IOException exception) {
            getLogger().log(Level.SEVERE, "Could not prepare the configuration. BurEnchant will be disabled.",
                    exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        DebugViewers debug = new DebugViewers(getServer(), getLogger(),
                () -> configuration.active().settings().debug());
        EnchantmentItems items = new EnchantmentItems(registry);
        ChatPrompts prompts = new ChatPrompts(this, () -> configuration.active().messages());
        ResourcePack pack = new ResourcePack(configuration, getLogger());
        pack.extract(getDataFolder().toPath(), this::getResource);
        Services services = new Services(this, configuration, new ReloadService(configuration, definitions), types,
                registry, definitions, codec, items, prompts, new DraftStore(), debug, pack);
        EnchantmentEngine engine = new EnchantmentEngine(types, registry, new CooldownService(System::nanoTime),
                () -> ThreadLocalRandom.current().nextDouble(), activation -> new EnchantmentActivateEvent(
                        activation.context().player(), ApiImplementation.toKey(activation.definition().id()),
                        activation.level(), activation.context().trigger()).callEvent(), debug, getLogger());

        menus = new MenuListener(this);
        listen(new CombatListener(engine));
        listen(new BlockListener(engine));
        listen(new FishingListener(engine));
        listen(new PlayerListener(engine));
        listen(new CarriedItems());
        listen(new ApplicationListener(configuration, registry, items));
        listen(new ObtainingListener(this, configuration, registry, items,
                () -> ThreadLocalRandom.current().nextDouble()));
        VanillaListener vanilla = new VanillaListener(configuration, registry,
                () -> ThreadLocalRandom.current().nextDouble());
        listen(vanilla);
        vanilla.registerVaults(this);
        listen(prompts);
        listen(pack);
        listen(menus);
        listen(new Listener() {
            @EventHandler
            public void onQuit(PlayerQuitEvent event) {
                debug.remove(event.getPlayer());
            }
        });
        getServer().getScheduler().runTaskTimer(this, new PassiveTask(getServer(), engine,
                () -> configuration.active().settings().passiveSeconds()), TICKS_PER_SECOND, TICKS_PER_SECOND);

        getServer().getScheduler().runTaskTimer(this, () -> {
            if (!corruption.isEmpty()) {
                engine.runAsEffect(corruption::tick);
            }
        }, 1, 1);

        PluginCommand command = Objects.requireNonNull(getCommand("burenchant"), "burenchant command in plugin.yml");
        BurEnchantCommand executor = new BurEnchantCommand(services, this::logReload);
        command.setExecutor(executor);
        command.setTabCompleter(executor);
        getServer().getServicesManager().register(BurEnchantApi.class,
                new ApiImplementation(registry, items, engine::isActivating), this, ServicePriority.Normal);
        connectBurCore(registry);
        getLogger().info("Loaded " + registry.snapshot().all().size() + " enchantments.");
    }

    private void connectBurCore(EnchantmentRegistry registry) {
        if (!getServer().getPluginManager().isPluginEnabled("BurCore")) {
            return;
        }
        try {
            if (BurCoreHook.connect(this, registry)) {
                getLogger().info("Connected to BurCore.");
            } else {
                getLogger().warning("This version of BurCore does not fit. BurEnchant works without it.");
            }
        } catch (LinkageError | RuntimeException error) {
            getLogger().log(Level.WARNING, "Could not connect to BurCore. BurEnchant works without it.", error);
        }
    }

    /** Bukkit removes listeners, tasks and services itself. */
    @Override
    public void onDisable() {
        if (menus != null) {
            menus.closeAll();
        }
    }

    private void listen(Listener listener) {
        getServer().getPluginManager().registerEvents(listener, this);
    }

    private void logReload(ReloadResult result) {
        logIssues(result.issues());
        if (result.applied()) {
            getLogger().info("Reloaded.");
        } else {
            getLogger().severe("Reload failed. Everything stays as it was.");
        }
    }

    private void logIssues(List<ConfigIssue> issues) {
        for (ConfigIssue issue : issues) {
            getLogger().log(issue.isError() ? Level.SEVERE : Level.WARNING, issue.toString());
        }
    }
}
