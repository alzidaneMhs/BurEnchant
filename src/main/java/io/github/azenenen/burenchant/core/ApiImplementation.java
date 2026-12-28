package io.github.azenenen.burenchant.core;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import io.github.azenenen.burenchant.api.EnchantmentInfo;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.item.EnchantmentItems;
import io.github.azenenen.burenchant.item.ItemEnchantments;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

/** Translates between the public API and the internal model. */
public final class ApiImplementation implements BurEnchantApi {

    private final EnchantmentRegistry registry;
    private final EnchantmentItems items;
    private final BooleanSupplier activating;

    public ApiImplementation(EnchantmentRegistry registry, EnchantmentItems items, BooleanSupplier activating) {
        this.registry = registry;
        this.items = items;
        this.activating = activating;
    }

    public static NamespacedKey toKey(EnchantmentId id) {
        return new NamespacedKey(id.namespace(), id.key());
    }

    @Override
    public Collection<EnchantmentInfo> enchantments() {
        return registry.snapshot().all().stream().map(entry -> toInfo(entry.definition())).toList();
    }

    @Override
    public Optional<EnchantmentInfo> enchantment(NamespacedKey id) {
        return find(id).map(ApiImplementation::toInfo);
    }

    @Override
    public Map<NamespacedKey, Integer> enchantmentsOn(ItemStack item) {
        Map<NamespacedKey, Integer> result = new LinkedHashMap<>();
        ItemEnchantments.read(item).levels().forEach((id, level) -> result.put(toKey(id), level));
        return result;
    }

    @Override
    public Optional<ItemStack> apply(ItemStack item, NamespacedKey id, int level) {
        return find(id).map(definition -> items.apply(item, definition, level).item());
    }

    @Override
    public Optional<ItemStack> remove(ItemStack item, NamespacedKey id) {
        return find(id).flatMap(definition -> items.remove(item, definition.id()));
    }

    @Override
    public Optional<ItemStack> createBook(NamespacedKey id, int level) {
        return find(id).filter(definition -> level >= 1 && level <= definition.maxLevel())
                .map(definition -> items.createBook(definition, level));
    }

    @Override
    public boolean isActivating() {
        return activating.getAsBoolean();
    }

    private Optional<EnchantmentDefinition> find(NamespacedKey id) {
        // Bukkit keys allow characters that enchantment IDs do not, so compare instead of converting.
        return registry.snapshot().all().stream()
                .map(entry -> entry.definition())
                .filter(definition -> definition.id().toString().equals(id.toString()))
                .findFirst();
    }

    private static EnchantmentInfo toInfo(EnchantmentDefinition definition) {
        return new EnchantmentInfo(toKey(definition.id()), Text.plain(definition.displayName()),
                definition.maxLevel(), definition.rarity().name(), definition.category().name(),
                definition.enabled());
    }
}
