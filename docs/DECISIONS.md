# Decisions

## Build baseline (task 0)

| Item | Value |
|---|---|
| Minecraft range | 1.21 to 26.4.1 |
| Paper API | `1.21-R0.1-20240810.100446-132` |
| Bytecode | Java 21 |
| Build JDK | 25 |
| Gradle | 9.9.4 (wrapper, checksum pinned) |
| Main class | `io.github.azenenen.burenchant.BurEnchantPlugin` |
| Dependencies | None at runtime. BurCore is optional and only compiled against, with `libs/burcore-api-1.0.0.jar`. JUnit, MockBukkit and ByteBuddy for tests only. All versions pinned in `gradle.properties`. |

MockBukkit 4.15.0 is the last release built for the 1.21.1 API. Its own ByteBuddy does not support
Java 25, so a newer one is pinned for the tests.

## Specification conflicts, as resolved

- **Cooldown commit:** immediately before the effects run, after conditions and chance (01 section 4.3 states both orders).
- **Schema:** `chance` and `cooldown` live under `activation`; `settings` holds level, rarity, category, priority and enabled (02 sections 5 and 8 differ).
- **Triggers:** one trigger per enchantment in version 1 (the engine model allows a list, YAML and GUI allow one).
- **`chance_check`:** dropped. Conditions must be deterministic, and `activation.chance` covers it.
- **Combat triggers:** `player_attack` reads the attacker's item, `player_damaged` the victim's. Inferno uses `player_attack`.

## Catalog gaps, as filled

- `passive_tick` trigger for Swift, Night Vision, Aquatic and periodic Regeneration.
- `fatal_damage` trigger and a death-preventing effect. No included enchantment uses them anymore.
- New effects for Reflect, Iron Will, Magnetism, Harvester and Replant.
- `ITEM` cooldowns need a unique item ID in the item's persistent data.
- Built-in enchantments are YAML files that administrators may edit, but not through the GUI editor.

## Left out of version 1

- `entity_damage`, `player_land` and `player_move` triggers: covered by other triggers or too frequent.
- `true_damage`, `random_effect` and `effect_chain` effects.
- `EXPONENTIAL` and `CUSTOM_FORMULA` scaling, stacking policies, custom categories and SQLite.
- Registering triggers, conditions and effects from other plugins.

## Other choices

- `double_drop` became `multiply_drops`, `explosive_mining` became `area_mining`.
- A missing context, for example no target, never activates an enchantment, not even below `not`.
- Effects of one enchantment do not activate others unless those set `allow-trigger-chain`; at most 3 levels deep.
- Enchantments are found in chest loot, librarian trades and the enchanting table. Every source can be switched
  off for the server and for a single enchantment. The first draft of version 1 had only `/be give` and the menu.
- Soulbound, Void Walker, Phoenix and Frost Nova were removed: keeping items after death is unfair to others, and
  the other three are abilities of the plugin BurPath. Their files are moved to `backups/`. New enchantments should not copy a BurPath ability.
- An item can only have one Supreme enchantment, because they are the strongest ones. Vanilla enchantments such as
  Mending do not count, so that they still work together with everything.
- Books are told apart by custom model data, because it works in every supported version and changes nothing for
  players without the resource pack.
- The five rarities are fixed, and so are the places where each is found. Which vanilla enchantment has which rarity
  is a setting.
- They are not registered as vanilla enchantments, which would need a server restart for every change.
