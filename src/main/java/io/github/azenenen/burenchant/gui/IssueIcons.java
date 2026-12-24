package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.ConfigIssue;
import io.github.azenenen.burenchant.core.Text;
import java.util.List;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Icons for problems, with the text broken into lines that fit on the screen. */
final class IssueIcons {

    private static final int LINE_LENGTH = 50;

    private IssueIcons() {
    }

    static ItemStack of(ConfigIssue issue) {
        return Menu.icon(issue.isError() ? Material.RED_CONCRETE : Material.YELLOW_CONCRETE,
                Text.plainItem(issue.severity() + ": " + issue.location(),
                        issue.isError() ? NamedTextColor.RED : NamedTextColor.YELLOW),
                wrap(issue.reason()).stream()
                        .map(line -> Text.plainItem(line, NamedTextColor.GRAY)).toList());
    }

    private static List<String> wrap(String text) {
        StringBuilder result = new StringBuilder();
        int length = 0;
        for (String word : text.split("\\s+")) {
            if (length > 0 && length + word.length() > LINE_LENGTH) {
                result.append('\n');
                length = 0;
            } else if (length > 0) {
                result.append(' ');
            }
            result.append(word);
            length += word.length() + 1;
        }
        return result.toString().lines().limit(20).toList();
    }
}
