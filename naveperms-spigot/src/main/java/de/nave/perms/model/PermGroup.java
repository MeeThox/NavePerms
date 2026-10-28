package de.nave.perms.model;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PermGroup implements Comparable<PermGroup> {
    private final String name;
    private String prefix, suffix, color;
    private int weight;
    private boolean isDefault;
    private final Set<String> permissions = ConcurrentHashMap.newKeySet();
    private final Set<String> inheritedGroups = ConcurrentHashMap.newKeySet();
    private final Map<String, Set<String>> serverPermissions = new ConcurrentHashMap<>();

    public PermGroup(String name) {
        this.name = name.toLowerCase();
        this.prefix = ""; this.suffix = ""; this.color = "&7";
        this.weight = 0; this.isDefault = false;
    }

    public Set<String> getEffectivePermissions(Map<String, PermGroup> all) {
        return getEffectivePermissions(all, null);
    }

    public Set<String> getEffectivePermissions(Map<String, PermGroup> all, String server) {
        Set<String> eff = new HashSet<>(permissions);
        if (server != null) eff.addAll(getServerPerms(server));
        Set<String> visited = new HashSet<>();
        resolve(eff, visited, all, server);
        return eff;
    }

    private void resolve(Set<String> r, Set<String> v, Map<String, PermGroup> all, String server) {
        for (String p : inheritedGroups) {
            if (v.contains(p)) continue; v.add(p);
            PermGroup pg = all.get(p);
            if (pg != null) {
                r.addAll(pg.permissions);
                if (server != null) r.addAll(pg.getServerPerms(server));
                pg.resolve(r, v, all, server);
            }
        }
    }

    public String getName() { return name; }
    public String getPrefix() { return prefix; }
    public void setPrefix(String v) { prefix = v; }
    public String getSuffix() { return suffix; }
    public void setSuffix(String v) { suffix = v; }
    public String getColor() { return color; }
    public void setColor(String v) { color = v; }
    public int getWeight() { return weight; }
    public void setWeight(int v) { weight = v; }
    public boolean isDefault() { return isDefault; }
    public void setDefault(boolean v) { isDefault = v; }
    public Set<String> getPermissions() { return permissions; }
    public Set<String> getInheritedGroups() { return inheritedGroups; }
    public Map<String, Set<String>> getServerPermissions() { return serverPermissions; }
    public Set<String> getServerPerms(String srv) { return serverPermissions.getOrDefault(srv, Set.of()); }
    public void addServerPerm(String srv, String p) { serverPermissions.computeIfAbsent(srv, k -> ConcurrentHashMap.newKeySet()).add(p); }

    @Override public int compareTo(PermGroup o) { return Integer.compare(o.weight, this.weight); }
}
