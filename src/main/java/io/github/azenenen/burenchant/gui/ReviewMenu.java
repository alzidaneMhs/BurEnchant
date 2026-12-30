package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.ConfigIssue;
import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.pack.Icon;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Validates the draft exactly like a file and saves it if there are no errors. */
final class ReviewMenu extends EditorPart {

    private static final int FIRST_ISSUE = 9;
    private static final int MAX_ISSUES = 18;

    ReviewMenu(Services services, Player player, EnchantmentDraft draft) {
        super(services, player, draft, 4, services.messages().render(MessageKey.REVIEW_TITLE,
                Placeholder.unparsed("id", draft.id().toString())));
    }

    @Override
    protected void draw() {
        List<ConfigIssue> issues = new ArrayList<>();
        EnchantmentDefinition definition = validate(issues);
        if (definition != null) {
            show(4, icon(Material.ENCHANTED_BOOK, Descriptions.name(definition),
                    Descriptions.details(services, definition)));
            button(31, icon(Material.EMERALD_BLOCK, text(MessageKey.REVIEW_SAVE),
                    value(MessageKey.REVIEW_FILE, services.definitions().targetFile(draft.id()))), click -> save());
        } else {
            show(31, icon(Material.REDSTONE_BLOCK, text(MessageKey.REVIEW_BLOCKED)));
        }
        if (issues.isEmpty()) {
            show(FIRST_ISSUE, icon(Material.LIME_DYE, text(MessageKey.REVIEW_VALID)));
        }
        for (int i = 0; i < issues.size() && i < MAX_ISSUES; i++) {
            show(FIRST_ISSUE + i, IssueIcons.of(issues.get(i)));
        }
        button(27, icon(Icon.BACK, text(MessageKey.GUI_BACK)),
                click -> new EditorMenu(services, player, draft).open());
    }

    private EnchantmentDefinition validate(List<ConfigIssue> issues) {
        EnchantmentDefinition definition = services.codec().read(draft.tree(), draft.id().toString(), issues);
        // Someone else may have created or deleted the enchantment in the meantime.
        if (draft.isNew() && services.registry().snapshot().find(draft.id()).isPresent()) {
            issues.add(ConfigIssue.error(draft.id().toString(), "id",
                    services.messages().plain(MessageKey.REVIEW_ID_TAKEN)));
            return null;
        }
        return definition;
    }

    private void save() {
        EnchantmentDefinition definition = validate(new ArrayList<>());
        if (definition == null) {
            redraw();
            return;
        }
        try {
            services.definitions().save(definition);
        } catch (IOException exception) {
            services.send(player, MessageKey.ACTION_FAILED, Placeholder.unparsed("reason", exception.getMessage()));
            return;
        }
        services.drafts().remove(player);
        services.send(player, MessageKey.SAVED, Placeholder.unparsed("id", draft.id().toString()));
        Menus.details(services, player, draft.id());
    }
}
