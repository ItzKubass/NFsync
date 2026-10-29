# NFsync

Minecraft plugin for synchronizing player inventories, ender chests, and XP across servers using MySQL.

## Features

- Main inventory synchronization via MySQL
- Ender chest synchronization
- XP synchronization (level + progress)
- Automatic saving on disconnect, kick, or server shutdown
- Safe loading on join (race-condition safe)

## Requirements

- **Minecraft server:** Spigot/Paper 1.21+
- **Java:** 21+
- **MySQL:** 5.7+ / MariaDB 10.3+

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
```

## Database Structure

The plugin creates the database table automatically:

| Column | Type | Description |
| :--- | :--- | :--- |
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

The resulting JAR file will be located at `target/NFsync-1.0.3.jar`.

## License

This project is licensed under the MIT License.

## Author

Kubass1 — kubass.cz

## Contributing

Pull requests are welcome! For major changes, please open an issue first.