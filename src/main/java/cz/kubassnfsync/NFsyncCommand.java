package cz.kubassnfsync;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class NFsyncCommand implements CommandExecutor, TabCompleter {

    private final NFsync plugin;
    private final PlayerInventoryListener inventoryListener;

    public NFsyncCommand(NFsync plugin, PlayerInventoryListener inventoryListener) {
        this.plugin = plugin;
        this.inventoryListener = inventoryListener;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("nfsync.admin")) {
            sender.sendMessage("Na toto nemas pravo!");
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage("Pouziti: /nfsync <reload|save|info>");
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {
            plugin.reloadConfig();
            plugin.startAutoSaveTask();
            sender.sendMessage("Konfigurace NFsync byla uspesne nactena!");
            plugin.getLogger().info("Konfigurace nactena prikazem od " + sender.getName());
            return true;
        }

        if (args[0].equalsIgnoreCase("save")) {
            if (args.length < 2) {
                sender.sendMessage("Pouziti: /nfsync save <hrac>");
                return true;
            }
            Player target = plugin.getServer().getPlayer(args[1]);
            if (target == null) {
                sender.sendMessage("Hrac " + args[1] + " neni online!");
                return true;
            }
            inventoryListener.savePlayerInventoryAsync(target, "command");
            sender.sendMessage("Ukladam inventar pro hrace " + target.getName() + "...");
            return true;
        }

        if (args[0].equalsIgnoreCase("info")) {
            MySQLManager db = plugin.getMySQLManager();
            boolean isDev = plugin.getConfig().getBoolean("dev-mode", false);

            sender.sendMessage("§8§m----------------------------------------");
            sender.sendMessage("§6§lNFsync Info");
            sender.sendMessage("§8§m----------------------------------------");
            sender.sendMessage("§eStav databaze: " + (db.isConnected() ? "§aPripojeno" : "§cOdpojeno"));
            sender.sendMessage("§eVerze pluginu: §f" + plugin.getDescription().getVersion());

            int interval = plugin.getConfig().getInt("auto-save-interval", 6000);
            String autoSaveStr = interval > 0 ? "Kazdych " + (interval / 20) + " sekund" : "Vypnuto";
            sender.sendMessage("§eAuto-Save: §f" + autoSaveStr);

            sender.sendMessage("§eUlozenych hracu: §f" + db.getTotalSavedPlayers());

            if (isDev) {
                sender.sendMessage("§8§m----------------------------------------");
                sender.sendMessage("§c[DEV MODE]");
                sender.sendMessage("§eUkladajici se hraci: §f" + inventoryListener.getSavingCount());
                sender.sendMessage("§eVerze ovladace: §f" + db.getDriverVersion());
                sender.sendMessage("§eVelikost tabulky: §f" + db.getTableSizeInMB() + " MB");
            }
            sender.sendMessage("§8§m----------------------------------------");
            return true;
        }

        sender.sendMessage("Neznamy prikaz. Pouziti: /nfsync <reload|save|info>");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("nfsync.admin")) {
            return new ArrayList<>();
        }

        if (args.length == 1) {
            return Arrays.asList("reload", "save", "info").stream()
                    .filter(s -> s.toLowerCase().startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("save")) {
            return plugin.getServer().getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }

        return new ArrayList<>();
    }
}