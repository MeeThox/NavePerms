package de.nave.perms.gui;

import de.nave.perms.NavePerms;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.Bukkit;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Fängt die nächste Chat-Nachricht eines Spielers ab und gibt sie als Input zurück.
 * Wird für die GUI-Suchfunktion und Permission-Eingabe genutzt.
 */
public class ChatInput implements Listener {

    private final NavePerms plugin;
    private final Map<UUID, Consumer<String>> waiting = new ConcurrentHashMap<>();

    public ChatInput(NavePerms plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void awaitInput(Player player, Consumer<String> callback) {
        waiting.put(player.getUniqueId(), callback);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Consumer<String> callback = waiting.remove(event.getPlayer().getUniqueId());
        if (callback == null) return;

        event.setCancelled(true);
        String input = event.getMessage().trim();

        // Abbrechen
        if (input.equalsIgnoreCase("cancel") || input.equalsIgnoreCase("abbrechen")) {
            event.getPlayer().sendMessage("Abgebrochen.");
            return;
        }

        // Callback sync ausführen
        Bukkit.getScheduler().runTask(plugin, () -> callback.accept(input));
    }

    public void cancel(UUID uuid) { waiting.remove(uuid); }
}
