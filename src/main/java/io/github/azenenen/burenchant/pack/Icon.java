package io.github.azenenen.burenchant.pack;

import io.github.azenenen.burenchant.definition.Rarity;
import org.bukkit.Material;

/** Buttons with a picture in the resource pack, in the order of {@code tools/textures.py}. */
public enum Icon {
    BACK(Material.ARROW),
    CLOSE(Material.BARRIER),
    PREVIOUS(Material.SPECTRAL_ARROW),
    NEXT(Material.SPECTRAL_ARROW),
    PAGE(Material.PAPER),
    BROWSE(Material.ENCHANTED_BOOK),
    HELP(Material.BOOK),
    ADMIN(Material.COMMAND_BLOCK),
    CATEGORY(Material.CHEST),
    RARITY(Material.DIAMOND),
    SEARCH(Material.NAME_TAG),
    HELD(Material.DIAMOND_SWORD),
    NEW(Material.CLOCK),
    SOURCE(Material.COMPASS),
    GEM_COMMON(Material.DIAMOND),
    GEM_RARE(Material.DIAMOND),
    GEM_EPIC(Material.DIAMOND),
    GEM_SAINT(Material.DIAMOND),
    GEM_SUPREME(Material.DIAMOND);

    private static final int FIRST_MODEL = 861101;

    private final Material material;

    Icon(Material material) {
        this.material = material;
    }

    public static Icon gem(Rarity rarity) {
        return valueOf("GEM_" + rarity.name());
    }

    /** What players without the resource pack see. */
    public Material material() {
        return material;
    }

    public int model() {
        return FIRST_MODEL + ordinal();
    }
}
