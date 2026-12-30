package io.github.azenenen.burenchant.obtaining;

import io.github.azenenen.burenchant.core.ConfigurationService;
import io.github.azenenen.burenchant.core.ObtainingSettings;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.definition.Rarity;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.engine.RegisteredEnchantment;
import io.github.azenenen.burenchant.item.ItemEnchantments;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.bukkit.inventory.ItemStack;

/** Chooses at random which enchantment the world gives to a player. */
final class BookSource {

    private final ConfigurationService configuration;
    private final EnchantmentRegistry registry;
    private final DoubleSupplier random;

    /** @param random numbers from 0 (included) to 1 (excluded) */
    BookSource(ConfigurationService configuration, EnchantmentRegistry registry, DoubleSupplier random) {
        this.configuration = configuration;
        this.registry = registry;
        this.random = random;
    }

    ObtainingSettings settings() {
        return configuration.active().settings().obtaining();
    }

    boolean roll(double percent) {
        return random.getAsDouble() * 100 < percent;
    }

    /** Picks by rarity among the enchantments this source may give, or returns empty if there are none. */
    Optional<EnchantmentDefinition> pick(ObtainSource source, Predicate<EnchantmentDefinition> filter) {
        List<EnchantmentDefinition> choices = registry.snapshot().all().stream()
                .map(RegisteredEnchantment::definition)
                .filter(definition -> settings().allows(source, definition))
                .filter(filter).toList();
        return choose(choices, EnchantmentDefinition::rarity);
    }

    /** First decides on a rarity that is available, then picks evenly among the choices that have it. */
    <T> Optional<T> choose(List<T> choices, Function<T, Rarity> rarityOf) {
        Map<Rarity, List<T>> byRarity = choices.stream()
                .collect(Collectors.groupingBy(rarityOf, () -> new EnumMap<>(Rarity.class), Collectors.toList()));
        Map<Rarity, Integer> weights = settings().rarityWeights();
        double left = random.getAsDouble() * byRarity.keySet().stream().mapToInt(weights::get).sum();
        for (Map.Entry<Rarity, List<T>> entry : byRarity.entrySet()) {
            left -= weights.get(entry.getKey());
            if (left < 0) {
                return Optional.of(entry.getValue().get((int) (random.getAsDouble() * entry.getValue().size())));
            }
        }
        return Optional.empty();
    }

    /** A level up to the highest one given, low levels being more common. */
    int level(int highest) {
        return 1 + (int) (highest * Math.min(random.getAsDouble(), random.getAsDouble()));
    }

    /** Whether everything on the book may currently be obtained there. */
    boolean allows(ObtainSource source, ItemStack book) {
        for (EnchantmentId id : ItemEnchantments.read(book).levels().keySet()) {
            if (registry.snapshot().definition(id).filter(found -> settings().allows(source, found)).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
