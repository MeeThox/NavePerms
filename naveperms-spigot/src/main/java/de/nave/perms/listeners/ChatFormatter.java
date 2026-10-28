package de.nave.perms.listeners;

import de.nave.perms.NavePerms;
import de.nave.perms.model.PermGroup;
import de.nave.perms.model.PermPlayer;
import de.nave.perms.util.Txt;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

public class ChatFormatter implements Listener {

    private final NavePerms plugin;

    public ChatFormatter(NavePerms plugin) {
        this.plugin = plugin;
    }

    private PermGroup resolvePrimary(Player player) {
        PermPlayer pp = plugin.getCache().getPlayer(player.getUniqueId());
        if (pp == null) pp = plugin.getCache().loadPlayer(player.getUniqueId());
        pp.setName(player.getName());
        return pp.getPrimaryGroup(plugin.getCache().getAllGroups());
    }

    private Component buildName(Player player, PermGroup primary) {
        String prefix = primary != null ? primary.getPrefix() : "";
        String color = primary != null ? primary.getColor() : "&7";
        String suffix = primary != null ? primary.getSuffix() : "";
        return Txt.parseKeepItalic(prefix + color + player.getName() + suffix);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        PermGroup primary = resolvePrimary(player);
        Component name = buildName(player, primary);

        event.renderer((source, sourceDisplayName, message, viewer) ->
            name.append(Component.text(": ", NamedTextColor.GRAY))
                .append(message.colorIfAbsent(NamedTextColor.WHITE))
        );
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLegacyChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        PermGroup primary = resolvePrimary(player);
        String prefix = primary != null ? primary.getPrefix() : "";
        String color = primary != null ? primary.getColor() : "&7";
        String suffix = primary != null ? primary.getSuffix() : "";
        String name = Txt.toLegacy(prefix + color + player.getName() + suffix);
        event.setFormat(name + "§7: §f%2$s");
    }
}
