package de.example.friends.velocity;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.connection.PostLoginEvent;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.player.ServerConnectedEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import org.slf4j.Logger;

import java.nio.file.*;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Plugin(id = "friends", name = "FriendSystem", version = "1.0.0", authors = {"Example"})
public final class FriendPlugin {
    private final ProxyServer proxy;
    private final Logger logger;
    private final Path dataDir;
    private Database db;
    private final Set<UUID> online = ConcurrentHashMap.newKeySet();
    private final MinecraftChannelIdentifier channel = MinecraftChannelIdentifier.from("friends:main");

    @Inject
    public FriendPlugin(ProxyServer proxy, Logger logger, @DataDirectory Path dataDir) {
        this.proxy=proxy; this.logger=logger; this.dataDir=dataDir;
    }

    @Subscribe public void onInit(ProxyInitializeEvent event) {
        try {
            Files.createDirectories(dataDir);
            Path config = dataDir.resolve("config.yml");
            if (Files.notExists(config)) Files.copy(getClass().getResourceAsStream("/config.yml"), config);
            db = new Database(dataDir.resolve("config.yml"));
            db.init();
            proxy.getChannelRegistrar().register(channel);
            proxy.getCommandManager().register(proxy.getCommandManager().metaBuilder("friend").aliases("friends").plugin(this).build(), new FriendCommand(this));
            logger.info("FriendSystem started.");
        } catch (Exception e) { logger.error("Could not start FriendSystem", e); }
    }

    @Subscribe public void onLogin(PostLoginEvent e) {
        Player p=e.getPlayer(); online.add(p.getUniqueId());
        db.async(() -> {
            db.ensurePlayer(p.getUniqueId(), p.getUsername());
            for (UUID friend : db.friends(p.getUniqueId())) {
                proxy.getPlayer(friend).ifPresent(f -> send(f, "NOTICE", "ONLINE", p.getUniqueId().toString(), p.getUsername()));
            }
        });
    }
    @Subscribe public void onDisconnect(DisconnectEvent e) {
        Player p=e.getPlayer(); online.remove(p.getUniqueId());
        if (db != null) db.async(() -> {
            for (UUID friend : db.friends(p.getUniqueId()))
                proxy.getPlayer(friend).ifPresent(f -> send(f, "NOTICE", "OFFLINE", p.getUniqueId().toString(), p.getUsername()));
        });
    }
    @Subscribe public void onServer(ServerConnectedEvent e) {
        Player p=e.getPlayer();
        db.async(() -> db.updateServer(p.getUniqueId(), e.getServer().getServerInfo().getName()));
    }


    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        if (!event.getIdentifier().equals(channel) || !(event.getSource() instanceof com.velocitypowered.api.proxy.ServerConnection connection)
                || !(event.getTarget() instanceof Player player)) return;
        event.setResult(PluginMessageEvent.ForwardResult.handled());
        try {
            String[] a = de.example.friends.common.Protocol.decode(event.getData());
            if (a.length < 2 || !a[0].equals("REQ")) return;
            String action = a[1];
            UUID self = player.getUniqueId();
            switch (action) {
                case "OPEN" -> db.async(() -> {
                    List<String[]> rows = db.friendInfo(self);
                    List<String> out = new ArrayList<>(List.of("GUI", "FRIENDS"));
                    for (String[] r : rows) {
                        out.add(r[0]); out.add(r[1]);
                        String server = r[2];
                        UUID fid = UUID.fromString(r[0]);
                        if (proxy.getPlayer(fid).isPresent()) server = proxy.getPlayer(fid).flatMap(pl -> pl.getCurrentServer()).map(sc -> sc.getServerInfo().getName()).orElse(server);
                        out.add(server == null ? "-" : server);
                    }
                    send(player, out.toArray(String[]::new));
                });
                case "REQUESTS" -> db.async(() -> {
                    List<String> out = new ArrayList<>(List.of("GUI", "REQUESTS"));
                    for (String[] r : db.requests(self)) { out.add(r[0]); out.add(r[1]); }
                    send(player, out.toArray(String[]::new));
                });
                case "REMOVE", "ACCEPT", "DENY", "JOIN", "JUMP", "BLOCK" -> {
                    if (a.length < 3) return;
                    UUID target = UUID.fromString(a[2]);
                    db.async(() -> {
                        switch (action) {
                            case "REMOVE" -> { if (db.linked(self,target)) db.remove(self,target); }
                            case "ACCEPT" -> db.accept(self,target);
                            case "DENY" -> db.deny(self,target);
                            case "BLOCK" -> db.block(self,target);
                            case "JOIN", "JUMP" -> {
                                if (!db.linked(self,target)) { send(player,"INFO","§cIhr seid nicht befreundet."); return; }
                                Optional<Player> targetOnline = proxy.getPlayer(target);
                                if (targetOnline.isEmpty()) { send(player,"INFO","§cDein Freund ist offline."); return; }
                                String server = targetOnline.get().getCurrentServer().map(sc -> sc.getServerInfo().getName()).orElse(null);
                                if (server == null) { send(player,"INFO","§cServer nicht bekannt."); return; }
                                if (action.equals("JUMP")) {
                                    String targetName = targetOnline.get().getUsername();
                                    proxy.getServer(server).ifPresentOrElse(dest -> proxy.getScheduler().buildTask(this, () -> {
                                        if (player.getCurrentServer().map(sc -> sc.getServerInfo().getName()).orElse("").equals(server)) {
                                            send(player, "JUMP", "TELEPORT", target.toString(), targetName);
                                        } else {
                                            player.createConnectionRequest(dest).connect().whenComplete((status, error) -> proxy.getScheduler().buildTask(this, () -> {
                                                if (error != null || status == null || !status.isSuccessful()) {
                                                    send(player,"INFO","§cServerwechsel fehlgeschlagen."); return;
                                                }
                                                send(player, "JUMP", "TELEPORT", target.toString(), targetName);
                                            }).schedule());
                                        }
                                    }).schedule(), () -> send(player,"INFO","§cServer nicht gefunden."));
                                } else {
                                    proxy.getServer(server).ifPresentOrElse(dest -> proxy.getScheduler().buildTask(this, () -> player.createConnectionRequest(dest).fireAndForget()).schedule(),
                                        () -> send(player,"INFO","§cServer nicht gefunden."));
                                }
                            }
                        }
                        if (!action.equals("JOIN")) {
                            send(player,"INFO",switch(action) { case "REMOVE" -> "§eFreund entfernt."; case "ACCEPT" -> "§aAnfrage angenommen."; case "DENY" -> "§eAnfrage abgelehnt."; default -> "§cSpieler blockiert."; });
                            if (action.equals("ACCEPT")) proxy.getPlayer(target).ifPresent(t -> send(t,"NOTICE","ACCEPTED",self.toString(),player.getUsername()));
                        }
                    });
                }
                case "COMMAND" -> {
                    if (a.length < 4) return;
                    String sub=a[2].toLowerCase(Locale.ROOT), name=a[3];
                    Optional<UUID> target=db.uuidByName(name);
                    if (sub.equals("add") && target.isPresent()) {
                        UUID id=target.get();
                        db.async(() -> {
                            boolean ok=db.addRequest(self,id);
                            send(player,"INFO",ok?"§aAnfrage gesendet.":"§cAnfrage nicht möglich.");
                            if(ok) proxy.getPlayer(id).ifPresent(t -> send(t,"NOTICE","REQUEST",self.toString(),player.getUsername()));
                        });
                    } else if (target.isPresent() && Set.of("accept","deny","remove","block","join","jump").contains(sub)) {
                        String[] translated = new String[]{"REQ",sub.toUpperCase(Locale.ROOT),target.get().toString()};
                        // Execute the same operation path without a second plugin-message hop.
                        handleRequest(player, translated);
                    } else if (sub.equals("msg") && a.length >= 5 && target.isPresent()) {
                        String message=String.join(" ",Arrays.copyOfRange(a,4,a.length)); UUID id=target.get();
                        db.async(() -> {
                            if(!db.linked(self,id)){send(player,"INFO","§cIhr seid nicht befreundet.");return;}
                            proxy.getPlayer(id).ifPresentOrElse(t->{send(t,"NOTICE","MSG",self.toString(),player.getUsername(),message);send(player,"INFO","§d[Du -> "+name+"] §f"+message);},()->send(player,"INFO","§cDer Spieler ist offline."));
                        });
                    } else send(player,"INFO","§cSpieler unbekannt oder Befehl unvollständig.");
                }
            }
        } catch (Exception ex) { logger.warn("Invalid FriendSystem message", ex); }
    }

    private void handleRequest(Player player, String[] a) {
        String action=a[1]; UUID self=player.getUniqueId(), target=UUID.fromString(a[2]);
        db.async(() -> {
            switch(action) {
                case "REMOVE" -> db.remove(self,target);
                case "ACCEPT" -> db.accept(self,target);
                case "DENY" -> db.deny(self,target);
                case "BLOCK" -> db.block(self,target);
                case "JOIN", "JUMP" -> {
                    if(!db.linked(self,target)){send(player,"INFO","§cIhr seid nicht befreundet.");return;}
                    Optional<Player> targetPlayer=proxy.getPlayer(target);
                    if(targetPlayer.isEmpty()){send(player,"INFO","§cDein Freund ist offline.");return;}
                    String server=targetPlayer.get().getCurrentServer().map(sc->sc.getServerInfo().getName()).orElse(null);
                    if(server==null){send(player,"INFO","§cKein Server bekannt.");return;}
                    final String targetName=targetPlayer.get().getUsername();
                    proxy.getServer(server).ifPresentOrElse(dest->proxy.getScheduler().buildTask(this,()->{
                        if(action.equals("JUMP") && player.getCurrentServer().map(sc->sc.getServerInfo().getName()).orElse("").equals(server)) {
                            send(player,"JUMP","TELEPORT",target.toString(),targetName); return;
                        }
                        player.createConnectionRequest(dest).connect().whenComplete((status,error)->proxy.getScheduler().buildTask(this,()->{
                            if(error!=null || status==null || !status.isSuccessful()){send(player,"INFO","§cServerwechsel fehlgeschlagen.");return;}
                            if(action.equals("JUMP")) send(player,"JUMP","TELEPORT",target.toString(),targetName);
                        }).schedule());
                    }).schedule(),()->send(player,"INFO","§cServer nicht gefunden."));
                    return;
                }
            }
            send(player,"INFO","§aAktion ausgeführt.");
        });
    }
\n    void send(Player player, String... fields) {
        try {
            byte[] payload = de.example.friends.common.Protocol.encode(fields);
            player.getCurrentServer().ifPresentOrElse(
                connection -> connection.sendPluginMessage(channel, payload),
                () -> logger.debug("Cannot send FriendSystem message: player has no current server")
            );
        } catch (Exception ex) { logger.warn("Plugin message failed: {}", ex.getMessage()); }
    }
    void request(Player p, String action, String... args) {
        String[] all = new String[args.length+2]; all[0]="REQ"; all[1]=action;
        System.arraycopy(args,0,all,2,args.length); send(p, all);
    }
    ProxyServer proxy() { return proxy; }
    Database db() { return db; }
    Set<UUID> online() { return online; }
}
