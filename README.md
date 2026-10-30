# NFsync

Minecraft plugin for synchronizing player inventories, ender chests, and XP across servers using MySQL.

## Features

* Main inventory synchronization via MySQL
* Ender chest synchronization
* XP synchronization (level + progress)
* Automatic saving on disconnect, kick, or server shutdown
* Safe loading on join (thread-safe and race-condition safe)
* Auto-Save feature (saves all online players every 5 minutes by default)
* Admin commands with Tab completion
* bStats integration

## Requirements

* **Minecraft server:** Spigot/Paper 1.21+
* **Java:** 21+
* **MySQL:** 5.7+ / MariaDB 10.3+

## Installation

1. Download the latest release from [Releases](https://github.com/ItzKubass/NFsync/releases).
2. Place `NFsync.jar` into the `plugins/` directory.
3. Start the server (this generates `config.yml`).
4. Fill in your MySQL credentials in `plugins/NFsync/config.yml`.
5. Restart the server.

## Configuration

```yaml
mysql:
  host: localhost
  port: 3306
  database: minecraft
  user: root
  password: "changeme"

auto-save-interval: 6000
```

`auto-save-interval` is the interval in ticks (20 ticks = 1 second). 6000 equals 5 minutes. Set to 0 to disable Auto-Save.

## Commands

| Command | Description |
| --- | --- |
| `/nfsync reload` | Reloads the configuration file and restarts the Auto-Save timer. |
| `/nfsync save <player>` | Manually saves the inventory of the specified player. |
| `/nfsync load <player>` | Forces the plugin to reload the player's inventory from the database. |

All commands require the `nfsync.admin` permission (default: OP) and support Tab completion.

## Database Structure

The plugin creates the database table automatically:

| Column | Type | Description |
| --- | --- | --- |
| `uuid` | VARCHAR(36) | Player UUID (PK) |
| `inventory` | LONGTEXT | Serialized inventory |
| `enderchest` | LONGTEXT | Serialized ender chest |
| `xp_level` | INT | XP level |
| `xp_progress` | FLOAT | XP progress (0.0–1.0) |
| `last_updated` | TIMESTAMP | Last update timestamp |

## Building from Source

```bash
git clone https://github.com/ItzKubass/NFsync.git
cd NFsync
mvn clean package
```

The resulting JAR file will be located at `target/NFsync-1.1.0.jar`.

## License

This project is licensed under the MIT License.

## Author

Kubass1 — [kubass.cz](https://kubass.cz)

## Contributing

Pull requests are welcome! For major changes, please open an issue first.