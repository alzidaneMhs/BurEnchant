package io.github.azenenen.burenchant.core;

import io.github.azenenen.burenchant.pack.PackSettings;
import java.util.List;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Validated, immutable contents of {@code config.yml}.
 *
 * @param anvil          whether books and items can be combined in an anvil
 * @param dragAndDrop    whether a book can be clicked onto an item in the inventory
 * @param costPerLevel   experience levels charged per enchantment level
 * @param passiveSeconds how often worn items are checked for passive enchantments
 * @param newDays        how long an added enchantment is marked as new
 * @param obtaining      how players find enchantments in the world
 * @param resourcePack   who gets the resource pack, and from where
 */
public record PluginSettings(boolean debug, boolean anvil, boolean dragAndDrop, int costPerLevel,
                             int passiveSeconds, int newDays, ObtainingSettings obtaining,
                             PackSettings resourcePack) {

    static final int CONFIG_VERSION = 1;

    static PluginSettings parse(ConfigurationSection yaml, String file, List<ConfigIssue> issues) {
        TreeReader root = new TreeReader(TreeReader.toTree(yaml), file, "", issues);
        root.integer("config-version", null, CONFIG_VERSION, CONFIG_VERSION);
        boolean debug = root.bool("debug", false);
        TreeReader application = root.section("application");
        boolean anvil = application.bool("anvil", true);
        boolean dragAndDrop = application.bool("drag-and-drop", true);
        int cost = application.integer("cost-per-level", 3, 0, 30);
        application.finish();
        int passive = root.integer("passive-interval-seconds", 2, 1, 60);
        int newDays = root.integer("new-days", 7, 0, 365);
        ObtainingSettings obtaining = ObtainingSettings.parse(root.section("obtaining"));
        PackSettings resourcePack = PackSettings.parse(root.section("resource-pack"));
        root.finish();
        return new PluginSettings(debug, anvil, dragAndDrop, cost, passive, newDays, obtaining, resourcePack);
    }
}
