package io.github.azenenen.burenchant.pack;

import io.github.azenenen.burenchant.definition.Rarity;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * Pictures behind the menus, in the order of {@code tools/textures.py}. Each one is a single huge letter at the
 * start of the title.
 */
public enum Background {
    ROWS_2, ROWS_3, ROWS_4, ROWS_5, ROWS_6, MAIN, MAIN_ADMIN, BROWSER,
    DETAIL_COMMON, DETAIL_RARE, DETAIL_EPIC, DETAIL_SAINT, DETAIL_SUPREME;

    private static final Key FONT = Key.key("burenchant", "menu");
    /** Moves to the left edge of the menu. */
    private static final char TO_EDGE = '\uE000';
    /** Moves back to where the title starts. */
    private static final char TO_TITLE = '\uE001';
    private static final char FIRST = '\uE100';
    private static final TextColor TITLE = TextColor.color(0xFFE9B8);

    public static Background plain(int rows) {
        return valueOf("ROWS_" + rows);
    }

    public static Background detail(Rarity rarity) {
        return valueOf("DETAIL_" + rarity.name());
    }

    public char letter() {
        return (char) (FIRST + ordinal());
    }

    Component behind(Component title) {
        return Component.textOfChildren(
                Component.text("" + TO_EDGE + letter() + TO_TITLE, NamedTextColor.WHITE).font(FONT),
                Component.empty().color(TITLE).append(title));
    }
}
