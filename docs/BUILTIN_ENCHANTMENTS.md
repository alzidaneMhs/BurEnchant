# Built-in enchantments

All 40 are plain YAML files, copied to `plugins/BurEnchant/enchantments/builtin/` on first start. Edit
the numbers there and run `/be reload`, or turn one off with `/be disable <id>`. A deleted file is
created again.

Values were chosen on paper and **have not been balanced in play yet**. "x + y/level" means x at
level 1 and y more for each further level. All of them can be found in chests, bought from librarians and
come from the enchanting table; see [configuration](CONFIGURATION.md) to change that.

## Combat

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `inferno` | Chance to set enemies on fire. | SWORDS, AXES | 5 | `player_attack` | 15 + 5/level | 60 | frostbite |
| `lifesteal` | Heal by a part of the damage you deal. | SWORDS | 3 | `player_attack` | 100 | 20 | berserker |
| `thunderstrike` | Chance to call lightning on your enemy. | SWORDS, AXES | 3 | `player_attack` | 8 + 4/level | 100 | chain_lightning |
| `frostbite` | Chance to slow and freeze enemies. | SWORDS | 3 | `player_attack` | 20 + 5/level | 60 | inferno |
| `berserker` | Deal more damage while badly hurt. | SWORDS, AXES | 3 | `player_attack` | 100 | none | lifesteal |
| `soul_reaper` | Killing mobs collects souls and heals you. | SWORDS | 3 | `entity_kill` | 100 | none | none |
| `venomous` | Chance to poison enemies. | SWORDS | 3 | `player_attack` | 15 + 5/level | 80 | none |
| `executioner` | Deal more damage to weakened enemies. | SWORDS, AXES | 5 | `player_attack` | 100 | none | none |

## Defense

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `guardian` | Chance to take less damage. Every armor piece counts. | ARMOR | 4 | `player_damaged` | 4 + 2/level | none | none |
| `reflect` | Chance to return a part of the damage. | ARMOR | 3 | `player_damaged` | 10 + 5/level | 20 | none |
| `regeneration` | Regenerate health while wounded. | CHESTPLATES | 2 | `passive_tick` | 100 | 400 - 100/level | none |
| `last_stand` | Gain resistance and absorption when nearly dead. | CHESTPLATES | 3 | `player_damaged` | 100 | 1200 | phoenix |
| `phoenix` | Survive a deadly hit. Needs a long rest afterwards. | CHESTPLATES | 1 | `fatal_damage` | 100 | 36000 | last_stand |
| `iron_will` | Chance to resist harmful effects. | ARMOR | 3 | `harmful_effect` | 5 + 5/level | none | none |

## Mining

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `vein_miner` | Break a whole ore vein at once. | PICKAXES | 3 | `block_break` | 100 | none | explosive |
| `auto_smelt` | Smelt raw ores as you mine them. | PICKAXES | 1 | `block_drops` | 100 | none | none |
| `telekinesis` | Drops go straight into your inventory. | TOOLS | 1 | `block_drops` | 100 | none | none |
| `excavator` | Dig the earth around the block as well. | SHOVELS | 1 | `block_break` | 100 | none | none |
| `prospector` | Chance for double ore drops. | PICKAXES | 3 | `block_drops` | 5 + 5/level | none | none |
| `explosive` | Chance to break the stone around the block. | PICKAXES | 3 | `block_break` | 10 + 10/level | 20 | vein_miner |

## Farming

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `harvester` | Harvest the grown crops around as well. | HOES | 3 | `block_break` | 100 | none | none |
| `replant` | Harvested crops are planted again. | HOES | 1 | `block_drops` | 100 | none | none |
| `green_thumb` | Chance for double crop drops. | HOES | 3 | `block_drops` | 10 + 10/level | none | bountiful |
| `bountiful` | Small chance for triple crop drops. | HOES | 3 | `block_drops` | 4 + 4/level | none | green_thumb |

## Movement

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `swift` | Walk faster. | BOOTS | 2 | `passive_tick` | 100 | none | none |
| `wind_walker` | Start sprinting with a burst of speed. | BOOTS | 3 | `player_sprint` | 100 | 300 | none |
| `leaping` | Jump higher. | BOOTS | 2 | `passive_tick` | 100 | none | none |
| `featherfall` | Take less fall damage. | BOOTS | 4 | `player_fall` | 100 | none | none |

## Utility

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `experience_hunter` | Chance for extra experience from ores. | TOOLS | 3 | `block_break` | 50 | none | none |
| `magnetism` | Pull nearby items to you while holding the tool. | TOOLS | 3 | `passive_tick` | 100 | none | none |
| `durability_master` | Chance to lose no durability. | TOOLS, ARMOR | 3 | `item_durability_change` | 10 + 10/level | none | none |
| `night_vision` | See in the dark. | HELMETS | 1 | `passive_tick` | 100 | none | none |
| `aquatic` | Breathe under water. | HELMETS | 1 | `passive_tick` | 100 | none | none |
| `scavenger` | Chance for double mob loot. Equipment is never doubled. | WEAPONS | 3 | `entity_kill` | 5 + 5/level | none | none |

## Special

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `soulbound` | Keep this item when you die. | ALL_DAMAGEABLE_ITEMS | 1 | `item_death_drop` | 100 | none | none |
| `reaper` | Killing grants strength for a moment. | SWORDS | 2 | `entity_kill` | 100 | 400 | none |
| `chain_lightning` | Chance for lightning to jump to nearby monsters. | SWORDS | 3 | `player_attack` | 10 + 5/level | 100 | thunderstrike |
| `arcane_surge` | Critical hits may fill you with power. | WEAPONS | 3 | `critical_hit` | 10 + 5/level | 400 | none |
| `void_walker` | Sneak in the air to blink forward. | BOOTS | 3 | `player_sneak` | 100 | 200 - 40/level | none |
| `treasure_hunter` | Tiny chance to find a treasure while mining stone. | PICKAXES, SHOVELS | 3 | `block_drops` | 0.5 + 0.5/level | none | none |

## Exploit limits

- Vein Miner, Excavator, Explosive and Harvester break blocks as the player: protection plugins can stop
  every single block, the tool wears normally, and the number of blocks is capped. They cannot start each other.
- Extra drops never apply to a block that drops itself, to unstackable items or to killed players.
  Prospector only works on ores, Green Thumb and Bountiful only on fully grown crops.
- Chain Lightning only hits monsters. Void Walker never passes through walls.
- Phoenix does nothing against the void or `/kill`, and leaves the hit to a totem if you hold one.
