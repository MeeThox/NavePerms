package de.nave.perms.bungee;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Zentraler In-Memory State auf dem Bungee-Proxy.
 * Spigot-Server pushen ihre Gruppen/Spieler via Plugin-Messages hierher.
 * Das Dashboard liest aus diesem Cache.
 */
public class BungeeState {

    // group-name -> group JSON (prefix, suffix, color, weight, default, permissions, inherit)
    private final Map<String, JsonObject> groups = new ConcurrentHashMap<>();
    // uuid -> player JSON (name, groups, extraPermissions)
    private final Map<String, JsonObject> players = new ConcurrentHashMap<>();

    public void putGroup(JsonObject g) {
        if (g == null || !g.has("name")) return;
        groups.put(g.get("name").getAsString(), g);
    }

    public void putGroups(JsonArray arr) {
        groups.clear();
        for (JsonElement el : arr) {
            if (el.isJsonObject()) putGroup(el.getAsJsonObject());
        }
    }

    public void removeGroup(String name) { groups.remove(name.toLowerCase()); }

    public JsonArray groupsJson() {
        JsonArray arr = new JsonArray();
        groups.values().stream()
            .sorted((a, b) -> Integer.compare(
                b.has("weight") ? b.get("weight").getAsInt() : 0,
                a.has("weight") ? a.get("weight").getAsInt() : 0))
            .forEach(arr::add);
        return arr;
    }

    public JsonObject group(String name) { return groups.get(name.toLowerCase()); }

    public void putPlayer(JsonObject p) {
        if (p == null || !p.has("uuid")) return;
        players.put(p.get("uuid").getAsString(), p);
    }

    public void putPlayers(JsonArray arr) {
        for (JsonElement el : arr) {
            if (el.isJsonObject()) putPlayer(el.getAsJsonObject());
        }
    }

    public JsonArray playersJson() {
        JsonArray arr = new JsonArray();
        players.values().forEach(arr::add);
        return arr;
    }

    public JsonObject player(String uuid) { return players.get(uuid); }

    public int groupCount() { return groups.size(); }
    public int playerCount() { return players.size(); }

    /** Parses einen JSON-String zu einem JsonObject (defensiv). */
    public static JsonObject parseObj(String s) {
        try { return JsonParser.parseString(s).getAsJsonObject(); }
        catch (Exception e) { return null; }
    }

    public static JsonArray parseArr(String s) {
        try { return JsonParser.parseString(s).getAsJsonArray(); }
        catch (Exception e) { return null; }
    }
}
