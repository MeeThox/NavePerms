package de.nave.perms.bungee;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.event.PluginMessageEvent;
import net.md_5.bungee.api.event.ServerSwitchEvent;
import net.md_5.bungee.api.event.ServerConnectEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.config.Configuration;
import net.md_5.bungee.config.ConfigurationProvider;
import net.md_5.bungee.config.YamlConfiguration;
import net.md_5.bungee.event.EventHandler;
import net.md_5.bungee.event.EventPriority;

import java.io.*;
import java.nio.file.Files;

public class NavePermsBungee extends Plugin implements Listener {

    private BungeeState state;
    private BungeeWebServer web;
    private Configuration config;

    @Override
    public void onEnable() {
        state = new BungeeState();
        loadConfig();

        getProxy().registerChannel("naveperms:sync");
        getProxy().getPluginManager().registerListener(this, this);

        if (config.getBoolean("web.enabled", true)) {
            int port = config.getInt("web.port", 8585);
            String user = config.getString("web.username", "admin");
            String pass = config.getString("web.password", "naveperms");
            web = new BungeeWebServer(this, state, port, user, pass);
            try {
                web.start();
            } catch (Exception e) {
                getLogger().warning("[NavePerms] Webserver-Fehler: " + e.getMessage());
            }
        }

        getLogger().info("[NavePerms] BungeeCord aktiv.");
    }

    @Override
    public void onDisable() {
        if (web != null) web.stop();
    }

    private void loadConfig() {
        try {
            if (!getDataFolder().exists()) getDataFolder().mkdirs();
            File file = new File(getDataFolder(), "config.yml");
            if (!file.exists()) {
                Files.writeString(file.toPath(), """
# ═══════════════════════════════════════
# NavePerms Bungee Config
# Zentrales Web-Dashboard
# ═══════════════════════════════════════
web:
  enabled: true
  port: 8585
  # Login-Daten fuer das Dashboard
  username: "admin"
  password: "naveperms"
""");
            }
            config = ConfigurationProvider.getProvider(YamlConfiguration.class).load(file);
        } catch (IOException e) {
            getLogger().severe("Config-Fehler: " + e.getMessage());
        }
    }

    public BungeeState getState() { return state; }

    // ── Plugin Messages ──

    @EventHandler
    public void onPluginMessage(PluginMessageEvent event) {
        if (!event.getTag().equals("naveperms:sync")) return;

        byte[] data = event.getData();
        String msg = new String(data);
        String senderName = "";
        if (event.getSender() instanceof net.md_5.bungee.api.connection.Server server)
            senderName = server.getInfo().getName();

        if (msg.startsWith("sync_groups:")) {
            String json = msg.substring("sync_groups:".length());
            JsonArray arr = BungeeState.parseArr(json);
            if (arr != null) state.putGroups(arr);
            return; // Nur Dashboard-Cache, nicht weiterleiten (jeder Server hat eigene Gruppen)
        }
        if (msg.startsWith("sync_players:")) {
            String json = msg.substring("sync_players:".length());
            JsonArray arr = BungeeState.parseArr(json);
            if (arr != null) state.putPlayers(arr);
            return; // Bulk-Sync für Dashboard, nicht weiterleiten
        }

        // sync_player: = Spielerdaten geändert → Dashboard-Cache UND an andere Server weiterleiten
        if (msg.startsWith("sync_player:")) {
            String json = msg.substring("sync_player:".length());
            JsonObject obj = BungeeState.parseObj(json);
            if (obj != null) state.putPlayer(obj);
            // WEITERLEITEN an alle anderen Server!
        }

        // Alle anderen Messages (reload_all, reload_player, cmd_*, sync_player) weiterleiten
        for (ServerInfo s : getProxy().getServers().values()) {
            if (s.getName().equals(senderName)) continue;
            if (s.getPlayers().isEmpty()) continue;
            s.sendData("naveperms:sync", data);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onServerConnect(ServerConnectEvent event) {
        ProxiedPlayer player = event.getPlayer();
        ServerInfo target = event.getTarget();
        if (player.getServer() == null) return;
        if (player.getServer().getInfo().getName().equals(target.getName())) return;
        target.sendData("naveperms:sync", ("preload:" + player.getUniqueId()).getBytes());
    }

    @EventHandler
    public void onServerSwitch(ServerSwitchEvent event) {
        if (event.getFrom() == null) {
            byte[] data = ("preload:" + event.getPlayer().getUniqueId()).getBytes();
            for (ServerInfo s : getProxy().getServers().values()) {
                if (!s.getPlayers().isEmpty()) s.sendData("naveperms:sync", data);
            }
        }
    }
}
