# Implementation status

All parts of version 1 are written. `./gradlew build` passes with 231 automated tests, and the sources
compile against the Paper 1.21, 1.21.4, 1.21.11 and 26.4.1 APIs. **The plugin has never run on a real
server.** The tests use MockBukkit, which only imitates one.

| Part | State | Tested automatically |
|---|---|---|
| Configuration, messages, reload | Done | Yes |
| Definitions, validation, YAML round trip | Done | Yes, including all 57 included files |
| Engine: order, chance, cooldown, conditions, chains | Done | Yes |
| Items, books, merging, drag-and-drop | Done | Yes |
| Anvil | Done | Only the merging rules, not the anvil itself |
| Commands and permissions | Done | Yes |
| Menus and editor | Done | Main paths: browse, create, validate, save, drafts, permissions, item theft |
| Included enchantments | Done | All load; behavior tested for 30 |
| Chest loot, librarians, enchanting table | Done | Yes, with imitated events |
| Rarity rules for vanilla enchantments | Done | Yes, with imitated events; vault loot not at all |
| Resource pack | Done | That every number has its picture and who sees it. How it looks was only checked in drawn previews, not in the game |
| API | Done | Yes |

Behavior is tested for Inferno, Executioner, Featherfall, Blast Shot, Swift, Durability Master, Vein Miner,
Auto Smelt, Telekinesis, Boss Slayer, Plaguebringer, Final Cataclysm, Chrono Shift, the fifteen fishing and magic enchantments, and partly for Replant (only that it ignores other blocks) and Frostbite (only its conflict).

## To check on a real server

1. Start and stop on Paper and Purpur, 1.21.x and 26.x, without errors in the log.
2. Combine a book and a sword in an anvil; check the price and that the book is used up once.
3. Try every included enchantment, first the ones without a behavior test.
4. Mine and harvest inside a protected region with the protection plugin you use.
5. Fight groups of monsters with Plaguebringer and Final Cataclysm; replant grown crops; use Reflect and Chain Lightning between two players.
6. Fish with every fishing enchantment: extra catches must fly to you, and Harpoon must pull. Use Arcane Bolt and
   Meteor on monsters and on a wall.
7. Open the menus and look at texts, colors and icons.
8. Open unopened chests, let villagers become librarians and use the enchanting table. With `chance: 100` in
   `config.yml` it takes one try each.
9. Check `/be rarities`. Put bows into the enchanting table: Infinity must never be offered or given, and you must
   get what the offer showed. Open trial vaults and look for Mending.
10. Load the resource pack in 1.21.1, 1.21.4 and the newest version: books, menu backgrounds, titles and buttons, with
    and without the permission `burenchant.admin`, and at several GUI scales.
11. Give a zombie a stack of items and a donkey a full chest, then kill both with Scavenger: nothing may be doubled.
12. Watch the tick time with many players wearing passive enchantments.

## Known limitations

- The grindstone does not remove these enchantments. Use `/be remove`.
- The text on existing items is not updated when a definition is renamed; it changes the next time the item is enchanted.
- Arrows and tridents use the item that shot them. Other projectiles use the item held when they hit.
- The editor shows nested condition groups but cannot edit inside them. They are kept when saving.
- Descriptions of triggers, conditions and effects are English only. All other texts are in `messages.yml`.
- MiniMessage mistakes in texts are not reported; the faulty tag is shown as text.
- Files are read and written on the main thread, only at startup, on reload and when an administrator changes something.
- Drafts are lost when the server stops.

See [decisions](DECISIONS.md) for what was left out of the specification on purpose.
