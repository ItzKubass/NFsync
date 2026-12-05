package cz.kubassnfsync;

import org.bstats.bukkit.Metrics;
import org.bstats.charts.SingleLineChart;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

public final class NFsync extends JavaPlugin {

    private MySQLManager mysqlManager;
    private PlayerInventoryListener inventoryListener;
    private BukkitTask autoSaveTask;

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
                    getLogger().info("MySQL pripojeno uspesne!");

                    for (Player player : getServer().getOnlinePlayers()) {
                        getServer().getScheduler().runTaskLater(NFsync.this, () -> {
                            mysqlManager.loadInventory(player.getUniqueId(), player);
                            player.updateInventory();
                        }, 20L);
                    }
                } else if (attempts >= maxAttempts) {
                    this.cancel();
                    getLogger().severe("Nepodarilo se pripojit k MySQL po " + maxAttempts + " pokusech!");
                } else {
                    getLogger().warning("Pokus " + attempts + "/" + maxAttempts + " o pripojeni k MySQL selhal, zkousim znovu za 5 sekund...");
                }
            }
        }.runTaskTimer(this, 0L, 100L);

        inventoryListener = new PlayerInventoryListener(this, mysqlManager);
        getServer().getPluginManager().registerEvents(inventoryListener, this);

        NFsyncCommand commandHandler = new NFsyncCommand(this, inventoryListener);
        getCommand("nfsync").setExecutor(commandHandler);
        getCommand("nfsync").setTabCompleter(commandHandler);

        Metrics metrics = new Metrics(this, 34999);
        metrics.addCustomChart(new SingleLineChart("totalSaved", () -> mysqlManager.getTotalSavedPlayers()));

        startAutoSaveTask();

        getLogger().info("NFsync plugin uspesne nacten!");
    }

    @Override
    public void onDisable() {
        if (autoSaveTask != null && !autoSaveTask.isCancelled()) {
            autoSaveTask.cancel();
        }

        getLogger().info("Ukladam inventor vsech online hracu...");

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
                    getLogger().info("Inventar ulozen pro: " + player.getName());
                } else {
                    getLogger().warning("Nepodarilo se ulozit inventar pro: " + player.getName());
                }
            } catch (Exception e) {
                getLogger().severe("Chyba pri ukladani inventare pro " + player.getName() + ": " + e.getMessage());
            }
        }

        if (mysqlManager != null) {
            mysqlManager.disconnect();
        }

        getLogger().info("NFsync plugin uspesne ukoncen!");
    }

    public void startAutoSaveTask() {
        if (autoSaveTask != null && !autoSaveTask.isCancelled()) {
            autoSaveTask.cancel();
        }

        int interval = getConfig().getInt("auto-save-interval", 6000);
        if (interval > 0) {
            autoSaveTask = getServer().getScheduler().runTaskTimer(this, () -> {
                for (Player player : getServer().getOnlinePlayers()) {
                    inventoryListener.savePlayerInventoryAsync(player, "auto-save");
                }
            }, interval, interval);
            getLogger().info("Auto-Save zapnut: kazdych " + (interval / 20) + " sekund.");
        } else {
            getLogger().info("Auto-Save je vypnut.");
        }
    }

    public MySQLManager getMySQLManager() {
        return mysqlManager;
    }

    public PlayerInventoryListener getInventoryListener() {
        return inventoryListener;
    }
}