package io.github.azenenen.burenchant.obtaining;

import io.github.azenenen.burenchant.core.ConfigurationService;
import io.github.azenenen.burenchant.core.ObtainingSettings;
import io.github.azenenen.burenchant.definition.EnchantmentDefinition;
import io.github.azenenen.burenchant.definition.EnchantmentId;
import io.github.azenenen.burenchant.definition.ObtainSource;
import io.github.azenenen.burenchant.engine.EnchantmentRegistry;
import io.github.azenenen.burenchant.engine.RegisteredEnchantment;
import io.github.azenenen.burenchant.item.ItemEnchantments;
import java.util.List;
import java.util.Optional;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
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
        double left = random.getAsDouble() * choices.stream().mapToInt(this::weight).sum();
        for (EnchantmentDefinition choice : choices) {
            left -= weight(choice);
            if (left < 0) {
                return Optional.of(choice);
            }
        }
        return Optional.empty();
    }

    private int weight(EnchantmentDefinition definition) {
        return settings().rarityWeights().get(definition.rarity());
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
