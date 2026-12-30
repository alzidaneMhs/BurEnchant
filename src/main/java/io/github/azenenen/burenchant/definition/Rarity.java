package io.github.azenenen.burenchant.definition;

import static io.github.azenenen.burenchant.definition.ObtainSource.ENCHANTING_TABLE;
import static io.github.azenenen.burenchant.definition.ObtainSource.LOOTING;
import static io.github.azenenen.burenchant.definition.ObtainSource.TRADING;

import java.util.Locale;
import java.util.Set;
import net.kyori.adventure.text.format.NamedTextColor;

/** How hard an enchantment is to find, and where. Also given to the enchantments of the game itself. */
public enum Rarity {
    COMMON(NamedTextColor.WHITE, LOOTING, TRADING, ENCHANTING_TABLE),
    RARE(NamedTextColor.BLUE, LOOTING, TRADING, ENCHANTING_TABLE),
    EPIC(NamedTextColor.LIGHT_PURPLE, LOOTING, TRADING, ENCHANTING_TABLE),
    SAINT(NamedTextColor.GOLD, LOOTING, TRADING),
    SUPREME(NamedTextColor.RED, TRADING);

    private final NamedTextColor color;
    private final Set<ObtainSource> sources;

    Rarity(NamedTextColor color, ObtainSource... sources) {
        this.color = color;
        this.sources = Set.of(sources);
    }

    public NamedTextColor color() {
        return color;
    }

    /** The only places where enchantments of this rarity may be found. */
    public Set<ObtainSource> sources() {
        return sources;
    }

    /** What replaces a rarity of version 0.1.0 that no longer exists, or {@code null}. */
    public static Rarity replacing(String oldName) {
        return switch (oldName.toUpperCase(Locale.ROOT)) {
            case "UNCOMMON" -> COMMON;
            case "LEGENDARY" -> SAINT;
            case "MYTHIC", "DIVINE" -> SUPREME;
            default -> null;
        };
    }
}
