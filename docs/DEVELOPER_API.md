# Developer API

Everything in the package `io.github.azenenen.burenchant.api` is public. All other classes are
internal and may change without notice. The API is not published to a repository yet; compile against the JAR
and add `depend: [BurEnchant]` or `softdepend: [BurEnchant]` to your `plugin.yml`.

```java
BurEnchantApi api = Bukkit.getServicesManager().load(BurEnchantApi.class);
NamespacedKey inferno = new NamespacedKey("burenchant", "inferno");

ItemStack sword = api.apply(new ItemStack(Material.DIAMOND_SWORD), inferno, 3).orElseThrow();
Map<NamespacedKey, Integer> levels = api.enchantmentsOn(sword);
```

- Call it on the main thread.
- Methods never change the item you pass in; they return a changed copy.
- `EnchantmentActivateEvent` is called after conditions, cooldown and chance, right before the effects.
  Cancelling it skips the effects and does not start the cooldown. `getTrigger()` tells what caused it.
- `isActivating()` is true while effects run. Use it to tell damage and broken blocks caused by an
  enchantment from those the player caused directly.

Registering your own triggers, conditions or effects is not possible yet.

## Together with BurCore

If BurCore is installed, BurEnchant announces `BurEnchantApi` in the version 1.0.0 and tells BurCore which enchantments are on the weapon of a hit. Other
plugins can then use both without checking for BurEnchant themselves. It does not change damage through BurCore.
