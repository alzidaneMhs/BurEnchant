# BurEnchant

Enchantment library and custom enchantment framework for Paper and Purpur servers.

> **Status: complete first version, not yet run on a real server.** It is covered by automated tests on
> a simulated server only. Try it on a test server before using it anywhere important. See
> [implementation status](docs/IMPLEMENTATION_STATUS.md).

- 57 included enchantments, all of them editable YAML files.
- Five rarities. An optional resource pack gives each one its own animated book, and the menus their own look.
- Create your own in a menu or in YAML, from triggers, conditions and effects.
- Books, anvil and drag-and-drop application.
- Found in chests, sold by librarians and given by the enchanting table. Each can be switched on or off.
- Works on its own. With BurCore, other plugins know which enchantments take part in a hit.
- Safe reload: a mistake in any file changes nothing and is reported with its location.

## Quick start

1. Put the JAR into `plugins/` and start the server.
2. `/be` opens the menu.
3. `/be give <player> inferno 3` gives a book. Combine it with a sword in an anvil, or click it onto the sword.
4. `/be create` starts the editor.
5. For the animated books and menus, see [resource pack](docs/CONFIGURATION.md#resource-pack).

## Requirements

- Paper or Purpur. The target range is 1.21 to 26.4.1; see [compatibility](docs/COMPATIBILITY.md)
  for what has actually been tested.
- Java 21 for 1.21.x servers, Java 25 for 26.x servers.

## Build

Building needs JDK 25, because the compatibility check reads the 26.x API.

```
./gradlew build
```

The plugin is written to `build/libs/BurEnchant-<version>.jar`, the resource pack next to it. `build` also runs the unit tests and
compiles the sources against newer Paper APIs.

If Gradle stops with `Unable to establish loopback connection` on Windows, Java cannot create its
internal socket in the temp folder. Point it at another writable folder for that terminal (PowerShell):

```
$env:JAVA_TOOL_OPTIONS = '-Djdk.net.unixdomain.tmpdir=C:\Users\Public'
```

## Documentation

- [Configuration](docs/CONFIGURATION.md)
- [Commands and permissions](docs/COMMANDS_AND_PERMISSIONS.md)
- [Compatibility](docs/COMPATIBILITY.md)
- [Built-in enchantments](docs/BUILTIN_ENCHANTMENTS.md)
- [Developer API](docs/DEVELOPER_API.md)
- [Decisions](docs/DECISIONS.md)
- [Implementation status](docs/IMPLEMENTATION_STATUS.md)

## License

[MIT](LICENSE)
