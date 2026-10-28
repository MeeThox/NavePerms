package de.nave.perms.bungee;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.Cookie;
import io.javalin.http.SameSite;
import net.md_5.bungee.api.config.ServerInfo;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public class BungeeWebServer {

    private final NavePermsBungee plugin;
    private final BungeeState state;
    private final int port;
    private final String username;
    private final String password;
    private final Logger log;
    private Javalin app;

    private final Map<String, Long> sessions = new ConcurrentHashMap<>();
    private static final long SESSION_TTL = 24 * 60 * 60 * 1000L; // 24h

    public BungeeWebServer(NavePermsBungee plugin, BungeeState state, int port,
                           String username, String password) {
        this.plugin = plugin;
        this.state = state;
        this.port = port;
        this.username = username;
        this.password = password;
        this.log = plugin.getLogger();
    }

    public void start() {
        app = Javalin.create(c -> c.showJavalinBanner = false);

        // Login
        app.post("/login", this::login);
        app.post("/logout", this::logout);
        app.get("/api/auth-check", this::authCheck);

        // Auth für API
        app.before("/api/*", this::requireAuth);

        // UI
        app.get("/", ctx -> ctx.html(Dashboard.HTML));
        app.get("/style.css", ctx -> ctx.contentType("text/css").result(Dashboard.CSS));
        app.get("/app.js", ctx -> ctx.contentType("application/javascript").result(Dashboard.JS));

        // GET
        app.get("/api/info", this::apiInfo);
        app.get("/api/groups", this::apiGroups);
        app.get("/api/players", this::apiPlayers);
        app.get("/api/servers", this::apiServers);

        // Group CRUD
        app.post("/api/groups", this::createGroup);
        app.put("/api/groups/{name}", this::updateGroup);
        app.delete("/api/groups/{name}", this::deleteGroup);

        // Group permissions
        app.post("/api/groups/{name}/permissions", this::addGroupPerm);
        app.delete("/api/groups/{name}/permissions/{perm}", this::removeGroupPerm);

        // Group inheritance
        app.post("/api/groups/{name}/inherit/{other}", this::addInherit);
        app.delete("/api/groups/{name}/inherit/{other}", this::removeInherit);

        // Player management
        app.post("/api/players/{uuid}/groups/{group}", this::addPlayerGroup);
        app.delete("/api/players/{uuid}/groups/{group}", this::removePlayerGroup);
        app.post("/api/players/{uuid}/permissions", this::addPlayerPerm);
        app.delete("/api/players/{uuid}/permissions/{perm}", this::removePlayerPerm);

        // Sync
        app.post("/api/sync", ctx -> {
            broadcast("reload_all:1");
            ctx.json(Map.of("ok", true));
        });

        app.start(port);
        log.info("[NavePerms] Dashboard: http://localhost:" + port);
    }

    public void stop() { if (app != null) app.stop(); }

    // ─── Auth ──────────────────────────────────────────

    private void login(Context ctx) {
        JsonObject body = BungeeState.parseObj(ctx.body());
        if (body == null) { ctx.status(400).json(Map.of("error", "Bad request")); return; }

        String user = body.has("username") ? body.get("username").getAsString() : "";
        String pass = body.has("password") ? body.get("password").getAsString() : "";

        if (!username.equals(user) || !password.equals(pass)) {
            ctx.status(401).json(Map.of("error", "Falsche Anmeldedaten"));
            return;
        }

        String token = UUID.randomUUID().toString();
        sessions.put(token, System.currentTimeMillis() + SESSION_TTL);

        Cookie cookie = new Cookie("np_session", token);
        cookie.setPath("/");
        cookie.setMaxAge((int) (SESSION_TTL / 1000));
        cookie.setHttpOnly(true);
        cookie.setSameSite(SameSite.STRICT);
        ctx.cookie(cookie);

        ctx.json(Map.of("ok", true));
    }

    private void logout(Context ctx) {
        String token = ctx.cookie("np_session");
        if (token != null) sessions.remove(token);

        Cookie cookie = new Cookie("np_session", "");
        cookie.setPath("/");
        cookie.setMaxAge(0);
        ctx.cookie(cookie);
        ctx.json(Map.of("ok", true));
    }

    private void authCheck(Context ctx) {
        if (isAuthenticated(ctx)) ctx.json(Map.of("authenticated", true));
        else ctx.status(401).json(Map.of("authenticated", false));
    }

    private boolean isAuthenticated(Context ctx) {
        String token = ctx.cookie("np_session");
        if (token == null) return false;
        Long expiry = sessions.get(token);
        if (expiry == null || System.currentTimeMillis() > expiry) {
            sessions.remove(token);
            return false;
        }
        return true;
    }

    private void requireAuth(Context ctx) {
        // auth-check darf ohne Login aufgerufen werden
        if (ctx.path().equals("/api/auth-check")) return;
        if (!isAuthenticated(ctx)) {
            ctx.status(401).json(Map.of("error", "Nicht eingeloggt"));
            ctx.skipRemainingHandlers();
        }
    }

    // ─── GET endpoints ─────────────────────────────────

    private void apiInfo(Context ctx) {
        int online = plugin.getProxy().getOnlineCount();
        int serverCount = plugin.getProxy().getServers().size();
        ctx.json(Map.of(
            "online", online,
            "servers", serverCount,
            "groups", state.groupCount(),
            "players", state.playerCount(),
            "version", plugin.getDescription().getVersion()
        ));
    }

    private void apiGroups(Context ctx) {
        ctx.contentType("application/json").result(state.groupsJson().toString());
    }

    private void apiPlayers(Context ctx) {
        ctx.contentType("application/json").result(state.playersJson().toString());
    }

    private void apiServers(Context ctx) {
        JsonArray arr = new JsonArray();
        for (ServerInfo s : plugin.getProxy().getServers().values()) {
            JsonObject o = new JsonObject();
            o.addProperty("name", s.getName());
            o.addProperty("address", s.getAddress().toString());
            o.addProperty("players", s.getPlayers().size());
            arr.add(o);
        }
        ctx.contentType("application/json").result(arr.toString());
    }

    // ─── Group management ──────────────────────────────

    private void createGroup(Context ctx) {
        JsonObject body = BungeeState.parseObj(ctx.body());
        if (body == null || !body.has("name")) {
            ctx.status(400).json(Map.of("error", "name required"));
            return;
        }
        broadcast("cmd_set_group:" + body);
        ctx.json(Map.of("ok", true));
    }

    private void updateGroup(Context ctx) {
        JsonObject body = BungeeState.parseObj(ctx.body());
        if (body == null) { ctx.status(400).json(Map.of("error", "bad json")); return; }
        body.addProperty("name", ctx.pathParam("name"));
        broadcast("cmd_set_group:" + body);
        ctx.json(Map.of("ok", true));
    }

    private void deleteGroup(Context ctx) {
        broadcast("cmd_del_group:" + ctx.pathParam("name"));
        state.removeGroup(ctx.pathParam("name"));
        ctx.json(Map.of("ok", true));
    }

    private void addGroupPerm(Context ctx) {
        JsonObject body = BungeeState.parseObj(ctx.body());
        if (body == null || !body.has("permission")) {
            ctx.status(400).json(Map.of("error", "permission required"));
            return;
        }
        broadcast("cmd_group_perm:" + ctx.pathParam("name") + ":add:" + body.get("permission").getAsString());
        ctx.json(Map.of("ok", true));
    }

    private void removeGroupPerm(Context ctx) {
        broadcast("cmd_group_perm:" + ctx.pathParam("name") + ":remove:" + ctx.pathParam("perm"));
        ctx.json(Map.of("ok", true));
    }

    private void addInherit(Context ctx) {
        broadcast("cmd_group_inherit:" + ctx.pathParam("name") + ":add:" + ctx.pathParam("other"));
        ctx.json(Map.of("ok", true));
    }

    private void removeInherit(Context ctx) {
        broadcast("cmd_group_inherit:" + ctx.pathParam("name") + ":remove:" + ctx.pathParam("other"));
        ctx.json(Map.of("ok", true));
    }

    // ─── Player management ─────────────────────────────

    private void addPlayerGroup(Context ctx) {
        broadcast("cmd_player_group:" + ctx.pathParam("uuid") + ":add:" + ctx.pathParam("group"));
        ctx.json(Map.of("ok", true));
    }

    private void removePlayerGroup(Context ctx) {
        broadcast("cmd_player_group:" + ctx.pathParam("uuid") + ":remove:" + ctx.pathParam("group"));
        ctx.json(Map.of("ok", true));
    }

    private void addPlayerPerm(Context ctx) {
        JsonObject body = BungeeState.parseObj(ctx.body());
        if (body == null || !body.has("permission")) {
            ctx.status(400).json(Map.of("error", "permission required"));
            return;
        }
        broadcast("cmd_player_perm:" + ctx.pathParam("uuid") + ":add:" + body.get("permission").getAsString());
        ctx.json(Map.of("ok", true));
    }

    private void removePlayerPerm(Context ctx) {
        broadcast("cmd_player_perm:" + ctx.pathParam("uuid") + ":remove:" + ctx.pathParam("perm"));
        ctx.json(Map.of("ok", true));
    }

    // ─── Broadcast ────────────────────────────────────

    private void broadcast(String msg) {
        byte[] data = msg.getBytes();
        for (ServerInfo s : plugin.getProxy().getServers().values()) {
            if (!s.getPlayers().isEmpty()) s.sendData("naveperms:sync", data);
        }
    }
}
