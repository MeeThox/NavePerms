package de.nave.perms.model;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PermPlayer {
    private final UUID uuid;
    private String name;
    private final Set<String> groups = ConcurrentHashMap.newKeySet();
    private final Set<String> extraPermissions = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> tempGroups = new ConcurrentHashMap<>();
    private final Map<String, Long> tempPermissions = new ConcurrentHashMap<>();

    public PermPlayer(UUID uuid) { this.uuid = uuid; }

    public Set<String> getEffectivePermissions(Map<String, PermGroup> allGroups, String server) {
        Set<String> eff = new HashSet<>();
        cleanExpired();
        for (String gn : groups) {
            PermGroup g = allGroups.get(gn);
            if (g != null) eff.addAll(g.getEffectivePermissions(allGroups));
        }
        for (String gn : tempGroups.keySet()) {
            PermGroup g = allGroups.get(gn);
            if (g != null) eff.addAll(g.getEffectivePermissions(allGroups));
        }
        eff.addAll(extraPermissions);
        return eff;
    }

    public PermGroup getPrimaryGroup(Map<String, PermGroup> all) {
        return groups.stream().map(all::get).filter(Objects::nonNull).sorted().findFirst().orElse(null);
    }

    public void addGroup(String g) { groups.add(g.toLowerCase()); }
    public void removeGroup(String g) { groups.remove(g.toLowerCase()); }
    public boolean hasGroup(String g) { return groups.contains(g.toLowerCase()); }
    public void addTempGroup(String g, long ms) { tempGroups.put(g.toLowerCase(), System.currentTimeMillis() + ms); groups.add(g.toLowerCase()); }
    public void addTempPerm(String p, long ms) { tempPermissions.put(p, System.currentTimeMillis() + ms); extraPermissions.add(p); }

    private void cleanExpired() {
        long now = System.currentTimeMillis();
        tempGroups.entrySet().removeIf(e -> { if (e.getValue() < now) { groups.remove(e.getKey()); return true; } return false; });
        tempPermissions.entrySet().removeIf(e -> { if (e.getValue() < now) { extraPermissions.remove(e.getKey()); return true; } return false; });
    }

    public UUID getUuid() { return uuid; }
    public String getName() { return name; }
    public void setName(String n) { name = n; }
    public Set<String> getGroups() { return groups; }
    public Set<String> getExtraPermissions() { return extraPermissions; }
    public Map<String, Long> getTempGroups() { return tempGroups; }
    public Map<String, Long> getTempPermissions() { return tempPermissions; }
}
