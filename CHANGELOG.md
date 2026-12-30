# Changelog

## 0.1.0 (unreleased)

- Enchantment engine with triggers, conditions, effects, chance, cooldowns and level scaling.
- 57 included enchantments, among them five for fishing and ten for magic.
- Custom enchantments through YAML or the in-game editor, with import, export and backups.
- Enchanted books, anvil and drag-and-drop application.
- Books in chest loot and librarian trades, and enchantments from the enchanting table, with switches for each.
- Rarities Common, Rare, Epic, Saint and Supreme decide where an enchantment is found, also for the enchantments
  of the game itself. Saint is only in chests and sold by librarians, Supreme only sold by librarians.
- An item can only have one Supreme enchantment.
- Resource pack with an animated book for each rarity and menus with pictures.
- Filter by where an enchantment is found, and a badge for enchantments that were added recently.
- Menus for players and administrators, and the `/burenchant` (`/be`) commands.
- Validation with exact locations and all-or-nothing reload.
- Connects to BurCore, if it is installed, and tells it which enchantments are on the weapon of a hit.
- API for other plugins, used by the weapon plugin Akashic.
