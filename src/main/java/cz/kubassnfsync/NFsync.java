package cz.kubassnfsync;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public final class NFsync extends JavaPlugin {

    private MySQLManager mysqlManager;
    private PlayerInventoryListener inventoryListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        String host = getConfig().getString("mysql.host");
        int port = getConfig().getInt("mysql.port");
        String database = getConfig().getString("mysql.database");
        String user = getConfig().getString("mysql.user");
        String password = getConfig().getString("mysql.password");

        mysqlManager = new MySQLManager(host, port, database, user, password, getLogger());

        new BukkitRunnable() {
            int attempts = 0;
            final int maxAttempts = 3;

            @Override
            public void run() {
                attempts++;
                if (mysqlManager.connect()) {
                    this.cancel();
                    getLogger().info("MySQL připojeno úspěšně!");

                    for (Player player : getServer().getOnlinePlayers()) {
                        getServer().getScheduler().runTaskLater(NFsync.this, () -> {
                            mysqlManager.loadInventory(player.getUniqueId(), player);
                            player.updateInventory();
                        }, 20L);
                    }
                } else if (attempts >= maxAttempts) {
                    this.cancel();
                    getLogger().severe("Nepodařilo se připojit k MySQL po " + maxAttempts + " pokusech!");
                } else {
                    getLogger().warning("Pokus " + attempts + "/" + maxAttempts + " o připojení k MySQL selhal, zkouším znovu za 5 sekund...");
                }
            }
        }.runTaskTimer(this, 0L, 100L);


        inventoryListener = new PlayerInventoryListener(this, mysqlManager);
        getServer().getPluginManager().registerEvents(inventoryListener, this);

        getLogger().info("NFsync plugin úspěšně načten!");
    }

    @Override
    public void onDisable() {
        getLogger().info("Ukládám inventáře všech online hráčů...");

        for (Player player : getServer().getOnlinePlayers()) {
            try {
                boolean success = mysqlManager.saveInventory(
                        player.getUniqueId(),
                        player.getInventory(),
                        player.getEnderChest(),
                        player.getLevel(),
                        player.getExp()
                );
                if (success) {
                    getLogger().info("Inventář uložen pro: " + player.getName());
                } else {
                    getLogger().warning("Nepodařilo se uložit inventář pro: " + player.getName());
                }
            } catch (Exception e) {
                getLogger().severe("Chyba při ukládání inventáře pro " + player.getName() + ": " + e.getMessage());
            }
        }

        if (mysqlManager != null) {
            mysqlManager.disconnect();
        }

        getLogger().info("NFsync plugin úspěšně ukončen!");
    }

    public MySQLManager getMySQLManager() {
        return mysqlManager;
    }
}