# SimpleHomes

SimpleHomes is a server-side Fabric and NeoForge mod for Minecraft 26.3 that adds named, persistent homes with explicit per-home sharing.

## Features

- **Named homes**: persistent, case-insensitive names of 1-32 letters, numbers, underscores or hyphens (`revoke` is reserved by `/sharehome revoke`)
- **Per-home sharing**: share one home with chosen players, and sharing one home exposes none of your others
- **Home limit**: configurable per player, and updating an existing home still works at the limit
- **Safe teleports**: `/home` keeps you where you are and says why if blocks fill the spot so you could not crawl there, or it is in lava or over the void. Run the same command again within 30 seconds to go there anyway
- **Unloaded chunks**: a home in a chunk nobody has loaded still works, you are told it is loading and arrive a moment later
- **Messages**: [BrainageLib](https://github.com/brainage04/BrainageLib#commands)'s style, a grey `[SimpleHomes]` prefix with a green body for success and a red body for errors, UI click sound on `/sethome`, `/home`, `/sharehome` and `/homeof`
- **BrainageLib integration**: listed in [BrainageLib's `/brainagelib` help](https://github.com/brainage04/BrainageLib#commands) and the first-join notice, and a command only a player can use gets its "This command can only be used by players!" message from the console

## Requirements

- Minecraft 26.3
- Java 25+
- Fabric Loader 0.19.5+ w/ [Fabric API](https://modrinth.com/mod/fabric-api) or NeoForge 26.3.0.99+
- [BrainageLib](https://github.com/brainage04/BrainageLib) 3.2.0+ and below 4.0.0 ([download the latest release](https://github.com/brainage04/BrainageLib/releases/latest))

## Commands

- `/sethome <name>` - creates a home at your current dimension, position, yaw and pitch, or updates the home with that name
- `/home <name>` - teleports you to one of your homes
- `/sharehome <name> <players>` - grants the selected online players access to one of your homes
- `/sharehome revoke <name> <players>` - revokes that access, also from players who are offline, and suggests the players who have access. After `/sharehome revoke ` the completion lists your home names
- `/homeof <player> <name>` - teleports to that player's home when they have shared it with you, also while they are offline, with the same checks as `/home`
- `/simplehomes`, `/simplehomes help` - lists these commands and your home limit
- `/simplehomes config [status]` - shows every setting (operators, level 2 or higher)
- `/simplehomes config maximum_homes [status|<count>]` - shows or changes the home limit and saves the change (operators, level 2 or higher)
- `/simplehomes config reload` - re-reads `config/simplehomes.json` (operators, level 2 or higher)

In single-player, you can use the `config` commands in your own world with cheats off. Command blocks and functions cannot use them.

`/homeof` and `/sharehome revoke` look a typed name up only in the server's name cache (`usercache.json`), never through Mojang. The cache holds the players the server has seen recently and saves at most 1000 of them, so a player who has dropped out of it cannot be named until they join again. Operators can still pick online players with selectors such as `@p`. When two cached players have the same name, `/homeof` with that name refuses with "Select exactly one home owner." if both shared a home of that name with you, and `/sharehome revoke` with that name revokes both.

## Config

`config/simplehomes.json` is created on the first launch and applies to every world. `/simplehomes config reload` applies hand edits. A file that cannot be read is kept, the server starts with the default, and the log says why:

```json
{
  "maximum_homes": 10
}
```

- **maximum_homes**: homes per player, a whole number from 1 to 2147483647

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - BrainageLib setup for local builds and GameTests
