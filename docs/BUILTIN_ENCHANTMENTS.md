# Built-in enchantments

All 57 are plain YAML files, copied to `plugins/BurEnchant/enchantments/builtin/` on first start. Edit
the numbers there and run `/be reload`, or turn one off with `/be disable <id>`. A deleted file is
created again.

Values were chosen on paper and **have not been balanced in play yet**. "x + y/level" means x at
level 1 and y more for each further level. Where they
are found depends on the rarity; see [configuration](CONFIGURATION.md) to change that.

| Rarity | Found in | Enchantments |
|---|---|---|
| `COMMON` | chests, librarians, enchanting table | `aquatic`, `experience_hunter`, `featherfall`, `green_thumb`, `grilled_catch`, `harpoon`, `leaping`, `night_vision`, `quick_bite`, `replant` |
| `RARE` | chests, librarians, enchanting table | `auto_smelt`, `durability_master`, `frostbite`, `guardian`, `harvester`, `iron_will`, `magnetism`, `swift`, `telekinesis`, `venomous` |
| `EPIC` | chests, librarians, enchanting table | `berserker`, `bountiful`, `double_catch`, `excavator`, `executioner`, `gravity_shot`, `gravity_well`, `hex`, `inferno`, `lifesteal`, `prospector`, `reflect`, `regeneration`, `scavenger`, `soul_reaper`, `spell_ward`, `sunken_treasure`, `treasure_hunter`, `weightless`, `wind_walker` |
| `SAINT` | chests, librarians | `arcane_bolt`, `arcane_surge`, `chrono_shift`, `explosive`, `last_stand`, `life_drain`, `mana_shield`, `reaper`, `thunderstrike`, `vein_miner` |
| `SUPREME` | librarians | `arcane_mending`, `blast_shot`, `boss_slayer`, `chain_lightning`, `final_cataclysm`, `meteor`, `plaguebringer` |

An item can only have **one** Supreme enchantment, also a book. Mending is Supreme when it comes to where it is found,
but does not count here.

## Combat

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `inferno` | Chance to set enemies on fire. | SWORDS, AXES | 5 | `player_attack` | 15 + 5/level | 60 | frostbite |
| `lifesteal` | Heal by a part of the damage you deal. | SWORDS | 3 | `player_attack` | 100 | 20 | berserker, life_drain |
| `thunderstrike` | Chance to call lightning on your enemy. | SWORDS, AXES | 3 | `player_attack` | 8 + 4/level | 100 | chain_lightning |
| `frostbite` | Chance to slow and freeze enemies. | SWORDS | 3 | `player_attack` | 20 + 5/level | 60 | inferno |
| `berserker` | Deal more damage while badly hurt. | SWORDS, AXES | 3 | `player_attack` | 100 | none | lifesteal |
| `soul_reaper` | Killing mobs collects souls and heals you. | SWORDS | 3 | `entity_kill` | 100 | none | none |
| `venomous` | Chance to poison enemies. | SWORDS | 3 | `player_attack` | 15 + 5/level | 80 | hex |
| `executioner` | Deal more damage to weakened enemies. | SWORDS, AXES | 5 | `player_attack` | 100 | none | none |
| `blast_shot` | Your shots explode and hurt every monster around the target. | BOWS, CROSSBOWS | 3 | `projectile_hit` | 100 | 40 | gravity_shot |
| `plaguebringer` | Your hits corrupt enemies. Corruption hurts them every second and spreads to others nearby. | SWORDS | 1 | `player_attack` | 100 | none | none |
| `final_cataclysm` | Deal 100 damage to charge it. Your next hit releases a wave that executes weakened enemies. | SWORDS | 1 | `player_attack` | 100 | none | none |

## Defense

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `guardian` | Chance to take less damage. Every armor piece counts. | ARMOR | 4 | `player_damaged` | 4 + 2/level | none | none |
| `reflect` | Chance to return a part of the damage. | ARMOR | 3 | `player_damaged` | 10 + 5/level | 20 | none |
| `regeneration` | Regenerate health while wounded. | CHESTPLATES | 2 | `passive_tick` | 100 | 400 - 100/level | none |
| `last_stand` | Gain resistance and absorption when nearly dead. | CHESTPLATES | 3 | `player_damaged` | 100 | 1200 | none |
| `iron_will` | Chance to resist harmful effects. | ARMOR | 3 | `harmful_effect` | 5 + 5/level | none | spell_ward |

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

## Fishing

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `quick_bite` | Fish bite sooner. | FISHING_RODS | 3 | `fishing_cast` | 100 | none | none |
| `double_catch` | Chance to catch two fish at once. | FISHING_RODS | 3 | `fish_caught` | 10 + 10/level | none | none |
| `grilled_catch` | Cod and salmon come out of the water cooked. | FISHING_RODS | 1 | `fish_caught` | 100 | none | none |
| `sunken_treasure` | Small chance to pull up a nautilus shell as well. | FISHING_RODS | 3 | `fish_caught` | 2 + 2/level | none | none |
| `harpoon` | Reeling in a mob hurts it and pulls it to you. | FISHING_RODS | 3 | `entity_reeled` | 100 | 20 | none |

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

## Magic

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `arcane_bolt` | Sneak and right-click to shoot a bolt at monsters. | SWORDS | 3 | `player_interact` | 100 | 100 - 20/level | none |
| `weightless` | Sneak in the air to float down slowly. | LEGGINGS | 3 | `player_sneak` | 100 | 300 - 60/level | none |
| `mana_shield` | Your experience absorbs a part of the damage. | CHESTPLATES | 3 | `player_damaged` | 100 | none | none |
| `gravity_shot` | Chance to lift the mob you shoot into the air. | BOWS, CROSSBOWS | 3 | `projectile_hit` | 15 + 5/level | 60 | blast_shot |
| `hex` | Chance to curse enemies with weakness and wither. | SWORDS, AXES | 3 | `player_attack` | 10 + 5/level | 100 | venomous |
| `meteor` | Sneak and right-click to drop a meteor on monsters. | AXES | 3 | `player_interact` | 100 | 200 - 20/level | none |
| `life_drain` | Chance to drain life from the monsters around your target. | SWORDS | 3 | `player_attack` | 10 + 5/level | 160 | lifesteal |
| `gravity_well` | Sneak to pull the monsters around towards you. | CHESTPLATES | 3 | `player_sneak` | 100 | 200 - 40/level | none |
| `arcane_mending` | The item slowly repairs itself while worn or held. | ALL_DAMAGEABLE_ITEMS | 3 | `passive_tick` | 100 | 300 - 60/level | none |
| `spell_ward` | Chance to turn a harmful effect into regeneration. | HELMETS | 3 | `harmful_effect` | 10 + 5/level | 100 | iron_will |

## Special

| ID | Description | Items | Max level | Trigger | Chance % | Cooldown (ticks) | Conflicts |
|---|---|---|---|---|---|---|---|
| `chrono_shift` | Killing an enemy makes you much faster for a moment. | SWORDS, AXES, TRIDENTS, MACE | 3 | `entity_kill` | 100 | none | none |
| `reaper` | Killing grants strength for a moment. | SWORDS | 2 | `entity_kill` | 100 | 400 | none |
| `chain_lightning` | Chance for lightning to jump to nearby monsters. | SWORDS | 3 | `player_attack` | 10 + 5/level | 100 | thunderstrike |
| `arcane_surge` | Critical hits may fill you with power. | WEAPONS | 3 | `critical_hit` | 10 + 5/level | 400 | none |
| `boss_slayer` | Deal much more damage to bosses. | SWORDS, AXES, TRIDENTS, MACE | 3 | `player_attack` | 100 | none | none |
| `treasure_hunter` | Tiny chance to find a treasure while mining stone. | PICKAXES, SHOVELS | 3 | `block_drops` | 0.5 + 0.5/level | none | none |

## Exploit limits

- Vein Miner, Excavator, Explosive and Harvester break blocks as the player: protection plugins can stop
  every single block, the tool wears normally, and the number of blocks is capped. They cannot start each other.
- Extra drops never apply to a block that drops itself, to unstackable items, to killed players,
  to the content of containers or to what a mob was given or picked up.
  Prospector only works on ores, Green Thumb and Bountiful only on fully grown crops.
- Double Catch never doubles unstackable catches such as bows and enchanted books, nor the nautilus shell of
  Sunken Treasure.
- Mana Shield absorbs at most 10 damage per hit, for 3 experience points each, and needs experience level 1.
- Plaguebringer does 2 damage per second for 6 seconds, before armor. One infection reaches at most 6 more monsters
  within 4 blocks of each other and nobody twice. Hitting a corrupted enemy again only starts its time over.
- Final Cataclysm adds 20 damage to the hit and to monsters within 6 blocks. Those below 30% health die, except
  players, the Ender Dragon, the Wither, Wardens and Elder Guardians. The charge is kept when you leave the server.
- Players are only hurt by either of them if you hit them yourself.
- Chain Lightning, Blast Shot, Arcane Bolt, Meteor, Life Drain and Gravity Well only affect
  monsters. Meteor breaks no blocks.
