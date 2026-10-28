package de.nave.perms.cache;

import de.nave.perms.model.PermGroup;
import de.nave.perms.model.PermPlayer;
import de.nave.perms.storage.MySQLStorage;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PermCache {
    private final MySQLStorage storage;
    private final String server;
    private final ConcurrentHashMap<String, PermGroup> groups = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, PermPlayer> players = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Set<String>> resolved = new ConcurrentHashMap<>();

    public PermCache(MySQLStorage storage, String server) {
        this.storage = storage; this.server = server;
    }

    public void setGroups(Map<String, PermGroup> g) { groups.clear(); groups.putAll(g); }

    public PermGroup getGroup(String n) { return groups.get(n.toLowerCase()); }
    public PermGroup getOrCreate(String n) { return groups.computeIfAbsent(n.toLowerCase(), PermGroup::new); }
    public void putGroup(PermGroup g) { groups.put(g.getName(), g); invalidateGroupUsers(g.getName()); }
    public void removeGroup(String n) { groups.remove(n.toLowerCase()); invalidateGroupUsers(n.toLowerCase()); }
    public Map<String, PermGroup> getAllGroups() { return Collections.unmodifiableMap(groups); }
    public PermGroup getDefaultGroup() { return groups.values().stream().filter(PermGroup::isDefault).findFirst().orElse(null); }

    public PermPlayer getPlayer(UUID u) { return players.get(u); }

    public PermPlayer loadPlayer(UUID u) {
        PermPlayer c = players.get(u);
        if (c != null) return c;
        PermPlayer p = (storage != null) ? storage.loadPlayer(u).join() : null;
        if (p == null) {
            p = new PermPlayer(u);
            PermGroup def = getDefaultGroup();
            if (def != null) p.addGroup(def.getName());
        }
        players.put(u, p);
        return p;
    }

    public void savePlayer(PermPlayer p) {
        players.put(p.getUuid(), p);
        resolved.remove(p.getUuid());
        if (storage != null) storage.savePlayer(p);
    }

    public void unloadPlayer(UUID u) {
        PermPlayer p = players.remove(u);
        resolved.remove(u);
        if (p != null && storage != null) storage.savePlayer(p);
    }

    /**
     * Spielerdaten direkt im Cache aktualisieren (von anderem Server empfangen).
     * Kein MySQL-Zugriff nötig - die Daten kommen frisch via Plugin-Message.
     */
    public void updateFromSync(PermPlayer p) {
        players.put(p.getUuid(), p);
        resolved.remove(p.getUuid());
    }

    /**
     * Spielerdaten immer frisch aus MySQL laden (Cache wird überschrieben).
     * Wird beim Server-Join verwendet damit immer die neuesten Daten geladen werden.
     */
    public void preload(UUID u) {
        PermPlayer p = (storage != null) ? storage.loadPlayer(u).join() : null;
        if (p == null) {
            // Nur neuen Spieler erstellen wenn er nicht schon gecacht ist
            PermPlayer existing = players.get(u);
            if (existing != null) return;
            p = new PermPlayer(u);
            PermGroup def = getDefaultGroup();
            if (def != null) p.addGroup(def.getName());
        }
        players.put(u, p);
        resolved.put(u, p.getEffectivePermissions(groups, server));
    }

    public boolean hasPermission(UUID u, String perm) {
        Set<String> s = resolved.computeIfAbsent(u, id -> {
            PermPlayer p = players.get(id);
            return p != null ? p.getEffectivePermissions(groups, server) : Set.of();
        });
        if (s.contains(perm) || s.contains("*")) return true;
        if (s.contains("-" + perm)) return false;
        String[] parts = perm.split("\\.");
        StringBuilder w = new StringBuilder();
        for (int i = 0; i < parts.length - 1; i++) {
            if (i > 0) w.append(".");
            w.append(parts[i]);
            if (s.contains(w + ".*")) return true;
        }
        return false;
    }

    public void invalidate(UUID u) { players.remove(u); resolved.remove(u); }
    public void invalidateAll() { players.clear(); resolved.clear(); }
    private void invalidateGroupUsers(String g) {
        players.forEach((u, p) -> { if (p.hasGroup(g)) resolved.remove(u); });
    }

    public int groupCount() { return groups.size(); }
    public int playerCount() { return players.size(); }
}
