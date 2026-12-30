package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.definition.TargetGroup;
import io.github.azenenen.burenchant.definition.Targets;
import io.github.azenenen.burenchant.pack.Icon;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Chooses item groups by clicking and single items by name. */
final class TargetsMenu extends EditorPart {

    TargetsMenu(Services services, Player player, EnchantmentDraft draft) {
        super(services, player, draft, 4, services.messages().render(MessageKey.TARGETS_TITLE));
    }

    @Override
    protected void draw() {
        List<String> selected = draft.texts("targets", "groups");
        TargetGroup[] groups = TargetGroup.values();
        for (int i = 0; i < groups.length; i++) {
            TargetGroup group = groups[i];
            boolean on = selected.contains(group.name());
            Material sample = group.materials().iterator().next();
            button(i, glowing(icon(sample, Text.plainItem(group.name(), on ? NamedTextColor.GREEN : NamedTextColor.GRAY),
                    yesNo(on), text(MessageKey.GUI_CLICK_CHANGE)), on), click -> {
                        if (!selected.remove(group.name())) {
                            selected.add(group.name());
                        }
                        draft.markDirty();
                        redraw();
                    });
        }
        List<String> materials = draft.texts("targets", "materials");
        button(27, icon(Icon.BACK, text(MessageKey.GUI_BACK)),
                click -> new EditorMenu(services, player, draft).open());
        button(30, icon(Material.NAME_TAG, text(MessageKey.TARGETS_MATERIALS), current(materials),
                text(MessageKey.GUI_CLICK_CHANGE), text(MessageKey.BINDING_RESET_HINT)), click -> {
                    if (click.isRightClick()) {
                        draft.set("targets", "materials", new ArrayList<>());
                        redraw();
                    } else {
                        askList("materials", names -> draft.set("targets", "materials", names));
                    }
                });
        Targets resolved = Targets.of(selected.stream().map(TargetGroup::valueOf).toList(),
                materials.stream().map(Material::matchMaterial).filter(Objects::nonNull).toList());
        show(32, icon(Material.PAPER, text(MessageKey.TARGETS_RESULT,
                Placeholder.unparsed("count", "" + resolved.all().size())),
                current(resolved.all().stream().map(Material::name).toList())));
    }
}
