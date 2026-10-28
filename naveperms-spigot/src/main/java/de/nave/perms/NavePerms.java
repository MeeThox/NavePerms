package de.nave.perms;

import de.nave.perms.cache.PermCache;
import de.nave.perms.commands.PermCommand;
import de.nave.perms.gui.ChatInput;
import de.nave.perms.gui.PermGUI;
import de.nave.perms.listeners.ChatFormatter;
import de.nave.perms.listeners.PermListener;
import de.nave.perms.model.PermGroup;
import de.nave.perms.model.PermPlayer;
import de.nave.perms.storage.MySQLStorage;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class NavePerms extends JavaPlugin {

    private static NavePerms instance;
    private MySQLStorage storage;
    private PermCache cache;
    private PermGUI gui;
    private ChatInput chatInput;
    private String serverName;
    private String prefix;
    private final Map<UUID, PermissionAttachment> attachments = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        prefix = getConfig().getString("prefix", "&8[&6NavePerms&8] &r");
        serverName = getConfig().getString("server-name", "lobby");

        // MySQL
        boolean mysqlEnabled = getConfig().getBoolean("mysql.enabled", false);
        if (mysqlEnabled) {
            try {
                storage = new MySQLStorage(
                        getConfig().getString("mysql.host", "localhost"),
                        getConfig().getInt("mysql.port", 3306),
                        getConfig().getString("mysql.database", "naveperms"),
                        getConfig().getString("mysql.user", "root"),
                        getConfig().getString("mysql.password", ""),
                        getLogger()
                );
                getLogger().info("MySQL verbunden.");
            } catch (Exception e) {
                getLogger().warning("MySQL fehlgeschlagen, nutze YAML: " + e.getMessage());
                storage = null;
            }
        } else {
            storage = null;
            getLogger().info("MySQL deaktiviert, nutze YAML-Speicherung.");
        }

        // Cache
        cache = new PermCache(storage, serverName);

        // Gruppen aus Config laden
        loadGroupsFromConfig();

        // GUI + ChatInput
        chatInput = new ChatInput(this);
        gui = new PermGUI(this);

        // Listener & Commands
        Bukkit.getPluginManager().registerEvents(new PermListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ChatFormatter(this), this);
        PermCommand cmd = new PermCommand(this);
        getCommand("np").setExecutor(cmd);
        getCommand("np").setTabCompleter(cmd);

        // BungeeCord Plugin Messaging
        getServer().getMessenger().registerOutgoingPluginChannel(this, "naveperms:sync");
        getServer().getMessenger().registerIncomingPluginChannel(this, "naveperms:sync",
            (ch, p, msg) -> handleSync(msg));

        // Online Spieler laden
        for (Player p : Bukkit.getOnlinePlayers()) applyPermissions(p);

        // Gruppen+Spieler periodisch an Bungee pushen (für Dashboard)
        Bukkit.getScheduler().runTaskTimer(this, this::pushGroupsToBungee, 100L, 200L);

        getLogger().info("NavePerms aktiviert! Server: " + serverName);
    }

    /**
     * Spielerdaten speichern, lokal anwenden UND an alle anderen Server senden.
     * Die Daten gehen direkt via Plugin-Message - kein Warten auf MySQL nötig.
     */
    public void syncPlayer(PermPlayer pp) {
        cache.savePlayer(pp);

        // Lokal anwenden wenn Spieler online
        Player local = Bukkit.getPlayer(pp.getUuid());
        if (local != null) applyPermissions(local);

        // An Bungee senden → wird an alle anderen Server weitergeleitet
        com.google.gson.JsonObject o = playerToJson(pp);
        sendRaw("sync_player:" + o);
    }

    private com.google.gson.JsonObject playerToJson(PermPlayer pp) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("uuid", pp.getUuid().toString());
        o.addProperty("name", pp.getName());
        o.addProperty("online", Bukkit.getPlayer(pp.getUuid()) != null);
        o.addProperty("server", serverName);
        com.google.gson.JsonArray gs = new com.google.gson.JsonArray();
        pp.getGroups().forEach(gs::add);
        o.add("groups", gs);
        com.google.gson.JsonArray ps = new com.google.gson.JsonArray();
        pp.getExtraPermissions().forEach(ps::add);
        o.add("extraPermissions", ps);
        // Temp-Daten mitsenden
        com.google.gson.JsonObject tg = new com.google.gson.JsonObject();
        pp.getTempGroups().forEach((k, v) -> tg.addProperty(k, v));
        o.add("tempGroups", tg);
        com.google.gson.JsonObject tp = new com.google.gson.JsonObject();
        pp.getTempPermissions().forEach((k, v) -> tp.addProperty(k, v));
        o.add("tempPermissions", tp);
        return o;
    }

    private PermPlayer playerFromJson(com.google.gson.JsonObject o) {
        UUID uuid = UUID.fromString(o.get("uuid").getAsString());
        PermPlayer pp = new PermPlayer(uuid);
        if (o.has("name") && !o.get("name").isJsonNull())
            pp.setName(o.get("name").getAsString());
        if (o.has("groups")) {
            for (var el : o.getAsJsonArray("groups"))
                pp.addGroup(el.getAsString());
        }
        if (o.has("extraPermissions")) {
            for (var el : o.getAsJsonArray("extraPermissions"))
                pp.getExtraPermissions().add(el.getAsString());
        }
        if (o.has("tempGroups")) {
            for (var entry : o.getAsJsonObject("tempGroups").entrySet())
                pp.getTempGroups().put(entry.getKey(), entry.getValue().getAsLong());
        }
        if (o.has("tempPermissions")) {
            for (var entry : o.getAsJsonObject("tempPermissions").entrySet())
                pp.getTempPermissions().put(entry.getKey(), entry.getValue().getAsLong());
        }
        return pp;
    }

    public void pushGroupsToBungee() {
        if (Bukkit.getOnlinePlayers().isEmpty()) return;
        com.google.gson.JsonArray arr = new com.google.gson.JsonArray();
        for (PermGroup g : cache.getAllGroups().values()) {
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("name", g.getName());
            o.addProperty("prefix", g.getPrefix());
            o.addProperty("suffix", g.getSuffix());
            o.addProperty("color", g.getColor());
            o.addProperty("weight", g.getWeight());
            o.addProperty("default", g.isDefault());
            com.google.gson.JsonArray perms = new com.google.gson.JsonArray();
            g.getPermissions().forEach(perms::add);
            o.add("permissions", perms);
            com.google.gson.JsonArray inh = new com.google.gson.JsonArray();
            g.getInheritedGroups().forEach(inh::add);
            o.add("inherit", inh);
            arr.add(o);
        }
        sendRaw("sync_groups:" + arr);

        com.google.gson.JsonArray pArr = new com.google.gson.JsonArray();
        for (Player p : Bukkit.getOnlinePlayers()) {
            PermPlayer pp = cache.getPlayer(p.getUniqueId());
            if (pp == null) continue;
            pArr.add(playerToJson(pp));
        }
        sendRaw("sync_players:" + pArr);
    }

    private void sendRaw(String msg) {
        Player p = Bukkit.getOnlinePlayers().stream().findFirst().orElse(null);
        if (p != null) p.sendPluginMessage(this, "naveperms:sync", msg.getBytes());
    }

    @Override
    public void onDisable() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            removePermissions(p);
        }
        saveGroupsToConfig();
        if (storage != null) storage.close();
    }

    // ── Gruppen aus config.yml laden ──

    public void loadGroupsFromConfig() {
        ConfigurationSection sec = getConfig().getConfigurationSection("groups");
        if (sec == null) return;

        Map<String, PermGroup> groups = new LinkedHashMap<>();
        for (String name : sec.getKeys(false)) {
            ConfigurationSection gs = sec.getConfigurationSection(name);
            PermGroup g = new PermGroup(name);
            g.setPrefix(gs.getString("prefix", ""));
            g.setSuffix(gs.getString("suffix", ""));
            g.setColor(gs.getString("color", "&7"));
            g.setWeight(gs.getInt("weight", 0));
            g.setDefault(gs.getBoolean("default", false));
            gs.getStringList("permissions").forEach(p -> g.getPermissions().add(p));
            gs.getStringList("inherit").forEach(p -> g.getInheritedGroups().add(p.toLowerCase()));

            ConfigurationSection serverSec = gs.getConfigurationSection("server-permissions");
            if (serverSec != null) {
                for (String srv : serverSec.getKeys(false)) {
                    serverSec.getStringList(srv).forEach(p -> g.addServerPerm(srv, p));
                }
            }

            groups.put(g.getName(), g);
        }

        cache.setGroups(groups);
        getLogger().info(groups.size() + " Gruppen geladen.");
    }

    public void saveGroupsToConfig() {
        getConfig().set("groups", null);
        for (PermGroup g : cache.getAllGroups().values()) {
            String path = "groups." + g.getName();
            getConfig().set(path + ".prefix", g.getPrefix());
            getConfig().set(path + ".suffix", g.getSuffix());
            getConfig().set(path + ".color", g.getColor());
            getConfig().set(path + ".weight", g.getWeight());
            getConfig().set(path + ".default", g.isDefault());
            getConfig().set(path + ".permissions", new ArrayList<>(g.getPermissions()));
            getConfig().set(path + ".inherit", new ArrayList<>(g.getInheritedGroups()));

            Map<String, Set<String>> sp = g.getServerPermissions();
            if (!sp.isEmpty()) {
                for (var entry : sp.entrySet()) {
                    getConfig().set(path + ".server-permissions." + entry.getKey(),
                        new ArrayList<>(entry.getValue()));
                }
            }
        }
        saveConfig();
    }

    // ── Permission Injection ──

    public void applyPermissions(Player player) {
        removePermissions(player);
        var pp = cache.loadPlayer(player.getUniqueId());
        pp.setName(player.getName());

        if (pp.getGroups().isEmpty()) {
            PermGroup def = cache.getDefaultGroup();
            if (def != null) {
                pp.addGroup(def.getName());
                cache.savePlayer(pp);
            }
        }

        PermissionAttachment att = player.addAttachment(this);
        attachments.put(player.getUniqueId(), att);

        Set<String> effective = pp.getEffectivePermissions(cache.getAllGroups(), serverName);

        // Positive und negative Permissions trennen
        Set<String> allowed = new HashSet<>();
        Set<String> denied = new HashSet<>();
        for (String perm : effective) {
            if (perm.startsWith("-")) denied.add(perm.substring(1).toLowerCase());
            else allowed.add(perm.toLowerCase());
        }

        boolean hasWildcard = allowed.contains("*");

        // Wildcard-Prefixe sammeln (z.B. "worldedit" aus "worldedit.*")
        Set<String> wildcardPrefixes = new HashSet<>();
        for (String p : allowed) {
            if (p.endsWith(".*")) wildcardPrefixes.add(p.substring(0, p.length() - 2));
        }

        // OP bekommt nur naveperms.admin - für alle anderen Rechte braucht die Gruppe sie
        if (player.isOp()) {
            allowed.add("naveperms.admin");
        }

        // Explizite Permissions setzen
        for (String perm : allowed) att.setPermission(perm, true);
        for (String perm : denied) att.setPermission(perm, false);

        // ALLE registrierten Bukkit-Permissions prüfen und nicht-erlaubte VERWEIGERN
        // Das verhindert dass Plugins wie WorldEdit ihre Commands für alle freigeben
        for (org.bukkit.permissions.Permission bp : Bukkit.getPluginManager().getPermissions()) {
            String name = bp.getName().toLowerCase();
            if (allowed.contains(name) || denied.contains(name)) continue;

            if (hasWildcard) {
                // Gruppe hat * → alles erlauben (außer explizit denied)
                att.setPermission(name, true);
            } else if (matchesWildcard(name, wildcardPrefixes)) {
                // Matcht ein Wildcard wie worldedit.*
                att.setPermission(name, true);
            } else {
                // NICHT erlaubt → explizit verweigern (überschreibt Bukkit defaults + OP)
                att.setPermission(name, false);
            }
        }

        player.recalculatePermissions();
    }

    private boolean matchesWildcard(String permName, Set<String> prefixes) {
        for (String prefix : prefixes) {
            if (permName.startsWith(prefix + ".")) return true;
        }
        return false;
    }

    public void removePermissions(Player player) {
        PermissionAttachment att = attachments.remove(player.getUniqueId());
        if (att != null) try { player.removeAttachment(att); } catch (Exception ignored) {}
    }

    // ── BungeeCord Sync ──

    public void sendSync(String action, String data) {
        Player p = Bukkit.getOnlinePlayers().stream().findFirst().orElse(null);
        if (p != null) p.sendPluginMessage(this, "naveperms:sync", (action + ":" + data).getBytes());
    }

    private void handleSync(byte[] msg) {
        String full = new String(msg);
        int sep = full.indexOf(':');
        if (sep < 0) return;
        String action = full.substring(0, sep);
        String data = full.substring(sep + 1);

        switch (action) {
            case "preload" -> {
                UUID uuid = UUID.fromString(data);
                Bukkit.getScheduler().runTaskAsynchronously(this, () -> cache.preload(uuid));
            }

            // Spielerdaten von anderem Server empfangen → direkt in Cache übernehmen
            case "sync_player" -> {
                try {
                    com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(data).getAsJsonObject();
                    PermPlayer pp = playerFromJson(o);
                    cache.updateFromSync(pp);
                    Bukkit.getScheduler().runTask(this, () -> {
                        Player p = Bukkit.getPlayer(pp.getUuid());
                        if (p != null) applyPermissions(p);
                    });
                } catch (Exception e) { getLogger().warning("sync_player parse error: " + e.getMessage()); }
            }

            case "reload_player" -> {
                UUID uuid = UUID.fromString(data);
                cache.invalidate(uuid);
                Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
                    cache.preload(uuid);
                    Bukkit.getScheduler().runTask(this, () -> {
                        Player p = Bukkit.getPlayer(uuid);
                        if (p != null) applyPermissions(p);
                    });
                });
            }

            case "reload_all" -> {
                loadGroupsFromConfig();
                cache.invalidateAll();
                Bukkit.getScheduler().runTask(this, () -> {
                    Bukkit.getOnlinePlayers().forEach(this::applyPermissions);
                    pushGroupsToBungee();
                });
            }

            // ── Bungee-Dashboard Commands ──
            case "cmd_set_group" -> handleSetGroup(data);
            case "cmd_del_group" -> handleDelGroup(data);
            case "cmd_group_perm" -> handleGroupPerm(data);
            case "cmd_group_inherit" -> handleGroupInherit(data);
            case "cmd_player_group" -> handlePlayerGroup(data);
            case "cmd_player_perm" -> handlePlayerPerm(data);
        }
    }

    private void handleSetGroup(String json) {
        try {
            com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
            String name = o.get("name").getAsString().toLowerCase();
            PermGroup g = cache.getOrCreate(name);
            if (o.has("prefix")) g.setPrefix(o.get("prefix").getAsString());
            if (o.has("suffix")) g.setSuffix(o.get("suffix").getAsString());
            if (o.has("color")) g.setColor(o.get("color").getAsString());
            if (o.has("weight")) g.setWeight(o.get("weight").getAsInt());
            if (o.has("default")) g.setDefault(o.get("default").getAsBoolean());
            cache.putGroup(g);
            Bukkit.getScheduler().runTask(this, () -> {
                saveGroupsToConfig();
                Bukkit.getOnlinePlayers().forEach(this::applyPermissions);
                pushGroupsToBungee();
            });
        } catch (Exception e) { getLogger().warning("set_group fehlgeschlagen: " + e.getMessage()); }
    }

    private void handleDelGroup(String name) {
        name = name.toLowerCase();
        cache.removeGroup(name);
        final String n = name;
        Bukkit.getScheduler().runTask(this, () -> {
            getConfig().set("groups." + n, null);
            saveConfig();
            Bukkit.getOnlinePlayers().forEach(this::applyPermissions);
            pushGroupsToBungee();
        });
    }

    private void handleGroupPerm(String data) {
        String[] p = data.split(":", 3);
        if (p.length < 3) return;
        PermGroup g = cache.getGroup(p[0]);
        if (g == null) return;
        if (p[1].equals("add")) g.getPermissions().add(p[2]);
        else g.getPermissions().remove(p[2]);
        cache.putGroup(g);
        Bukkit.getScheduler().runTask(this, () -> {
            saveGroupsToConfig();
            Bukkit.getOnlinePlayers().forEach(this::applyPermissions);
            pushGroupsToBungee();
        });
    }

    private void handleGroupInherit(String data) {
        String[] p = data.split(":", 3);
        if (p.length < 3) return;
        PermGroup g = cache.getGroup(p[0]);
        if (g == null) return;
        if (p[1].equals("add")) g.getInheritedGroups().add(p[2].toLowerCase());
        else g.getInheritedGroups().remove(p[2].toLowerCase());
        cache.putGroup(g);
        Bukkit.getScheduler().runTask(this, () -> {
            saveGroupsToConfig();
            Bukkit.getOnlinePlayers().forEach(this::applyPermissions);
            pushGroupsToBungee();
        });
    }

    private void handlePlayerGroup(String data) {
        String[] p = data.split(":", 3);
        if (p.length < 3) return;
        try {
            UUID uuid = UUID.fromString(p[0]);
            PermPlayer pp = cache.loadPlayer(uuid);
            if (p[1].equals("add")) pp.addGroup(p[2]);
            else pp.removeGroup(p[2]);
            syncPlayer(pp);
        } catch (Exception ignored) {}
    }

    private void handlePlayerPerm(String data) {
        String[] p = data.split(":", 3);
        if (p.length < 3) return;
        try {
            UUID uuid = UUID.fromString(p[0]);
            PermPlayer pp = cache.loadPlayer(uuid);
            if (p[1].equals("add")) pp.getExtraPermissions().add(p[2]);
            else pp.getExtraPermissions().remove(p[2]);
            syncPlayer(pp);
        } catch (Exception ignored) {}
    }

    // Getters
    public static NavePerms getInstance() { return instance; }
    public PermCache getCache() { return cache; }
    public MySQLStorage getStorage() { return storage; }
    public PermGUI getGUI() { return gui; }
    public ChatInput getChatInput() { return chatInput; }
    public String getServerName() { return serverName; }
    public String getPrefix() { return prefix; }
}
