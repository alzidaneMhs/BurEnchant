package io.github.azenenen.burenchant.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.PluginTestBase;
import io.github.azenenen.burenchant.api.BurEnchantApi;
import io.github.azenenen.burenchant.condition.Conditions;
import io.github.azenenen.burenchant.core.ConfigIssue;
import io.github.azenenen.burenchant.custom.DefinitionCodec;
import io.github.azenenen.burenchant.custom.DefinitionManager;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.effect.Corruption;
import io.github.azenenen.burenchant.effect.Effects;
import io.github.azenenen.burenchant.engine.ComponentTypes;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.trigger.Triggers;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EnchantmentItemsTest extends PluginTestBase {

    private BurEnchantApi api;

    @BeforeEach
    void loadApi() {
        api = server.getServicesManager().load(BurEnchantApi.class);
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey("burenchant", name);
    }

    private static List<String> lore(ItemStack item) {
        List<Component> lore = item.getItemMeta().lore();
        return lore == null ? List.of() : lore.stream().map(PlainTextComponentSerializer.plainText()::serialize).toList();
    }

    @Test
    void storesLevelsAndKeepsEverythingElse() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        sword.addEnchantment(Enchantment.UNBREAKING, 2);
        sword.editMeta(meta -> meta.lore(List.of(Component.text("Family heirloom"))));
        ItemStack untouched = sword.clone();

        ItemStack one = api.apply(sword, key("inferno"), 2).orElseThrow();
        ItemStack two = api.apply(one, key("executioner"), 1).orElseThrow();
        assertEquals(untouched, sword);
        assertEquals(Map.of(key("inferno"), 2, key("executioner"), 1), api.enchantmentsOn(two));
        assertEquals(List.of("Executioner I", "Inferno II", "Family heirloom"), lore(two));
        assertEquals(2, two.getEnchantmentLevel(Enchantment.UNBREAKING));

        ItemStack upgraded = api.apply(two, key("inferno"), 5).orElseThrow();
        assertEquals(List.of("Executioner I", "Inferno V", "Family heirloom"), lore(upgraded));

        ItemStack clean = api.remove(api.remove(two, key("inferno")).orElseThrow(), key("executioner")).orElseThrow();
        assertEquals(untouched, clean);
    }

    @Test
    void itemIdStaysTheSameAndDiffersBetweenItems() {
        ItemStack first = api.apply(new ItemStack(Material.IRON_SWORD), key("inferno"), 1).orElseThrow();
        ItemStack second = api.apply(new ItemStack(Material.IRON_SWORD), key("inferno"), 1).orElseThrow();
        String id = ItemEnchantments.read(first).itemId();
        assertFalse(id.isEmpty());
        assertNotEquals(id, ItemEnchantments.read(second).itemId());
        assertEquals(id, ItemEnchantments.read(api.apply(first, key("venomous"), 1).orElseThrow()).itemId());
    }

    @Test
    void booksOfTheSameKindStack() {
        assertTrue(api.createBook(key("inferno"), 1).orElseThrow()
                .isSimilar(api.createBook(key("inferno"), 1).orElseThrow()));
    }

    @Test
    void refusesWhatDoesNotFit() {
        ItemStack sword = api.apply(new ItemStack(Material.IRON_SWORD), key("inferno"), 1).orElseThrow();
        assertTrue(api.apply(sword, key("frostbite"), 1).isEmpty(), "conflict");
        assertTrue(api.apply(sword, key("swift"), 1).isEmpty(), "wrong item");
        assertTrue(api.apply(sword, key("inferno"), 6).isEmpty(), "level too high");
        assertTrue(api.apply(sword, key("inferno"), 0).isEmpty(), "level too low");
        assertTrue(api.apply(sword, key("nothing"), 1).isEmpty(), "unknown");
        assertTrue(api.apply(new ItemStack(Material.IRON_SWORD, 2), key("inferno"), 1).isEmpty(), "stack");
    }

    @Test
    void ordinaryItemsHaveNoData() {
        assertEquals(Map.of(), api.enchantmentsOn(new ItemStack(Material.STONE)));
        assertEquals(Map.of(), api.enchantmentsOn(null));
        assertNull(new ItemStack(Material.STONE).getItemMeta().lore());
        assertEquals(new EnchantmentId("burenchant", "inferno"), EnchantmentId.parseWithDefault("inferno"));
    }

    /** The rule used by the anvil and by clicking a book onto an item. */
    @Test
    void equalLevelsCombineToTheNextOne() throws IOException {
        List<ConfigIssue> issues = new ArrayList<>();
        ComponentTypes types = new ComponentTypes();
        Triggers.register(types.triggers());
        Conditions.register(types.conditions());
        Effects.register(types.effects(), new Corruption());
        EnchantmentRegistry registry = new EnchantmentRegistry();
        issues.addAll(new DefinitionManager(plugin.getDataFolder().toPath(), plugin::getResource,
                new DefinitionCodec(types), registry).loadInitial());
        assertEquals(List.of(), issues);
        EnchantmentItems items = new EnchantmentItems(registry);
        EnchantmentDefinition inferno =
                registry.snapshot().definition(EnchantmentId.parse("burenchant:inferno")).orElseThrow();

        ItemStack sword = items.apply(new ItemStack(Material.IRON_SWORD), inferno, 2).item();
        assertEquals(Map.of(inferno.id(), 3), ItemEnchantments.read(items.merge(sword, inferno, 2).item()).levels());
        assertEquals(Map.of(inferno.id(), 4), ItemEnchantments.read(items.merge(sword, inferno, 4).item()).levels());
        assertFalse(items.merge(sword, inferno, 1).success(), "would not improve");
        ItemStack highest = items.apply(sword, inferno, 5).item();
        assertFalse(items.merge(highest, inferno, 5).success(), "already at the limit");
    }
}
