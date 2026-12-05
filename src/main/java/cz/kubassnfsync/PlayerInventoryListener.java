package cz.kubassnfsync;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerInventoryListener implements Listener {

    private final NFsync plugin;
    private final MySQLManager mysqlManager;
    private final Set<UUID> savingPlayers = ConcurrentHashMap.newKeySet();

    public PlayerInventoryListener(NFsync plugin, MySQLManager mysqlManager) {
        this.plugin = plugin;
        this.mysqlManager = mysqlManager;
    }

    public int getSavingCount() {
        return savingPlayers.size();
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
                    plugin.getLogger().info("Inventar nacten pro: " + player.getName());
                } else {
                    plugin.getLogger().warning("Nepodarilo se nacist inventar pro: " + player.getName());
                    player.sendMessage("Varovani: Nepodarilo se nacist inventar z databaze. Pouzivas lokalni data.");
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

    public void savePlayerInventoryAsync(Player player, String reason) {
        if (!savingPlayers.add(player.getUniqueId())) {
            return;
        }

        UUID uuid = player.getUniqueId();
        String invData, enderData;
        int xpLevel = player.getLevel();
        float xpProgress = player.getExp();

        try {
            invData = mysqlManager.serializeInventory(player.getInventory());
            enderData = mysqlManager.serializeGenericInventory(player.getEnderChest());
        } catch (Exception e) {
            plugin.getLogger().severe("Chyba pri serializaci inventare pro " + player.getName());
            savingPlayers.remove(uuid);
            return;
        }

        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            boolean success = mysqlManager.saveSerializedInventory(uuid, invData, enderData, xpLevel, xpProgress);

            if (success) {
                plugin.getLogger().info("Inventar ulozen pro: " + player.getName() + " (" + reason + ")");
            } else {
                plugin.getLogger().warning("Nepodarilo se ulozit inventar pro: " + player.getName() + " (" + reason + ")");
            }

            savingPlayers.remove(uuid);
        });
    }
}