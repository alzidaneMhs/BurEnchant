# Configuration

Files are created in `plugins/BurEnchant/` on first start and must be saved as UTF-8.
Apply changes with `/be reload`.

## config.yml

| Key | Type | Default | Meaning |
|---|---|---|---|
| `config-version` | whole number | `1` | Format version. Required. Do not change it by hand. |
| `debug` | true/false | `false` | Writes every activation decision to the server log. `/be debug` shows them in chat instead. |
| `application.anvil` | true/false | `true` | Combine an item with a book, or two equal items, in an anvil. |
| `application.drag-and-drop` | true/false | `true` | Click a book onto an item in the inventory. |
| `application.cost-per-level` | whole number | `3` | Experience levels per level of the resulting enchantment. |
| `passive-interval-seconds` | whole number | `2` | How often worn items are checked for passive enchantments. |
| `new-days` | 0 to 365 | `7` | How many days an added enchantment is marked as new in the menu and `/be list`. `first-seen.yml` stores when each one appeared; what was there on the first start is not new. |

### Finding enchantments in the world

| Key below `obtaining` | Type | Default | Meaning |
|---|---|---|---|
| `looting.enabled` | true/false | `true` | Books in chests that the game fills. |
| `looting.chance` | percent | `8` | Chance for each chest. |
| `looting.chances` | list of table: percent | see file | Other chances for single loot tables. `chests/village/*` covers every village chest. |
| `trading.enabled` | true/false | `true` | Librarians sell books. |
| `trading.chance` | percent | `30` | How often an enchanted book they would offer becomes one of ours. |
| `trading.min-price`, `max-price` | 1 to 64 | `8`, `64` | Emeralds for the most common and the rarest book. A normal book is needed as well. |
| `enchanting-table.enabled` | true/false | `true` | Enchanting an item or book can add one of our enchantments. |
| `enchanting-table.chance` | percent | `15` | Chance for each time something is enchanted. |
| `rarity-weights.<RARITY>` | 0 to 1000 | 40 to 1 | How often a rarity is chosen compared to the others. 0 is never. |

A single enchantment can be left out of a source in its own file, or with the three buttons in its menu
(`/be info <id>`, needs the permission to edit). A missing entry counts as `true`:

```yaml
obtaining:
  looting: true
  trading: false
  enchanting-table: true
```

An enchantment is only found where both the server and its own file allow it.

- Chests that were already opened do not change. Pots, dispensers, trial vaults and fishing give no books.
- Villagers only learn new offers when they become a librarian or reach a new level. Offers they already
  have stay visible after `trading` is switched off, but can no longer be bought.
- The enchanting table does not show our enchantment beforehand. Offers for fewer levels give lower levels.
- Files from before this version have no `obtaining` section and use the defaults above. To get the section
  with its comments, rename `config.yml`, run `/be reload` and copy your old values over.

## messages.yml

Texts use [MiniMessage](https://docs.papermc.io/adventure/minimessage/format/). Tags such as
`<usage>` or `<reason>` are placeholders filled in by the plugin.

## When something is wrong

| Problem | At startup | On `/be reload` |
|---|---|---|
| Invalid YAML, wrong type, unsupported `config-version`, not UTF-8 | Built-in defaults replace that file's values; the file is not changed | Nothing changes; the previous configuration stays active |
| Unknown key | Warning, ignored | Warning, ignored |
| Missing message | Warning, built-in text used | Warning, built-in text used |

Every problem is logged with its file and key. The sender of `/be reload` sees them as well.

At startup, a broken enchantment file is skipped and reported while the others load. On `/be reload`,
one error in any file keeps everything as it was.

## Enchantments

| Folder | Content |
|---|---|
| `enchantments/builtin/` | The included enchantments. You may edit these files; the editor in the menu does not. |
| `enchantments/custom/` | Your own, written by hand or by the editor. |
| `imports/`, `exports/` | Files for `/be import` and `/be export`. |
| `backups/` | Copies made before a file is replaced or deleted. |

The menu editor and hand-written files use the same format and the same checks. Example:

```yaml
schema-version: 1
id: myserver:storm            # lowercase, must be unique
display:
  name: "<aqua>Storm"         # MiniMessage or & codes
  description: ["<gray>Extra damage against mobs."]
settings:
  enabled: true
  max-level: 3
  rarity: EPIC
  category: COMBAT
  priority: 0                 # higher runs first
obtaining: {looting: true, trading: true, enchanting-table: false}
targets:
  groups: [SWORDS]
  materials: [MACE]
activation:
  trigger: player_attack
  chance: {base: 10, per-level: 5}      # percent
  cooldown: {duration-ticks: 60, scope: PLAYER}
  allow-trigger-chain: false
conditions:
  all:                        # or any, or not
    - type: target_is_mob
effects:
  - type: bonus_damage
    amount: {base: 2, per-level: 1.5}
conflicts: [burenchant:inferno]
```

A number can be fixed or scale with the level: `{mode, base, per-level, min, max}`. `LINEAR` (the
default) is base + per-level × (level − 1); `MULTIPLICATIVE` is base × per-level ^ (level − 1).

Cooldown scopes: `PLAYER` per player and enchantment, `ITEM` per item, `ENCHANTMENT` shared by all
players, `GLOBAL` shared by every enchantment that uses this scope.

`allow-trigger-chain` lets other enchantments' effects activate this one. It cannot be combined with
effects that break blocks.

The editor lists every trigger, condition and effect with a description and its settings, and only
offers those that work with the chosen trigger. The built-in files are examples for most of them.
