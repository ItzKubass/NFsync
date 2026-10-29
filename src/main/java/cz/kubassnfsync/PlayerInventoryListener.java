package cz.kubassnfsync;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitRunnable;

public class PlayerInventoryListener implements Listener {

    private final NFsync plugin;
    private final MySQLManager mysqlManager;

    public PlayerInventoryListener(NFsync plugin, MySQLManager mysqlManager) {
        this.plugin = plugin;
        this.mysqlManager = mysqlManager;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        new BukkitRunnable() {
            @Override
            public void run() {
                boolean success = mysqlManager.loadInventory(player.getUniqueId(), player);
                if (success) {
                    player.updateInventory();
                    plugin.getLogger().info("Inventář načten pro: " + player.getName());
                } else {
                    plugin.getLogger().warning("Nepodařilo se načíst inventář pro: " + player.getName());
                    player.sendMessage("§cVarování: Nepodařilo se načíst inventář z databáze. Používáš lokální data.");
                }
            }
        }.runTaskLater(plugin, 10L);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        savePlayerInventoryAsync(event.getPlayer(), "quit");
    }

    @EventHandler
    public void onPlayerKick(PlayerKickEvent event) {
        savePlayerInventoryAsync(event.getPlayer(), "kick");
    }

    private void savePlayerInventoryAsync(Player player, String reason) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            boolean success = mysqlManager.saveInventory(
                    player.getUniqueId(),
                    player.getInventory(),
                    player.getEnderChest(),
                    player.getLevel(),
                    player.getExp()
            );

            if (success) {
                plugin.getLogger().info("Inventář uložen pro: " + player.getName() + " (" + reason + ")");
            } else {
                plugin.getLogger().warning("Nepodařilo se uložit inventář pro: " + player.getName() + " (" + reason + ")");
            }
        });
    }
}