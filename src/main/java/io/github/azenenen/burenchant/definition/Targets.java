package io.github.azenenen.burenchant.definition;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;

/** Items an enchantment fits on, as written ({@code groups}, {@code materials}) and resolved ({@code all}). */
public record Targets(List<TargetGroup> groups, List<Material> materials, Set<Material> all) {

    public static Targets of(List<TargetGroup> groups, List<Material> materials) {
        Set<Material> all = EnumSet.noneOf(Material.class);
        groups.forEach(group -> all.addAll(group.materials()));
        all.addAll(materials);
        return new Targets(List.copyOf(groups), List.copyOf(materials), Collections.unmodifiableSet(all));
    }

    public boolean contains(Material material) {
        return all.contains(material);
    }
}
