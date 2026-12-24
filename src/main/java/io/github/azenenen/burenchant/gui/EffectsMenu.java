package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.definition.Parameter;
import io.github.azenenen.burenchant.engine.ContextKey;
import io.github.azenenen.burenchant.engine.EffectType;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.Player;

final class EffectsMenu extends BindingListMenu<EffectType> {

    EffectsMenu(Services services, Player player, EnchantmentDraft draft) {
        super(services, player, draft, MessageKey.EFFECTS_TITLE, Material.BLAZE_POWDER, MessageKey.EFFECTS_ADD,
                MessageKey.EFFECTS_CHOOSE, services.types().effects());
    }

    @Override
    protected List<Map<String, Object>> entries() {
        return draft.effects();
    }

    @Override
    protected List<Parameter> parametersOf(EffectType type) {
        return type.parameters();
    }

    @Override
    protected Set<ContextKey> needsOf(EffectType type) {
        return type.needs();
    }

    @Override
    protected boolean orderMatters() {
        return true;
    }
}
