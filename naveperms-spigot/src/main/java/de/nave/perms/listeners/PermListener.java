package de.nave.perms.listeners;

import de.nave.perms.NavePerms;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.UUID;

public class PermListener implements Listener {
    private final NavePerms plugin;

    public PermListener(NavePerms plugin) { this.plugin = plugin; }

    /**
     * Async Pre-Login: Fallback falls BungeeCord-Preload nicht geklappt hat.
     * Lädt nur wenn noch nicht im Cache (preload hat Vorrang).
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        plugin.getCache().preload(e.getUniqueId());
    }

    /**
     * Join: Cache ist schon warm (durch preload oder PreLogin).
     * applyPermissions() macht nur noch RAM-Zugriff → ~0ms.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent e) {
        plugin.applyPermissions(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        plugin.removePermissions(e.getPlayer());
        // Spieler 30 Sek im Cache halten für schnellen Reconnect/Server-Wechsel
        UUID uuid = e.getPlayer().getUniqueId();
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
            // Nur unloaden wenn Spieler nicht zurückgekommen ist
            if (org.bukkit.Bukkit.getPlayer(uuid) == null) {
                plugin.getCache().unloadPlayer(uuid);
                plugin.getGUI().cleanup(uuid);
                plugin.getChatInput().cancel(uuid);
            }
        }, 600); // 30 Sekunden
    }
}
