package de.nave.perms.gui;

import de.nave.perms.NavePerms;
import de.nave.perms.model.PermGroup;
import de.nave.perms.model.PermPlayer;
import de.nave.perms.util.Txt;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * GUI mit &-Codes als Format.
 * Views:
 *   MAIN / PLAYERS / PLAYER / PLAYER_PERMS / GROUPS / GROUP / GROUP_PERMS / GROUP_INHERIT
 */
public class PermGUI implements Listener {

    private final NavePerms plugin;
    private final Map<UUID, GUISession> sessions = new ConcurrentHashMap<>();

    private static class GUISession {
        String view = "main";
        int page = 0;
        String searchFilter = "";
        UUID targetPlayer = null;
        String targetGroup = null;
        List<PermPlayer> cachedPlayers = new ArrayList<>();
    }

    private static final String T_MAIN     = "§8NavePerms §7» §6Hauptmenü";
    private static final String T_PLAYERS  = "§8NavePerms §7» §fSpieler";
    private static final String T_PLAYER   = "§8NavePerms §7» §e";
    private static final String T_PPERMS   = "§8NavePerms §7» §dPerms §7» §e";
    private static final String T_GROUPS   = "§8NavePerms §7» §bGruppen";
    private static final String T_GROUP    = "§8NavePerms §7» §b» §e";
    private static final String T_GPERMS   = "§8NavePerms §7» §bPerms §7» §e";
    private static final String T_GINHERIT = "§8NavePerms §7» §bErbt §7» §e";

    public PermGUI(NavePerms plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    private GUISession session(Player admin) {
        return sessions.computeIfAbsent(admin.getUniqueId(), k -> new GUISession());
    }

    // ══════════════════════════════════════════════════════════════
    // HAUPTMENÜ
    // ══════════════════════════════════════════════════════════════

    public void openMain(Player admin) {
        GUISession s = session(admin); s.view = "main";
        Inventory inv = Bukkit.createInventory(null, 27, T_MAIN);
        Material border = borderMat();
        for (int i = 0; i < 27; i++) inv.setItem(i, make(border, " "));

        inv.setItem(11, make(Material.PLAYER_HEAD, "&eSpieler verwalten",
            "&7Spieler durchsuchen,", "&7Gruppen und Perms zuweisen",
            "&7Online: &f" + Bukkit.getOnlinePlayers().size()));

        inv.setItem(13, make(Material.BOOKSHELF, "&bGruppen verwalten",
            "&7Erstellen, löschen, bearbeiten",
            "&7Gruppen: &f" + plugin.getCache().groupCount()));

        inv.setItem(15, make(Material.NETHER_STAR, "&6Server-Info",
            "&7Server: &f" + plugin.getServerName(),
            "&7MySQL: " + (plugin.getStorage() != null ? "&aaktiv" : "&cdeaktiviert"),
            "&7Cache: &f" + plugin.getCache().playerCount() + " Spieler"));

        admin.openInventory(inv);
    }

    // ══════════════════════════════════════════════════════════════
    // SPIELER-BROWSER
    // ══════════════════════════════════════════════════════════════

    public void openPlayerBrowser(Player admin) { openPlayerBrowser(admin, 0, ""); }

    public void openPlayerBrowser(Player admin, int page, String search) {
        GUISession s = session(admin);
        s.view = "players"; s.page = page; s.searchFilter = search;

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<PermPlayer> all = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                PermPlayer pp = plugin.getCache().loadPlayer(p.getUniqueId());
                pp.setName(p.getName());
                all.add(pp);
            }
            if (plugin.getStorage() != null) {
                List<PermPlayer> db = plugin.getStorage().loadAllPlayers().join();
                Set<UUID> online = Bukkit.getOnlinePlayers().stream()
                    .map(Player::getUniqueId).collect(Collectors.toSet());
                for (PermPlayer pp : db) if (!online.contains(pp.getUuid())) all.add(pp);
            }
            if (!search.isEmpty()) {
                String q = search.toLowerCase();
                all = all.stream().filter(p -> p.getName() != null && p.getName().toLowerCase().contains(q))
                    .collect(Collectors.toList());
            }
            s.cachedPlayers = all;
            Bukkit.getScheduler().runTask(plugin, () -> buildPlayerBrowser(admin, s));
        });
    }

    private void buildPlayerBrowser(Player admin, GUISession s) {
        Inventory inv = Bukkit.createInventory(null, 54, T_PLAYERS);
        List<PermPlayer> players = s.cachedPlayers;
        int perPage = 28;
        int start = s.page * perPage;
        int totalPages = Math.max(1, (int) Math.ceil(players.size() / (double) perPage));

        Material border = borderMat();
        Material filler = fillerMat();

        for (int i = 0; i < 9; i++) inv.setItem(i, make(border, " "));
        inv.setItem(8, make(Material.OAK_SIGN, "&e🔍 Suche",
            "&7Klick: Spielername eingeben",
            s.searchFilter.isEmpty() ? "&8Kein Filter" : "&aFilter: " + s.searchFilter,
            "&cShift-Klick: Filter zurücksetzen"));

        int[] slots = {10,11,12,13,14,15,16, 19,20,21,22,23,24,25,
                       28,29,30,31,32,33,34, 37,38,39,40,41,42,43};
        for (int i = 0; i < slots.length; i++) {
            int idx = start + i;
            if (idx < players.size()) inv.setItem(slots[i], playerHead(players.get(idx)));
            else inv.setItem(slots[i], make(filler, " "));
        }

        for (int row = 1; row < 5; row++) {
            inv.setItem(row * 9, make(border, " "));
            inv.setItem(row * 9 + 8, make(border, " "));
        }
        for (int i = 45; i < 54; i++) inv.setItem(i, make(border, " "));

        inv.setItem(45, make(Material.BARRIER, "&c← Hauptmenü"));
        if (s.page > 0) inv.setItem(46, make(Material.ARROW, "&e← Seite " + s.page));
        inv.setItem(49, make(Material.BOOK, "&6Seite " + (s.page + 1) + "/" + totalPages,
            "&7" + players.size() + " Spieler"));
        if (s.page < totalPages - 1) inv.setItem(53, make(Material.ARROW, "&eSeite " + (s.page + 2) + " →"));

        admin.openInventory(inv);
    }

    private ItemStack playerHead(PermPlayer pp) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(pp.getUuid()));
        boolean online = Bukkit.getPlayer(pp.getUuid()) != null;

        PermGroup primary = pp.getPrimaryGroup(plugin.getCache().getAllGroups());
        String groupName = primary != null ? primary.getName() : "default";
        String prefix = primary != null ? primary.getPrefix() : "";
        String color = primary != null ? primary.getColor() : "&7";
        String name = pp.getName() != null ? pp.getName() : pp.getUuid().toString().substring(0, 8);

        meta.displayName(Txt.parse(color + name));

        List<Component> lore = new ArrayList<>();
        lore.add(Txt.parse(online ? "&a● Online" : "&c● Offline"));
        lore.add(Txt.parse("&7Rang: " + prefix + color + groupName));
        lore.add(Txt.parse("&7Gruppen: &f" + String.join(", ", pp.getGroups())));
        lore.add(Txt.parse("&7Extra-Perms: &f" + pp.getExtraPermissions().size()));
        lore.add(Component.empty());
        lore.add(Txt.parse("&eLinksklick &7→ Gruppen"));
        lore.add(Txt.parse("&bRechtsklick &7→ Permissions"));
        meta.lore(lore);
        head.setItemMeta(meta);
        return head;
    }

    // ══════════════════════════════════════════════════════════════
    // SPIELER-DETAIL
    // ══════════════════════════════════════════════════════════════

    public void openPlayerGroups(Player admin, UUID target) {
        GUISession s = session(admin); s.view = "player"; s.targetPlayer = target;
        PermPlayer pp = plugin.getCache().loadPlayer(target);
        String name = pp.getName() != null ? pp.getName() : target.toString().substring(0, 8);

        Inventory inv = Bukkit.createInventory(null, 54, T_PLAYER + name);
        Material border = borderMat();
        for (int i = 0; i < 9; i++) inv.setItem(i, make(border, " "));
        inv.setItem(4, make(Material.PLAYER_HEAD, "&6Gruppen: &f" + name));

        int slot = 10;
        for (PermGroup g : plugin.getCache().getAllGroups().values().stream().sorted().toList()) {
            if (slot >= 44) break;
            if (slot % 9 == 0 || slot % 9 == 8) { slot++; continue; }
            boolean has = pp.hasGroup(g.getName());
            Material mat = has ? Material.LIME_CONCRETE : Material.RED_CONCRETE;
            inv.setItem(slot, make(mat, g.getPrefix() + g.getColor() + g.getName(),
                has ? "&a✔ Aktiv" : "&c✖ Inaktiv",
                "&7Weight: &f" + g.getWeight(),
                "&7Perms: &f" + g.getPermissions().size(),
                "",
                has ? "&cKlick = Entfernen" : "&aKlick = Hinzufügen"));
            slot++;
        }

        for (int i = 45; i < 54; i++) inv.setItem(i, make(border, " "));
        inv.setItem(45, make(Material.ARROW, "&e← Spielerliste"));
        inv.setItem(49, make(Material.ENCHANTED_BOOK, "&bPermissions anzeigen"));
        admin.openInventory(inv);
    }

    public void openPlayerPerms(Player admin, UUID target) {
        GUISession s = session(admin); s.view = "player_perms"; s.targetPlayer = target;
        PermPlayer pp = plugin.getCache().loadPlayer(target);
        String name = pp.getName() != null ? pp.getName() : target.toString().substring(0, 8);

        Inventory inv = Bukkit.createInventory(null, 54, T_PPERMS + name);
        Material border = borderMat();
        for (int i = 0; i < 9; i++) inv.setItem(i, make(border, " "));
        inv.setItem(4, make(Material.ENCHANTED_BOOK, "&6Permissions: &f" + name));

        int slot = 10;
        for (String perm : pp.getExtraPermissions()) {
            if (slot >= 44) break;
            if (slot % 9 == 0 || slot % 9 == 8) { slot++; continue; }
            inv.setItem(slot, make(Material.PAPER, "&f" + perm, "&cKlick = Entfernen"));
            slot++;
        }

        for (int i = 45; i < 54; i++) inv.setItem(i, make(border, " "));
        inv.setItem(45, make(Material.ARROW, "&e← Zurück"));
        inv.setItem(49, make(Material.WRITABLE_BOOK, "&a+ Permission hinzufügen"));
        admin.openInventory(inv);
    }

    // ══════════════════════════════════════════════════════════════
    // GRUPPEN-LISTE
    // ══════════════════════════════════════════════════════════════

    public void openGroupsList(Player admin) {
        GUISession s = session(admin); s.view = "groups";
        Inventory inv = Bukkit.createInventory(null, 54, T_GROUPS);
        Material border = borderMat();

        for (int i = 0; i < 9; i++) inv.setItem(i, make(border, " "));
        inv.setItem(4, make(Material.BOOKSHELF, "&bGruppen-Übersicht",
            "&7Alle definierten Gruppen"));

        int slot = 10;
        for (PermGroup g : plugin.getCache().getAllGroups().values().stream().sorted().toList()) {
            if (slot >= 44) break;
            if (slot % 9 == 0 || slot % 9 == 8) { slot++; continue; }
            Material mat = g.isDefault() ? Material.LIME_CONCRETE : Material.LIGHT_BLUE_CONCRETE;
            inv.setItem(slot, make(mat, g.getPrefix() + g.getColor() + g.getName(),
                "&7Weight: &f" + g.getWeight(),
                "&7Default: " + (g.isDefault() ? "&aJa" : "&cNein"),
                "&7Perms: &f" + g.getPermissions().size(),
                "&7Erbt von: &f" + (g.getInheritedGroups().isEmpty() ? "-" : String.join(", ", g.getInheritedGroups())),
                "",
                "&eLinksklick &7→ Bearbeiten",
                "&cShift-Rechtsklick &7→ Löschen"));
            slot++;
        }

        for (int i = 45; i < 54; i++) inv.setItem(i, make(border, " "));
        inv.setItem(45, make(Material.BARRIER, "&c← Hauptmenü"));
        inv.setItem(49, make(Material.EMERALD, "&a+ Neue Gruppe erstellen"));
        admin.openInventory(inv);
    }

    // ══════════════════════════════════════════════════════════════
    // GRUPPEN-DETAIL
    // ══════════════════════════════════════════════════════════════

    public void openGroupDetail(Player admin, String groupName) {
        GUISession s = session(admin); s.view = "group"; s.targetGroup = groupName;
        PermGroup g = plugin.getCache().getGroup(groupName);
        if (g == null) { openGroupsList(admin); return; }

        Inventory inv = Bukkit.createInventory(null, 54, T_GROUP + g.getName());
        Material border = borderMat();
        for (int i = 0; i < 9; i++) inv.setItem(i, make(border, " "));
        inv.setItem(4, make(Material.BOOK, g.getPrefix() + g.getColor() + g.getName()));

        // Prefix bearbeiten
        inv.setItem(10, make(Material.NAME_TAG, "&ePrefix",
            "&7Aktuell: &f'" + g.getPrefix() + "&f'",
            "&7Vorschau: " + g.getPrefix() + g.getColor() + g.getName(),
            "",
            "&aKlick &7→ Ändern (im Chat eingeben)",
            "&8Beispiel: &4[Owner] "));

        // Suffix
        inv.setItem(11, make(Material.NAME_TAG, "&eSuffix",
            "&7Aktuell: &f'" + (g.getSuffix().isEmpty() ? "-" : g.getSuffix()) + "&f'",
            "",
            "&aKlick &7→ Ändern",
            "&8Beispiel: &7[Spender]"));

        // Farbe
        inv.setItem(12, make(Material.INK_SAC, "&eFarbe",
            "&7Aktuell: &f'" + g.getColor() + "&f' = " + g.getColor() + "Beispielname",
            "",
            "&aKlick &7→ Ändern",
            "&8Beispiele: &c&4 &e&6 &a&2 &b&3",
            "&8Hex: &f&#ff6600"));

        // Weight
        inv.setItem(13, make(Material.GOLD_INGOT, "&eWeight &7(Rang-Priorität)",
            "&7Aktuell: &f" + g.getWeight(),
            "&7Höher = wichtigere Gruppe",
            "",
            "&aLinksklick: +1  &cRechtsklick: -1",
            "&bShift-Klick &7→ Wert eingeben"));

        // Default-Flag
        inv.setItem(14, make(g.isDefault() ? Material.LIME_DYE : Material.GRAY_DYE,
            "&eDefault-Gruppe",
            "&7Aktuell: " + (g.isDefault() ? "&aJa" : "&cNein"),
            "&7Default = jeder neue Spieler bekommt sie",
            "",
            "&aKlick &7→ Umschalten"));

        // Permissions
        inv.setItem(21, make(Material.ENCHANTED_BOOK, "&bPermissions verwalten",
            "&7Anzahl: &f" + g.getPermissions().size(),
            "",
            "&aKlick &7→ Permissions-Menü"));

        // Vererbung
        inv.setItem(23, make(Material.CHAIN, "&bVererbung verwalten",
            "&7Erbt von: &f" + (g.getInheritedGroups().isEmpty() ? "-" : String.join(", ", g.getInheritedGroups())),
            "",
            "&aKlick &7→ Erbung-Menü"));

        // Löschen
        inv.setItem(40, make(Material.TNT, "&cGruppe löschen",
            "&7Entfernt die Gruppe permanent!",
            "",
            "&cShift-Rechtsklick &7zum Bestätigen"));

        for (int i = 45; i < 54; i++) inv.setItem(i, make(border, " "));
        inv.setItem(45, make(Material.ARROW, "&e← Gruppenliste"));
        admin.openInventory(inv);
    }

    // ══════════════════════════════════════════════════════════════
    // GRUPPEN-PERMS
    // ══════════════════════════════════════════════════════════════

    public void openGroupPerms(Player admin, String groupName) {
        GUISession s = session(admin); s.view = "group_perms"; s.targetGroup = groupName;
        PermGroup g = plugin.getCache().getGroup(groupName);
        if (g == null) { openGroupsList(admin); return; }

        Inventory inv = Bukkit.createInventory(null, 54, T_GPERMS + g.getName());
        Material border = borderMat();
        for (int i = 0; i < 9; i++) inv.setItem(i, make(border, " "));
        inv.setItem(4, make(Material.ENCHANTED_BOOK, "&bPermissions: &f" + g.getName()));

        int slot = 10;
        for (String perm : g.getPermissions()) {
            if (slot >= 44) break;
            if (slot % 9 == 0 || slot % 9 == 8) { slot++; continue; }
            inv.setItem(slot, make(Material.PAPER, "&f" + perm, "&cKlick = Entfernen"));
            slot++;
        }

        for (int i = 45; i < 54; i++) inv.setItem(i, make(border, " "));
        inv.setItem(45, make(Material.ARROW, "&e← Gruppen-Detail"));
        inv.setItem(49, make(Material.WRITABLE_BOOK, "&a+ Permission hinzufügen"));
        admin.openInventory(inv);
    }

    public void openGroupInherit(Player admin, String groupName) {
        GUISession s = session(admin); s.view = "group_inherit"; s.targetGroup = groupName;
        PermGroup g = plugin.getCache().getGroup(groupName);
        if (g == null) { openGroupsList(admin); return; }

        Inventory inv = Bukkit.createInventory(null, 54, T_GINHERIT + g.getName());
        Material border = borderMat();
        for (int i = 0; i < 9; i++) inv.setItem(i, make(border, " "));
        inv.setItem(4, make(Material.CHAIN, "&bVererbung: &f" + g.getName()));

        int slot = 10;
        for (PermGroup other : plugin.getCache().getAllGroups().values().stream().sorted().toList()) {
            if (slot >= 44) break;
            if (slot % 9 == 0 || slot % 9 == 8) { slot++; continue; }
            if (other.getName().equals(g.getName())) continue;

            boolean inherits = g.getInheritedGroups().contains(other.getName());
            Material mat = inherits ? Material.LIME_CONCRETE : Material.RED_CONCRETE;
            inv.setItem(slot, make(mat, other.getPrefix() + other.getColor() + other.getName(),
                inherits ? "&a✔ Wird vererbt" : "&c✖ Nicht vererbt",
                "&7Perms: &f" + other.getPermissions().size(),
                "", inherits ? "&cKlick = Entfernen" : "&aKlick = Hinzufügen"));
            slot++;
        }

        for (int i = 45; i < 54; i++) inv.setItem(i, make(border, " "));
        inv.setItem(45, make(Material.ARROW, "&e← Gruppen-Detail"));
        admin.openInventory(inv);
    }

    // ══════════════════════════════════════════════════════════════
    // CLICK HANDLER
    // ══════════════════════════════════════════════════════════════

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player admin)) return;
        String title = e.getView().getTitle();
        if (!title.startsWith("§8NavePerms")) return;
        e.setCancelled(true);

        GUISession s = sessions.get(admin.getUniqueId());
        if (s == null) return;
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= e.getInventory().getSize()) return;
        ItemStack clicked = e.getCurrentItem();

        // HAUPTMENÜ
        if (title.equals(T_MAIN)) {
            if (slot == 11) openPlayerBrowser(admin);
            else if (slot == 13) openGroupsList(admin);
            return;
        }

        // SPIELER-BROWSER
        if (title.equals(T_PLAYERS)) {
            if (slot == 45) { openMain(admin); return; }
            if (slot == 8) {
                if (e.isShiftClick()) openPlayerBrowser(admin, 0, "");
                else {
                    admin.closeInventory();
                    tell(admin, "&eSpielername im Chat eingeben:");
                    plugin.getChatInput().awaitInput(admin, input -> openPlayerBrowser(admin, 0, input));
                }
                return;
            }
            if (slot == 46 && s.page > 0) { openPlayerBrowser(admin, s.page - 1, s.searchFilter); return; }
            if (slot == 53) { openPlayerBrowser(admin, s.page + 1, s.searchFilter); return; }
            if (clicked != null && clicked.getType() == Material.PLAYER_HEAD) {
                SkullMeta meta = (SkullMeta) clicked.getItemMeta();
                if (meta.getOwningPlayer() != null) {
                    UUID uuid = meta.getOwningPlayer().getUniqueId();
                    if (e.isRightClick()) openPlayerPerms(admin, uuid);
                    else openPlayerGroups(admin, uuid);
                }
            }
            return;
        }

        // SPIELER-DETAIL (Gruppen)
        if (title.startsWith(T_PLAYER) && !title.startsWith(T_PPERMS) && s.view.equals("player")) {
            if (slot == 45) { openPlayerBrowser(admin, s.page, s.searchFilter); return; }
            if (slot == 49) { openPlayerPerms(admin, s.targetPlayer); return; }
            if (clicked == null) return;
            if (clicked.getType() != Material.LIME_CONCRETE && clicked.getType() != Material.RED_CONCRETE) return;

            String gn = extractGroupName(clicked);
            if (gn == null) return;
            PermPlayer pp = plugin.getCache().loadPlayer(s.targetPlayer);
            if (pp.hasGroup(gn)) {
                pp.removeGroup(gn);
                tell(admin, "&c" + pp.getName() + " &7← " + gn);
            } else {
                pp.addGroup(gn);
                tell(admin, "&a" + pp.getName() + " &7→ " + gn);
            }
            plugin.syncPlayer(pp);
            openPlayerGroups(admin, s.targetPlayer);
            return;
        }

        // SPIELER-PERMS
        if (title.startsWith(T_PPERMS)) {
            if (slot == 45) { openPlayerGroups(admin, s.targetPlayer); return; }
            if (slot == 49) {
                admin.closeInventory();
                tell(admin, "&ePermission im Chat eingeben:");
                plugin.getChatInput().awaitInput(admin, input -> {
                    PermPlayer pp = plugin.getCache().loadPlayer(s.targetPlayer);
                    pp.getExtraPermissions().add(input);
                    plugin.syncPlayer(pp);
                    tell(admin, "&a+ &f" + input);
                    openPlayerPerms(admin, s.targetPlayer);
                });
                return;
            }
            if (clicked != null && clicked.getType() == Material.PAPER && clicked.hasItemMeta()) {
                String perm = plainText(clicked.getItemMeta().displayName());
                PermPlayer pp = plugin.getCache().loadPlayer(s.targetPlayer);
                pp.getExtraPermissions().remove(perm);
                plugin.syncPlayer(pp);
                tell(admin, "&c- &f" + perm);
                openPlayerPerms(admin, s.targetPlayer);
            }
            return;
        }

        // GRUPPEN-LISTE
        if (title.equals(T_GROUPS)) {
            if (slot == 45) { openMain(admin); return; }
            if (slot == 49) {
                admin.closeInventory();
                tell(admin, "&eName der neuen Gruppe im Chat eingeben:");
                plugin.getChatInput().awaitInput(admin, input -> {
                    String name = input.toLowerCase().trim();
                    if (plugin.getCache().getGroup(name) != null) {
                        tell(admin, "&cGruppe existiert bereits!");
                        openGroupsList(admin);
                        return;
                    }
                    PermGroup newG = plugin.getCache().getOrCreate(name);
                    plugin.getCache().putGroup(newG);
                    plugin.saveGroupsToConfig();
                    tell(admin, "&aGruppe erstellt: &f" + name);
                    openGroupDetail(admin, name);
                });
                return;
            }
            if (clicked != null && (clicked.getType() == Material.LIME_CONCRETE || clicked.getType() == Material.LIGHT_BLUE_CONCRETE)) {
                String gn = extractGroupName(clicked);
                if (gn == null) return;
                if (e.getClick() == ClickType.SHIFT_RIGHT) {
                    plugin.getCache().removeGroup(gn);
                    plugin.getConfig().set("groups." + gn, null);
                    plugin.saveConfig();
                    Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                    plugin.sendSync("reload_all", "");
                    tell(admin, "&cGruppe gelöscht: &f" + gn);
                    openGroupsList(admin);
                } else {
                    openGroupDetail(admin, gn);
                }
            }
            return;
        }

        // GRUPPEN-DETAIL
        if (title.startsWith(T_GROUP) && !title.startsWith(T_GPERMS) && !title.startsWith(T_GINHERIT) && s.view.equals("group")) {
            PermGroup g = plugin.getCache().getGroup(s.targetGroup);
            if (g == null) { openGroupsList(admin); return; }

            if (slot == 45) { openGroupsList(admin); return; }
            if (slot == 21) { openGroupPerms(admin, s.targetGroup); return; }
            if (slot == 23) { openGroupInherit(admin, s.targetGroup); return; }

            // Prefix
            if (slot == 10) {
                admin.closeInventory();
                tell(admin, "&eNeuer Prefix (mit &-Codes, z.B. &4[Owner] ):");
                tell(admin, "&7Aktueller Wert: &f'" + g.getPrefix() + "&f'");
                tell(admin, "&7Zum Abbrechen 'cancel' schreiben.");
                plugin.getChatInput().awaitInput(admin, input -> {
                    g.setPrefix(input);
                    plugin.saveGroupsToConfig();
                    Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                    tell(admin, "&aPrefix gesetzt: " + input);
                    openGroupDetail(admin, s.targetGroup);
                });
                return;
            }
            // Suffix
            if (slot == 11) {
                admin.closeInventory();
                tell(admin, "&eNeuer Suffix (mit &-Codes, oder leer):");
                tell(admin, "&7Für leeren Suffix: '-' eingeben");
                plugin.getChatInput().awaitInput(admin, input -> {
                    g.setSuffix(input.equals("-") ? "" : input);
                    plugin.saveGroupsToConfig();
                    Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                    tell(admin, "&aSuffix gesetzt.");
                    openGroupDetail(admin, s.targetGroup);
                });
                return;
            }
            // Farbe
            if (slot == 12) {
                admin.closeInventory();
                tell(admin, "&eNeue Farbe (nur &-Code, z.B. &c, &6, &a):");
                tell(admin, "&7Hex: &f&#ff6600 (6-stelliger Hex-Code)");
                plugin.getChatInput().awaitInput(admin, input -> {
                    g.setColor(input);
                    plugin.saveGroupsToConfig();
                    Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                    tell(admin, "&aFarbe gesetzt: " + input + "Beispielname");
                    openGroupDetail(admin, s.targetGroup);
                });
                return;
            }
            // Weight
            if (slot == 13) {
                if (e.isShiftClick()) {
                    admin.closeInventory();
                    tell(admin, "&eNeues Weight (Zahl, höher = wichtiger):");
                    plugin.getChatInput().awaitInput(admin, input -> {
                        try { g.setWeight(Integer.parseInt(input.trim())); plugin.saveGroupsToConfig(); }
                        catch (NumberFormatException ex) { tell(admin, "&cUngültige Zahl!"); }
                        openGroupDetail(admin, s.targetGroup);
                    });
                } else {
                    g.setWeight(g.getWeight() + (e.isRightClick() ? -1 : 1));
                    plugin.saveGroupsToConfig();
                    openGroupDetail(admin, s.targetGroup);
                }
                return;
            }
            // Default
            if (slot == 14) {
                g.setDefault(!g.isDefault());
                plugin.saveGroupsToConfig();
                openGroupDetail(admin, s.targetGroup);
                return;
            }
            // Löschen
            if (slot == 40 && e.getClick() == ClickType.SHIFT_RIGHT) {
                plugin.getCache().removeGroup(s.targetGroup);
                plugin.getConfig().set("groups." + s.targetGroup, null);
                plugin.saveConfig();
                Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                plugin.sendSync("reload_all", "");
                tell(admin, "&cGruppe gelöscht: &f" + s.targetGroup);
                openGroupsList(admin);
            }
            return;
        }

        // GRUPPEN-PERMS
        if (title.startsWith(T_GPERMS)) {
            PermGroup g = plugin.getCache().getGroup(s.targetGroup);
            if (g == null) { openGroupsList(admin); return; }
            if (slot == 45) { openGroupDetail(admin, s.targetGroup); return; }
            if (slot == 49) {
                admin.closeInventory();
                tell(admin, "&ePermission im Chat eingeben (z.B. nave.fly oder * ):");
                plugin.getChatInput().awaitInput(admin, input -> {
                    g.getPermissions().add(input.trim());
                    plugin.getCache().putGroup(g);
                    plugin.saveGroupsToConfig();
                    Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                    tell(admin, "&a+ &f" + input);
                    openGroupPerms(admin, s.targetGroup);
                });
                return;
            }
            if (clicked != null && clicked.getType() == Material.PAPER && clicked.hasItemMeta()) {
                String perm = plainText(clicked.getItemMeta().displayName());
                g.getPermissions().remove(perm);
                plugin.getCache().putGroup(g);
                plugin.saveGroupsToConfig();
                Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                tell(admin, "&c- &f" + perm);
                openGroupPerms(admin, s.targetGroup);
            }
            return;
        }

        // GRUPPEN-VERERBUNG
        if (title.startsWith(T_GINHERIT)) {
            PermGroup g = plugin.getCache().getGroup(s.targetGroup);
            if (g == null) { openGroupsList(admin); return; }
            if (slot == 45) { openGroupDetail(admin, s.targetGroup); return; }
            if (clicked != null && (clicked.getType() == Material.LIME_CONCRETE || clicked.getType() == Material.RED_CONCRETE)) {
                String gn = extractGroupName(clicked);
                if (gn == null) return;
                if (g.getInheritedGroups().contains(gn)) g.getInheritedGroups().remove(gn);
                else g.getInheritedGroups().add(gn);
                plugin.getCache().putGroup(g);
                plugin.saveGroupsToConfig();
                Bukkit.getOnlinePlayers().forEach(plugin::applyPermissions);
                openGroupInherit(admin, s.targetGroup);
            }
        }
    }

    // ══════════════════════════════════════════════════════════════
    // HELPERS
    // ══════════════════════════════════════════════════════════════

    private void tell(Player p, String text) {
        p.sendMessage(Txt.parse(plugin.getPrefix() + text));
    }

    private String extractGroupName(ItemStack item) {
        if (!item.hasItemMeta() || item.getItemMeta().displayName() == null) return null;
        String plain = plainText(item.getItemMeta().displayName()).toLowerCase();
        for (PermGroup g : plugin.getCache().getAllGroups().values()) {
            if (plain.contains(g.getName())) return g.getName();
        }
        return null;
    }

    private String plainText(Component c) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(c);
    }

    private ItemStack make(Material mat, String name, String... lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Txt.parse(name));
        if (lore.length > 0) {
            List<Component> loreList = new ArrayList<>();
            for (String l : lore) {
                if (l.isEmpty()) loreList.add(Component.empty());
                else loreList.add(Txt.parse(l));
            }
            meta.lore(loreList);
        }
        item.setItemMeta(meta);
        return item;
    }

    private Material borderMat() {
        try { return Material.valueOf(plugin.getConfig().getString("gui.border", "BLACK_STAINED_GLASS_PANE")); }
        catch (Exception ex) { return Material.BLACK_STAINED_GLASS_PANE; }
    }

    private Material fillerMat() {
        try { return Material.valueOf(plugin.getConfig().getString("gui.filler", "GRAY_STAINED_GLASS_PANE")); }
        catch (Exception ex) { return Material.GRAY_STAINED_GLASS_PANE; }
    }

    public void cleanup(UUID uuid) { sessions.remove(uuid); }
}
