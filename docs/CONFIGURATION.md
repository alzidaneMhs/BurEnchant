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
