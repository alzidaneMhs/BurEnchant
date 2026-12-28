# Implementation status

All parts of version 1 are written. `./gradlew build` passes with 164 automated tests, and the sources
compile against the Paper 1.21, 1.21.4, 1.21.11 and 26.4.1 APIs. **The plugin has never run on a real
server.** The tests use MockBukkit, which only imitates one.

| Part | State | Tested automatically |
|---|---|---|
| Configuration, messages, reload | Done | Yes |
| Definitions, validation, YAML round trip | Done | Yes, including all 40 included files |
| Engine: order, chance, cooldown, conditions, chains | Done | Yes |
| Items, books, merging, drag-and-drop | Done | Yes |
| Anvil | Done | Only the merging rules, not the anvil itself |
| Commands and permissions | Done | Yes |
| Menus and editor | Done | Main paths: browse, create, validate, save, drafts, permissions, item theft |
| Included enchantments | Done | All load; behavior tested for 11 |
| Chest loot, librarians, enchanting table | Done | Yes, with imitated events |
| API | Done | Yes |

Behavior is tested for Inferno, Executioner, Featherfall, Phoenix, Swift, Durability Master, Vein Miner,
Auto Smelt and Telekinesis, and partly for Replant (only that it ignores other blocks) and Frostbite (only its conflict).

## To check on a real server

1. Start and stop on Paper and Purpur, 1.21.x and 26.x, without errors in the log.
2. Combine a book and a sword in an anvil; check the price and that the book is used up once.
3. Try every included enchantment, first the ones without a behavior test.
4. Mine and harvest inside a protected region with the protection plugin you use.
5. Die with a Soulbound item; replant grown crops; use Reflect and Chain Lightning between two players.
6. Open the menus and look at texts, colors and icons.
7. Open unopened chests, let villagers become librarians and use the enchanting table. With `chance: 100` in
   `config.yml` it takes one try each.
8. Watch the tick time with many players wearing passive enchantments.

## Known limitations

- The grindstone does not remove these enchantments. Use `/be remove`.
- The text on existing items is not updated when a definition is renamed; it changes the next time the item is enchanted.
- `projectile_hit` uses the item held when the projectile hits, not when it was shot.
- The editor shows nested condition groups but cannot edit inside them. They are kept when saving.
- Descriptions of triggers, conditions and effects are English only. All other texts are in `messages.yml`.
- MiniMessage mistakes in texts are not reported; the faulty tag is shown as text.
- Files are read and written on the main thread, only at startup, on reload and when an administrator changes something.
- Drafts are lost when the server stops.

See [decisions](DECISIONS.md) for what was left out of the specification on purpose.
