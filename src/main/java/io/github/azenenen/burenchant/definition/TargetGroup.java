package io.github.azenenen.burenchant.definition;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;
import org.bukkit.Material;

/**
 * Named sets of items. Members are matched by name, so items added by newer Minecraft versions
 * (copper tools, spears) are included automatically.
 */
public enum TargetGroup {
    SWORDS(suffix("_SWORD")),
    AXES(suffix("_AXE")),
    PICKAXES(suffix("_PICKAXE")),
    SHOVELS(suffix("_SHOVEL")),
    HOES(suffix("_HOE")),
    BOWS(name("BOW")),
    CROSSBOWS(name("CROSSBOW")),
    TRIDENTS(name("TRIDENT")),
    FISHING_RODS(name("FISHING_ROD")),
    HELMETS(suffix("_HELMET")),
    CHESTPLATES(suffix("_CHESTPLATE")),
    LEGGINGS(suffix("_LEGGINGS")),
    BOOTS(suffix("_BOOTS")),
    SHIELDS(name("SHIELD")),
    TOOLS(suffix("_AXE", "_PICKAXE", "_SHOVEL", "_HOE")),
    WEAPONS(suffix("_SWORD", "_AXE", "_SPEAR").or(name("BOW", "CROSSBOW", "TRIDENT", "MACE"))),
    ARMOR(suffix("_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS")),
    ALL_DAMAGEABLE_ITEMS(material -> material.getMaxDurability() > 0);

    private final Set<Material> materials;

    TargetGroup(Predicate<Material> filter) {
        Set<Material> matching = EnumSet.noneOf(Material.class);
        for (Material material : Material.values()) {
            if (!material.name().startsWith("LEGACY_") && filter.test(material)) {
                matching.add(material);
            }
        }
        this.materials = Collections.unmodifiableSet(matching);
    }

    public Set<Material> materials() {
        return materials;
    }

    private static Predicate<Material> suffix(String... suffixes) {
        return material -> Arrays.stream(suffixes).anyMatch(material.name()::endsWith);
    }

    private static Predicate<Material> name(String... names) {
        return material -> Arrays.asList(names).contains(material.name());
    }
}
