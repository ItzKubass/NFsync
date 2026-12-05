package cz.kubassnfsync;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.sql.*;
import java.util.Base64;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MySQLManager {

    private final String host, database, user, password;
    private final int port;
    private final Logger logger;
    private Connection connection;
    private boolean isConnected = false;

    public MySQLManager(String host, int port, String database, String user, String password, Logger logger) {
        this.host = host;
        this.port = port;
        this.database = database;
        this.user = user;
        this.password = password;
        this.logger = logger;
    }

    public boolean connect() {
        try {
            synchronized (this) {
                if (connection != null && !connection.isClosed()) {
                    isConnected = true;
                    return true;
                }

                Class.forName("com.mysql.cj.jdbc.Driver");
                connection = DriverManager.getConnection(
                        "jdbc:mysql://" + host + ":" + port + "/" + database +
                                "?useSSL=false&autoReconnect=true&failOverReadOnly=false&maxReconnects=10",
                        user,
                        password);

                createTableIfNotExists();
                isConnected = true;
                logger.info("Úspěšně připojeno k MySQL databázi");
                return true;
            }
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Chyba při připojování k MySQL: " + e.getMessage(), e);
            isConnected = false;
            return false;
        }
    }

    public void disconnect() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
                isConnected = false;
                logger.info("Odpojeno od MySQL databáze");
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Chyba při odpojování od MySQL: " + e.getMessage(), e);
        }
    }

    public boolean isConnected() {
        try {
            return isConnected && connection != null && !connection.isClosed() && connection.isValid(2);
        } catch (SQLException e) {
            isConnected = false;
            return false;
        }
    }

    public void ensureConnection() {
        if (!isConnected()) {
            logger.warning("Obnovuji připojení k databázi...");
            connect();
        }
    }

    private void createTableIfNotExists() throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS player_inventories (" +
                "uuid VARCHAR(36) PRIMARY KEY," +
                "inventory LONGTEXT," +
                "enderchest LONGTEXT," +
                "xp_level INT DEFAULT 0," +
                "xp_progress FLOAT DEFAULT 0," +
                "last_updated TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP" +
                ")";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.executeUpdate();
        }
    }

    public boolean saveInventory(UUID uuid, PlayerInventory inventory, Inventory enderChest, int xpLevel, float xpProgress) {
        try {
            ensureConnection();

            String serializedInventory = serializeInventory(inventory);
            String serializedEnderChest = serializeGenericInventory(enderChest);

            String sql = "REPLACE INTO player_inventories (uuid, inventory, enderchest, xp_level, xp_progress) VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, uuid.toString());
                ps.setString(2, serializedInventory);
                ps.setString(3, serializedEnderChest);
                ps.setInt(4, xpLevel);
                ps.setFloat(5, xpProgress);
                ps.executeUpdate();
                return true;
            }
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Chyba při ukládání inventáře pro " + uuid + ": " + e.getMessage(), e);
            return false;
        }
    }

    public boolean saveSerializedInventory(UUID uuid, String invData, String enderData, int xpLevel, float xpProgress) {
        try {
            ensureConnection();
            String sql = "REPLACE INTO player_inventories (uuid, inventory, enderchest, xp_level, xp_progress) VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, uuid.toString());
                ps.setString(2, invData);
                ps.setString(3, enderData);
                ps.setInt(4, xpLevel);
                ps.setFloat(5, xpProgress);
                ps.executeUpdate();
                return true;
            }
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Chyba při ukládání do DB pro " + uuid, e);
            return false;
        }
    }

    public boolean loadInventory(UUID uuid, Player player) {
        try {
            ensureConnection();

            String sql = "SELECT inventory, enderchest, xp_level, xp_progress FROM player_inventories WHERE uuid = ?";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String invData = rs.getString("inventory");
                        String enderData = rs.getString("enderchest");

                        if (invData != null && !invData.isEmpty()) {
                            try {
                                deserializeInventory(player.getInventory(), invData);
                            } catch (Exception e) {
                                logger.severe("POZOR: Poškozená data inventáře pro hráče " + player.getName() + "!");
                            }
                        }

                        if (enderData != null && !enderData.isEmpty()) {
                            try {
                                deserializeGenericInventory(player.getEnderChest(), enderData);
                            } catch (Exception e) {
                                logger.severe("POZOR: Poškozená data enderchestu pro hráče " + player.getName() + "!");
                            }
                        }

                        player.setLevel(rs.getInt("xp_level"));
                        player.setExp(rs.getFloat("xp_progress"));

                        logger.info("Inventář úspěšně načten pro hráče: " + player.getName());
                        return true;
                    } else {
                        logger.info("Žádná data inventáře nenalezena pro nového hráče: " + player.getName());
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Chyba při načítání inventáře pro " + player.getName() + ": " + e.getMessage(), e);
            return false;
        }
    }

    public int getTotalSavedPlayers() {
        try {
            ensureConnection();
            String sql = "SELECT COUNT(*) FROM player_inventories";
            try (PreparedStatement ps = connection.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (Exception e) {
            logger.log(Level.WARNING, "Nepodarilo se ziskat pocet ulozenych hracu pro bStats", e);
        }
        return 0;
    }

    public double getTableSizeInMB() {
        try {
            ensureConnection();
            String sql = "SELECT ROUND(((DATA_LENGTH + INDEX_LENGTH) / 1024 / 1024), 2) AS size_mb FROM information_schema.TABLES WHERE TABLE_SCHEMA = ? AND TABLE_NAME = 'player_inventories'";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, database);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getDouble("size_mb");
                    }
                }
            }
        } catch (Exception e) {
            logger.log(Level.WARNING, "Nepodarilo se ziskat velikost tabulky", e);
        }
        return 0.0;
    }

    public String getDriverVersion() {
        try {
            ensureConnection();
            DatabaseMetaData metaData = connection.getMetaData();
            return metaData.getDriverName() + " " + metaData.getDriverVersion();
        } catch (Exception e) {
            return "Nezname";
        }
    }

    public String serializeInventory(PlayerInventory inventory) throws Exception {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        BukkitObjectOutputStream dataOutput = new BukkitObjectOutputStream(outputStream);

        ItemStack[] contents = inventory.getContents();
        ItemStack[] armor = inventory.getArmorContents();
        ItemStack offhand = inventory.getItemInOffHand();

        dataOutput.writeInt(contents.length);
        for (ItemStack item : contents) {
            dataOutput.writeObject(item);
        }

        dataOutput.writeInt(armor.length);
        for (ItemStack item : armor) {
            dataOutput.writeObject(item);
        }

        dataOutput.writeObject(offhand);
        dataOutput.close();
        return Base64.getEncoder().encodeToString(outputStream.toByteArray());
    }

    private void deserializeInventory(PlayerInventory inventory, String data) throws Exception {
        byte[] bytes = Base64.getDecoder().decode(data);
        ByteArrayInputStream inputStream = new ByteArrayInputStream(bytes);
        BukkitObjectInputStream dataInput = new BukkitObjectInputStream(inputStream);

        int size = dataInput.readInt();
        ItemStack[] contents = new ItemStack[size];
        for (int i = 0; i < size; i++) {
            contents[i] = (ItemStack) dataInput.readObject();
        }
        inventory.setContents(contents);

        int armorSize = dataInput.readInt();
        ItemStack[] armor = new ItemStack[armorSize];
        for (int i = 0; i < armorSize; i++) {
            armor[i] = (ItemStack) dataInput.readObject();
        }
        inventory.setArmorContents(armor);

        ItemStack offhand = (ItemStack) dataInput.readObject();
        inventory.setItemInOffHand(offhand);

        dataInput.close();
    }

    public String serializeGenericInventory(Inventory inventory) throws Exception {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        BukkitObjectOutputStream dataOutput = new BukkitObjectOutputStream(outputStream);

        ItemStack[] contents = inventory.getContents();
        dataOutput.writeInt(contents.length);
        for (ItemStack item : contents) {
            dataOutput.writeObject(item);
        }

        dataOutput.close();
        return Base64.getEncoder().encodeToString(outputStream.toByteArray());
    }

    private void deserializeGenericInventory(Inventory inventory, String data) throws Exception {
        if (data == null || data.isEmpty()) return;

        byte[] bytes = Base64.getDecoder().decode(data);
        ByteArrayInputStream inputStream = new ByteArrayInputStream(bytes);
        BukkitObjectInputStream dataInput = new BukkitObjectInputStream(inputStream);

        int size = dataInput.readInt();
        ItemStack[] contents = new ItemStack[size];
        for (int i = 0; i < size; i++) {
            contents[i] = (ItemStack) dataInput.readObject();
        }

        inventory.setContents(contents);
        dataInput.close();
    }
}