package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.definition.Parameter;
import io.github.azenenen.burenchant.engine.ConditionType;
import io.github.azenenen.burenchant.engine.ContextKey;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

final class ConditionsMenu extends BindingListMenu<ConditionType> {

    ConditionsMenu(Services services, Player player, EnchantmentDraft draft) {
        super(services, player, draft, MessageKey.CONDITIONS_TITLE, Material.COMPARATOR, MessageKey.CONDITIONS_ADD,
                MessageKey.CONDITIONS_CHOOSE, services.types().conditions());
    }

    @Override
    protected void draw() {
        super.draw();
        boolean any = draft.anyCondition();
        button(33, icon(Material.LEVER, text(MessageKey.CONDITIONS_MODE), text(MessageKey.GUI_VALUE,
                Placeholder.component("value",
                        text(any ? MessageKey.CONDITIONS_ANY : MessageKey.CONDITIONS_ALL))),
                text(MessageKey.GUI_CLICK_CHANGE)), click -> {
                    draft.anyCondition(!any);
                    redraw();
                });
    }

    @Override
    protected List<Map<String, Object>> entries() {
        return draft.conditions();
    }

    @Override
    protected List<Parameter> parametersOf(ConditionType type) {
        return type.parameters();
    }

    @Override
    protected Set<ContextKey> needsOf(ConditionType type) {
        return type.needs();
    }

    @Override
    protected boolean orderMatters() {
        return false;
    }
}
