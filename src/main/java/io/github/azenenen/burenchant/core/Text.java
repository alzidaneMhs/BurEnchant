package io.github.azenenen.burenchant.core;

import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/** Text formatting helpers. */
public final class Text {

    private static final Pattern LEGACY_CODE = Pattern.compile("&[0-9a-fk-orA-FK-OR]");
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    /** {@code FISHING_RODS} becomes "Fishing Rods". */
    public static String words(String name) {
        return Arrays.stream(name.toLowerCase(Locale.ROOT).split("_"))
                .map(word -> word.isEmpty() ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining(" "));
    }

    private Text() {
    }

    /** Reads MiniMessage, or {@code &6} style codes if the text contains any. */
    public static Component parse(String text) {
        return LEGACY_CODE.matcher(text).find()
                ? LegacyComponentSerializer.legacyAmpersand().deserialize(text)
                : MiniMessage.miniMessage().deserialize(text);
    }

    /** Like {@link #parse}, without the italics Minecraft adds to item names and lore. */
    public static Component item(String text) {
        return upright(parse(text));
    }

    public static Component plainItem(String text, TextColor color) {
        return upright(Component.text(text, color));
    }

    public static Component upright(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** The text without any formatting. */
    public static String plain(String text) {
        return PlainTextComponentSerializer.plainText().serialize(parse(text));
    }

    /** Roman numerals up to ten, digits above. */
    public static String level(int level) {
        return level >= 1 && level <= ROMAN.length ? ROMAN[level - 1] : Integer.toString(level);
    }

    /** Drops the decimals of whole numbers. */
    public static String number(double value) {
        return value == Math.rint(value) && Math.abs(value) < 1e15
                ? Long.toString((long) value)
                : Double.toString(value);
    }
}
