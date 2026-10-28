package de.nave.perms.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import de.nave.perms.model.PermPlayer;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Logger;

public class MySQLStorage {
    private final HikariDataSource ds;
    private final ExecutorService exec = Executors.newFixedThreadPool(4);
    private final Gson gson = new Gson();
    private final Logger log;

    public MySQLStorage(String host, int port, String db, String user, String pass, Logger log) {
        this.log = log;
        HikariConfig c = new HikariConfig();
        c.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + db + "?useSSL=false&allowPublicKeyRetrieval=true&autoReconnect=true&characterEncoding=utf8");
        c.setUsername(user); c.setPassword(pass);
        c.setMaximumPoolSize(10); c.setMinimumIdle(2); c.setPoolName("NavePerms");
        c.addDataSourceProperty("cachePrepStmts", "true");
        c.addDataSourceProperty("prepStmtCacheSize", "250");
        c.addDataSourceProperty("useServerPrepStmts", "true");
        ds = new HikariDataSource(c);
        createTables();
    }

    private void createTables() {
        try (Connection c = ds.getConnection(); Statement s = c.createStatement()) {
            s.executeUpdate("""
                CREATE TABLE IF NOT EXISTS np_players (
                    uuid CHAR(36) PRIMARY KEY, name VARCHAR(16),
                    groups_list TEXT, extra_permissions TEXT,
                    temp_groups TEXT, temp_permissions TEXT,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4""");
            try { s.executeUpdate("CREATE INDEX idx_np_name ON np_players(name)"); } catch (SQLException ignored) {}
        } catch (SQLException e) { log.severe("MySQL init error: " + e.getMessage()); }
    }

    public CompletableFuture<PermPlayer> loadPlayer(UUID uuid) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection c = ds.getConnection();
                 PreparedStatement ps = c.prepareStatement("SELECT * FROM np_players WHERE uuid=?")) {
                ps.setString(1, uuid.toString());
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    PermPlayer p = new PermPlayer(uuid);
                    p.setName(rs.getString("name"));
                    Set<String> g = gson.fromJson(rs.getString("groups_list"), new TypeToken<Set<String>>(){}.getType());
                    if (g != null) g.forEach(p::addGroup);
                    Set<String> ep = gson.fromJson(rs.getString("extra_permissions"), new TypeToken<Set<String>>(){}.getType());
                    if (ep != null) p.getExtraPermissions().addAll(ep);
                    Map<String, Long> tg = gson.fromJson(rs.getString("temp_groups"), new TypeToken<Map<String, Long>>(){}.getType());
                    if (tg != null) p.getTempGroups().putAll(tg);
                    Map<String, Long> tp = gson.fromJson(rs.getString("temp_permissions"), new TypeToken<Map<String, Long>>(){}.getType());
                    if (tp != null) p.getTempPermissions().putAll(tp);
                    return p;
                }
            } catch (SQLException e) { log.severe("Load player: " + e.getMessage()); }
            return null;
        }, exec);
    }

    public CompletableFuture<Void> savePlayer(PermPlayer p) {
        return CompletableFuture.runAsync(() -> {
            try (Connection c = ds.getConnection();
                 PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO np_players (uuid,name,groups_list,extra_permissions,temp_groups,temp_permissions)
                    VALUES (?,?,?,?,?,?) ON DUPLICATE KEY UPDATE name=?,groups_list=?,extra_permissions=?,temp_groups=?,temp_permissions=?""")) {
                String gj = gson.toJson(p.getGroups()), ej = gson.toJson(p.getExtraPermissions());
                String tgj = gson.toJson(p.getTempGroups()), tpj = gson.toJson(p.getTempPermissions());
                ps.setString(1, p.getUuid().toString()); ps.setString(2, p.getName());
                ps.setString(3, gj); ps.setString(4, ej); ps.setString(5, tgj); ps.setString(6, tpj);
                ps.setString(7, p.getName()); ps.setString(8, gj); ps.setString(9, ej);
                ps.setString(10, tgj); ps.setString(11, tpj);
                ps.executeUpdate();
            } catch (SQLException e) { log.severe("Save player: " + e.getMessage()); }
        }, exec);
    }

    public CompletableFuture<PermPlayer> loadByName(String name) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection c = ds.getConnection();
                 PreparedStatement ps = c.prepareStatement("SELECT uuid FROM np_players WHERE name=? LIMIT 1")) {
                ps.setString(1, name); ResultSet rs = ps.executeQuery();
                if (rs.next()) return loadPlayer(UUID.fromString(rs.getString("uuid"))).join();
            } catch (SQLException e) { log.severe("Load by name: " + e.getMessage()); }
            return null;
        }, exec);
    }

    public CompletableFuture<List<PermPlayer>> loadAllPlayers() {
        return CompletableFuture.supplyAsync(() -> {
            List<PermPlayer> list = new ArrayList<>();
            try (Connection c = ds.getConnection();
                 PreparedStatement ps = c.prepareStatement("SELECT uuid FROM np_players ORDER BY name")) {
                ResultSet rs = ps.executeQuery();
                while (rs.next()) {
                    PermPlayer p = loadPlayer(UUID.fromString(rs.getString("uuid"))).join();
                    if (p != null) list.add(p);
                }
            } catch (SQLException e) { log.severe("Load all: " + e.getMessage()); }
            return list;
        }, exec);
    }

    public void close() { exec.shutdown(); if (ds != null) ds.close(); }
}
