package io.github.azenenen.burenchant.gui;

import io.github.azenenen.burenchant.core.MessageKey;
import io.github.azenenen.burenchant.core.Services;
import io.github.azenenen.burenchant.core.Text;
import io.github.azenenen.burenchant.custom.DefinitionCodec;
import io.github.azenenen.burenchant.definition.Category;
import io.github.azenenen.burenchant.definition.CooldownScope;
import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.definition.Parameter;
import io.github.azenenen.burenchant.definition.Rarity;
import io.github.azenenen.burenchant.engine.TriggerType;
import io.github.azenenen.burenchant.pack.Icon;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Overview of a draft; every part of the enchantment is one click away. */
final class EditorMenu extends EditorPart {

    private static final Parameter CHANCE = Parameter.number("chance", 100.0, 0, 100);
    private static final Parameter COOLDOWN =
            Parameter.integer("cooldown", 0, 0, DefinitionCodec.MAX_COOLDOWN_TICKS);

    EditorMenu(Services services, Player player, EnchantmentDraft draft) {
        super(services, player, draft, 5, services.messages().render(MessageKey.EDITOR_TITLE,
                Placeholder.unparsed("id", draft.id().toString())));
    }

    @Override
    protected void draw() {
        drawIdentity();
        drawBehavior();
        drawActivation();
        button(36, icon(Icon.BACK, text(MessageKey.GUI_BACK)), click -> leave());
        button(40, icon(Material.EMERALD_BLOCK, text(MessageKey.EDITOR_REVIEW)),
                click -> new ReviewMenu(services, player, draft).open());
        button(44, icon(Icon.CLOSE, text(MessageKey.GUI_CLOSE)), click -> {
            player.closeInventory();
            onClosed();
        });
    }

    private void drawIdentity() {
        show(0, icon(Material.OAK_SIGN, text(MessageKey.EDITOR_ID), current(draft.id())));
        button(1, icon(Material.NAME_TAG, text(MessageKey.EDITOR_NAME),
                Text.item(String.valueOf(draft.get("display", "name"))), change()), click ->
                askText(MessageKey.PROMPT_NAME, "", input -> draft.set("display", "name", input)));
        button(2, icon(Material.WRITABLE_BOOK, text(MessageKey.EDITOR_DESCRIPTION),
                current(draft.get("display", "description")), change()), click ->
                askText(MessageKey.PROMPT_DESCRIPTION, "",
                        input -> draft.set("display", "description", splitList(input, "|"))));
        button(4, icon(Material.EXPERIENCE_BOTTLE, text(MessageKey.EDITOR_MAX_LEVEL),
                current(draft.get("settings", "max-level")), change()), click ->
                askInteger("max-level", value -> draft.set("settings", "max-level", value)));
        cycleButton(5, Material.DIAMOND, MessageKey.EDITOR_RARITY, draft.section("settings"), "rarity",
                Rarity.values());
        cycleButton(6, Material.CHEST, MessageKey.EDITOR_CATEGORY, draft.section("settings"), "category",
                Category.values());
        toggleButton(8, Material.LEVER, text(MessageKey.EDITOR_ENABLED), "settings", "enabled");
        for (ObtainSource source : ObtainSource.values()) {
            toggleButton(11 + 2 * source.ordinal(), Descriptions.icon(source), text(MessageKey.SOURCE_TOGGLE,
                    Placeholder.component("source", Descriptions.source(services, source))), "obtaining",
                    source.key());
        }
    }

    private void drawBehavior() {
        button(18, icon(Material.DIAMOND_SWORD, text(MessageKey.EDITOR_TARGETS),
                current(draft.texts("targets", "groups")), current(draft.texts("targets", "materials")), change()),
                click -> new TargetsMenu(services, player, draft).open());
        Object trigger = draft.get("activation", "trigger");
        button(20, icon(Material.TRIPWIRE_HOOK, text(MessageKey.EDITOR_TRIGGER), current(trigger), change()),
                click -> pickTrigger());
        button(22, icon(Material.COMPARATOR, text(MessageKey.EDITOR_CONDITIONS), current(types(draft.conditions())),
                change()), click -> new ConditionsMenu(services, player, draft).open());
        button(24, icon(Material.BLAZE_POWDER, text(MessageKey.EDITOR_EFFECTS), current(types(draft.effects())),
                change()), click -> new EffectsMenu(services, player, draft).open());
        button(26, icon(Material.SHEARS, text(MessageKey.EDITOR_CONFLICTS), current(draft.conflicts()), change()),
                click -> askList("conflicts", draft::conflicts));
    }

    private void drawActivation() {
        button(28, icon(Material.RABBIT_FOOT, text(MessageKey.EDITOR_CHANCE),
                current(draft.get("activation", "chance")), change()), click ->
                askNumber("chance", CHANCE, value -> draft.set("activation", "chance", value)));
        button(30, icon(Material.CLOCK, text(MessageKey.EDITOR_COOLDOWN),
                current(draft.cooldown().get("duration-ticks")), change()), click ->
                askNumber("cooldown", COOLDOWN, value -> draft.cooldown().put("duration-ticks", value)));
        cycleButton(31, Material.PLAYER_HEAD, MessageKey.EDITOR_SCOPE, draft.cooldown(), "scope",
                CooldownScope.values());
        button(32, icon(Material.HOPPER, text(MessageKey.EDITOR_PRIORITY), current(draft.get("settings", "priority")),
                change()), click -> askInteger("priority", value -> draft.set("settings", "priority", value)));
        toggleButton(34, Material.CHAIN_COMMAND_BLOCK, text(MessageKey.EDITOR_CHAIN), "activation", "allow-trigger-chain");
    }

    private Component change() {
        return text(MessageKey.GUI_CLICK_CHANGE);
    }

    private static List<String> types(List<Map<String, Object>> entries) {
        return entries.stream().map(entry -> String.valueOf(entry.getOrDefault("type", "group"))).toList();
    }

    private void cycleButton(int slot, Material material, MessageKey name, Map<String, Object> section, String key,
                             Enum<?>[] values) {
        button(slot, icon(material, text(name), current(section.get(key)), text(MessageKey.GUI_CLICK_CYCLE)),
                click -> {
                    List<String> names = Arrays.stream(values).map(Enum::name).toList();
                    section.put(key, cycle(names, String.valueOf(section.get(key)), click));
                    draft.markDirty();
                    redraw();
                });
    }

    private void toggleButton(int slot, Material material, Component name, String section, String key) {
        boolean on = Boolean.TRUE.equals(draft.get(section, key));
        button(slot, icon(material, name, yesNo(on), change()), click -> {
            draft.set(section, key, !on);
            redraw();
        });
    }

    private void pickTrigger() {
        new PickerMenu<>(services, player, permissionFor(draft), text(MessageKey.TRIGGER_TITLE), this,
                List.<TriggerType>copyOf(services.types().triggers().all()),
                type -> glowing(icon(Material.TRIPWIRE_HOOK, Text.plainItem(type.id(), NamedTextColor.GOLD),
                        Text.plainItem(type.description(), NamedTextColor.GRAY),
                        Text.plainItem("Slots: " + (type.slots().isEmpty() ? "the item itself" : type.slots()),
                                NamedTextColor.DARK_GRAY),
                        Text.plainItem("Offers: " + type.provides(), NamedTextColor.DARK_GRAY)),
                        type.id().equals(draft.get("activation", "trigger"))),
                type -> {
                    draft.set("activation", "trigger", type.id());
                    open();
                }).open();
    }

    private void leave() {
        if (!draft.isDirty()) {
            services.drafts().remove(player);
            Menus.main(services, player);
            return;
        }
        var id = Placeholder.unparsed("id", draft.id().toString());
        new ChoiceMenu(services, player, permissionFor(draft), text(MessageKey.UNSAVED_TITLE), List.of(
                new ChoiceMenu.Choice(Material.EMERALD_BLOCK, text(MessageKey.UNSAVED_REVIEW),
                        () -> new ReviewMenu(services, player, draft).open()),
                new ChoiceMenu.Choice(Material.WRITABLE_BOOK, text(MessageKey.UNSAVED_CONTINUE, id), this::open),
                new ChoiceMenu.Choice(Material.TNT, text(MessageKey.UNSAVED_DISCARD, id), () -> {
                    services.drafts().remove(player);
                    Menus.main(services, player);
                }))).open();
    }
}
