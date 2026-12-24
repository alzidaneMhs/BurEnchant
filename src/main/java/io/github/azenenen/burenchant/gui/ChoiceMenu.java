package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.Services;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** A question with up to three answers, used for confirmations. */
final class ChoiceMenu extends Menu {

    record Choice(Material material, Component name, Runnable action) {
    }

    private static final int[] SLOTS = {11, 13, 15};

    private final List<Choice> choices;

    ChoiceMenu(Services services, Player player, String permission, Component title, List<Choice> choices) {
        super(services, player, permission, 3, title);
        this.choices = choices;
    }

    @Override
    protected void draw() {
        for (int i = 0; i < choices.size(); i++) {
            Choice choice = choices.get(i);
            button(SLOTS[i], icon(choice.material(), choice.name()), click -> choice.action().run());
        }
    }
}
