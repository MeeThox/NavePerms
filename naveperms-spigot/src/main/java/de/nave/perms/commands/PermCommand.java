package de.nave.perms.commands;

import de.nave.perms.NavePerms;
import de.nave.perms.model.PermGroup;
import de.nave.perms.model.PermPlayer;
import de.nave.perms.util.Txt;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

public class PermCommand implements CommandExecutor, TabCompleter {

    private final NavePerms plugin;

    public PermCommand(NavePerms plugin) { this.plugin = plugin; }

    private boolean canUse(CommandSender s) {
        return s.isOp() || s.hasPermission("naveperms.admin");
    }

    private void msg(CommandSender s, String text) {
        s.sendMessage(Txt.parse(plugin.getPrefix() + text));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!canUse(sender)) { msg(sender, "&cKeine Berechtigung!"); return true; }

        if (args.length == 0) {
            if (sender instanceof Player p) plugin.getGUI().openMain(p);
            else sender.sendMessage("GUI nur für Spieler. Nutze /np help");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "search", "suche" -> {
                if (!(sender instanceof Player p)) return true;
                plugin.getGUI().openPlayerBrowser(p, 0, args.length >= 2 ? args[1] : "");
            }
            case "groups", "gruppen" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Nur für Spieler!"); return true; }
                plugin.getGUI().openGroupsList(p);
            }
            case "group", "g" -> handleGroup(sender, args);
            case "user", "u" -> handleUser(sender, args);
            case "reload" -> {
                plugin.loadGroupsFromConfig();
                plugin.getCache().invalidateAll();
                Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                msg(sender, "&aNeu geladen!");
                plugin.sendSync("reload_all", "");
            }
            case "save" -> {
                plugin.saveGroupsToConfig();
                msg(sender, "&aConfig gespeichert!");
            }
            case "info" -> {
                sender.sendMessage(Txt.parse("&6═══ NavePerms ═══"));
                sender.sendMessage(Txt.parse("&7Server: &f" + plugin.getServerName()));
                sender.sendMessage(Txt.parse("&7Gruppen: &f" + plugin.getCache().groupCount()));
                sender.sendMessage(Txt.parse("&7MySQL: &f" + (plugin.getStorage() != null ? "aktiv" : "deaktiviert")));
                sender.sendMessage(Txt.parse("&7Cached: &f" + plugin.getCache().playerCount()));
            }
            default -> showHelp(sender);
        }
        return true;
    }

    private void handleGroup(CommandSender sender, String[] args) {
        if (args.length < 3) { showHelp(sender); return; }
        String action = args[1].toLowerCase(), name = args[2].toLowerCase();

        switch (action) {
            case "create" -> {
                if (plugin.getCache().getGroup(name) != null) { msg(sender, "&cGruppe existiert bereits!"); return; }
                PermGroup g = plugin.getCache().getOrCreate(name);
                plugin.getCache().putGroup(g);
                plugin.saveGroupsToConfig();
                msg(sender, "&aGruppe erstellt: &f" + name);
            }
            case "delete" -> {
                plugin.getCache().removeGroup(name);
                plugin.getConfig().set("groups." + name, null);
                plugin.saveConfig();
                Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                plugin.sendSync("reload_all", "");
                msg(sender, "&cGelöscht: &f" + name);
            }
            case "addperm" -> {
                if (args.length < 4) return;
                PermGroup g = plugin.getCache().getGroup(name);
                if (g == null) { msg(sender, "&cNicht gefunden!"); return; }
                g.getPermissions().add(args[3]);
                plugin.getCache().putGroup(g);
                plugin.saveGroupsToConfig();
                Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                msg(sender, "&a+ &f" + args[3]);
            }
            case "removeperm" -> {
                if (args.length < 4) return;
                PermGroup g = plugin.getCache().getGroup(name);
                if (g == null) return;
                g.getPermissions().remove(args[3]);
                plugin.getCache().putGroup(g);
                plugin.saveGroupsToConfig();
                Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                msg(sender, "&c- &f" + args[3]);
            }
            case "prefix" -> {
                if (args.length < 4) return;
                PermGroup g = plugin.getCache().getGroup(name);
                if (g == null) { msg(sender, "&cNicht gefunden!"); return; }
                String newPrefix = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                g.setPrefix(newPrefix);
                plugin.saveGroupsToConfig();
                Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                sender.sendMessage(Txt.parse(plugin.getPrefix() + "&aPrefix: " + newPrefix));
            }
            case "suffix" -> {
                if (args.length < 4) return;
                PermGroup g = plugin.getCache().getGroup(name);
                if (g == null) return;
                g.setSuffix(String.join(" ", Arrays.copyOfRange(args, 3, args.length)));
                plugin.saveGroupsToConfig();
                Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                msg(sender, "&aSuffix gesetzt.");
            }
            case "color", "farbe" -> {
                if (args.length < 4) return;
                PermGroup g = plugin.getCache().getGroup(name);
                if (g == null) return;
                g.setColor(args[3]);
                plugin.saveGroupsToConfig();
                Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                msg(sender, "&aFarbe gesetzt.");
            }
            case "weight" -> {
                if (args.length < 4) return;
                PermGroup g = plugin.getCache().getGroup(name);
                if (g == null) return;
                try { g.setWeight(Integer.parseInt(args[3])); plugin.saveGroupsToConfig(); }
                catch (NumberFormatException ex) { msg(sender, "&cUngültige Zahl!"); return; }
                msg(sender, "&aWeight: &f" + args[3]);
            }
            case "info" -> {
                PermGroup g = plugin.getCache().getGroup(name);
                if (g == null) { msg(sender, "&cNicht gefunden!"); return; }
                sender.sendMessage(Txt.parse("&6═══ " + g.getPrefix() + g.getColor() + g.getName() + " &6═══"));
                sender.sendMessage(Txt.parse("&7Weight: &f" + g.getWeight() + "  &7Default: &f" + g.isDefault()));
                sender.sendMessage(Txt.parse("&7Prefix: &f'" + g.getPrefix() + "&f'"));
                sender.sendMessage(Txt.parse("&7Color: &f'" + g.getColor() + "&f'"));
                sender.sendMessage(Txt.parse("&7Erbt: &f" + g.getInheritedGroups()));
                sender.sendMessage(Txt.parse("&7Permissions:"));
                g.getPermissions().forEach(p -> sender.sendMessage(Txt.parse("  &f- " + p)));
            }
            case "list" -> {
                sender.sendMessage(Txt.parse("&6═══ Gruppen ═══"));
                plugin.getCache().getAllGroups().values().stream().sorted().forEach(g ->
                    sender.sendMessage(Txt.parse(g.getPrefix() + g.getColor() + g.getName() +
                        " &7(W:" + g.getWeight() + ")")));
            }
            default -> showHelp(sender);
        }
    }

    private void handleUser(CommandSender sender, String[] args) {
        if (args.length < 3) { showHelp(sender); return; }
        String action = args[1].toLowerCase(), playerName = args[2];

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            UUID uuid = resolveUuid(playerName);
            if (uuid == null) { msg(sender, "&cSpieler nicht gefunden!"); return; }
            PermPlayer pp = plugin.getCache().loadPlayer(uuid);

            switch (action) {
                case "addgroup" -> {
                    if (args.length < 4) return;
                    pp.addGroup(args[3]);
                    Bukkit.getScheduler().runTask(plugin, () -> plugin.syncPlayer(pp));
                    msg(sender, "&a" + playerName + " &7→ &f" + args[3]);
                }
                case "removegroup" -> {
                    if (args.length < 4) return;
                    pp.removeGroup(args[3]);
                    Bukkit.getScheduler().runTask(plugin, () -> plugin.syncPlayer(pp));
                    msg(sender, "&c" + playerName + " &7← &f" + args[3]);
                }
                case "addperm" -> {
                    if (args.length < 4) return;
                    pp.getExtraPermissions().add(args[3]);
                    Bukkit.getScheduler().runTask(plugin, () -> plugin.syncPlayer(pp));
                    msg(sender, "&a" + playerName + " &7+ &f" + args[3]);
                }
                case "removeperm" -> {
                    if (args.length < 4) return;
                    pp.getExtraPermissions().remove(args[3]);
                    Bukkit.getScheduler().runTask(plugin, () -> plugin.syncPlayer(pp));
                    msg(sender, "&c" + playerName + " &7- &f" + args[3]);
                }
                case "info" -> {
                    sender.sendMessage(Txt.parse("&6═══ " + pp.getName() + " &6═══"));
                    sender.sendMessage(Txt.parse("&7UUID: &f" + uuid));
                    sender.sendMessage(Txt.parse("&7Gruppen: &f" + pp.getGroups()));
                    sender.sendMessage(Txt.parse("&7Extra: &f" + pp.getExtraPermissions()));
                }
                default -> showHelp(sender);
            }
        });
    }

    private UUID resolveUuid(String name) {
        Player online = Bukkit.getPlayer(name);
        if (online != null) return online.getUniqueId();
        if (plugin.getStorage() != null) {
            PermPlayer found = plugin.getStorage().loadByName(name).join();
            if (found != null) return found.getUuid();
        }
        OfflinePlayer off = Bukkit.getOfflinePlayer(name);
        if (off.hasPlayedBefore()) return off.getUniqueId();
        return null;
    }

    private void showHelp(CommandSender sender) {
        sender.sendMessage(Txt.parse("&6═══ NavePerms Hilfe ═══"));
        sender.sendMessage(Txt.parse("&e/np &7— Hauptmenü (GUI)"));
        sender.sendMessage(Txt.parse("&e/np groups &7— Gruppen-GUI"));
        sender.sendMessage(Txt.parse("&e/np search <name> &7— Spieler suchen"));
        sender.sendMessage(Txt.parse("&e/np group <action> <name> [args]"));
        sender.sendMessage(Txt.parse("&7  Actions: create, delete, info, list,"));
        sender.sendMessage(Txt.parse("&7           addperm, removeperm, prefix, suffix, color, weight"));
        sender.sendMessage(Txt.parse("&e/np user <action> <name> [args]"));
        sender.sendMessage(Txt.parse("&7  Actions: addgroup, removegroup, addperm, removeperm, info"));
        sender.sendMessage(Txt.parse("&e/np reload | save | info"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!canUse(sender)) return List.of();
        List<String> c = new ArrayList<>();
        if (args.length == 1) c.addAll(List.of("search", "groups", "group", "user", "reload", "save", "info", "help"));
        else if (args.length == 2 && args[0].equalsIgnoreCase("group"))
            c.addAll(List.of("create", "delete", "addperm", "removeperm", "prefix", "suffix", "color", "weight", "info", "list"));
        else if (args.length == 2 && args[0].equalsIgnoreCase("user"))
            c.addAll(List.of("addgroup", "removegroup", "addperm", "removeperm", "info"));
        else if (args.length == 3 && args[0].equalsIgnoreCase("group")) c.addAll(plugin.getCache().getAllGroups().keySet());
        else if (args.length == 3 && args[0].equalsIgnoreCase("user")) Bukkit.getOnlinePlayers().forEach(p -> c.add(p.getName()));
        else if (args.length == 4 && args[0].equalsIgnoreCase("user")
            && (args[1].equalsIgnoreCase("addgroup") || args[1].equalsIgnoreCase("removegroup")))
            c.addAll(plugin.getCache().getAllGroups().keySet());
        return c.stream().filter(s -> s.toLowerCase().startsWith(args[args.length - 1].toLowerCase())).collect(Collectors.toList());
    }
}
