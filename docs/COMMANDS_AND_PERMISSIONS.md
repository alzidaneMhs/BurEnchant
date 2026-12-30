# Commands and permissions

Root command: `/burenchant`, alias `/be`. Without arguments, players get the menu and the console the help.
The namespace `burenchant:` may be left out of an ID, so `inferno` means `burenchant:inferno`.

| Command | Permission | Meaning |
|---|---|---|
| `/be help` | `burenchant.use` | List the commands you may use |
| `/be menu` | `burenchant.use` | Open the main menu |
| `/be list [page]` | `burenchant.use` | List the enchantments |
| `/be info <id>` | `burenchant.use` | Show details (a menu for players, text for the console) |
| `/be rarities` | `burenchant.use` | Show where each rarity is found, and the rarity of vanilla enchantments |
| `/be give <player> <id> [level]` | `burenchant.give` | Give an enchanted book |
| `/be apply <id> [level]` | `burenchant.give` | Enchant the held item |
| `/be remove <id>` | `burenchant.give` | Remove an enchantment from the held item |
| `/be create` | `burenchant.create` | Create an enchantment in the editor |
| `/be editor [id]` | `burenchant.edit` | Edit a custom enchantment, or continue your draft |
| `/be enable <id>`, `/be disable <id>` | `burenchant.edit` | Turn an enchantment on or off |
| `/be delete <id> confirm` | `burenchant.delete` | Delete a custom enchantment; a copy stays in `backups/` |
| `/be validate` | `burenchant.reload` | Check all files without loading them |
| `/be reload` | `burenchant.reload` | Reload settings, messages and enchantments |
| `/be export <id>` | `burenchant.export` | Write an enchantment to `exports/` |
| `/be import <file> [replace]` | `burenchant.import` | Load a file from `imports/` |
| `/be debug` | `burenchant.debug` | Show activation decisions in chat |

`burenchant.use` is granted to everyone, all others to operators. `burenchant.admin` opens the
administration menu, shows disabled enchantments and includes every other permission.
