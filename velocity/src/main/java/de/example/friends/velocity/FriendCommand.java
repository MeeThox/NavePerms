package de.example.friends.velocity;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import java.util.*;

final class FriendCommand implements SimpleCommand {
    private final FriendPlugin plugin;
    FriendCommand(FriendPlugin plugin){this.plugin=plugin;}
    @Override public void execute(Invocation inv) {
        if(!(inv.source() instanceof Player p)){inv.source().sendMessage(net.kyori.adventure.text.Component.text("Nur Spieler können diesen Befehl nutzen."));return;}
        String[] a=inv.arguments(); if(a.length==0){plugin.request(p,"OPEN");return;}
        String sub=a[0].toLowerCase(Locale.ROOT);
        if(sub.equals("gui")||sub.equals("list")){plugin.request(p,"OPEN");return;}
        if(a.length<2){msg(p,"§cVerwendung: /friend <add|remove|accept|deny|block|msg|join|tp> <Spieler> [Nachricht]");return;}
        String name=a[1]; Optional<UUID> target=plugin.db().uuidByName(name);
        if(sub.equals("add")) {
            if(target.isEmpty()){msg(p,"§cSpieler noch nicht im Netzwerk gesehen.");return;}
            UUID id=target.get(); plugin.db().async(()->{
                boolean ok=plugin.db().addRequest(p.getUniqueId(),id);
                plugin.proxy().getScheduler().buildTask(plugin,()->{
                    msg(p,ok?"§aAnfrage gesendet.":"§cAnfrage nicht möglich (bereits befreundet, blockiert oder Limit erreicht).");
                    if(ok)plugin.proxy().getPlayer(id).ifPresent(t->plugin.send(t,"NOTICE","REQUEST",p.getUniqueId().toString(),p.getUsername()));
                }).schedule();
            }); return;
        }
        if(target.isEmpty()){msg(p,"§cSpieler nicht gefunden.");return;}
        UUID id=target.get();
        switch(sub) {
            case "accept" -> plugin.db().async(()->{boolean ok=plugin.db().accept(p.getUniqueId(),id); reply(p,ok?"§aFreundschaft angenommen.":"§cKeine Anfrage oder Freundeslimit erreicht."); if(ok)plugin.proxy().getPlayer(id).ifPresent(t->plugin.send(t,"NOTICE","ACCEPTED",p.getUniqueId().toString(),p.getUsername()));});
            case "deny" -> plugin.db().async(()->{plugin.db().deny(p.getUniqueId(),id);reply(p,"§eAnfrage abgelehnt.");});
            case "remove" -> plugin.db().async(()->{plugin.db().remove(p.getUniqueId(),id);reply(p,"§eFreund entfernt.");});
            case "block" -> plugin.db().async(()->{plugin.db().block(p.getUniqueId(),id);reply(p,"§cSpieler blockiert.");});
            case "msg" -> { if(a.length<3){msg(p,"§c/friend msg <Spieler> <Nachricht>");return;} String text=String.join(" ",Arrays.copyOfRange(a,2,a.length)); plugin.db().async(()->{if(!plugin.db().linked(p.getUniqueId(),id)){reply(p,"§cIhr seid nicht befreundet.");return;} plugin.proxy().getPlayer(id).ifPresentOrElse(t->{plugin.send(t,"NOTICE","MSG",p.getUniqueId().toString(),p.getUsername(),text);reply(p,"§d[Du -> "+name+"] §f"+text);},()->reply(p,"§cDer Spieler ist offline."));});}
            case "join" -> plugin.db().async(()->{if(!plugin.db().linked(p.getUniqueId(),id)){reply(p,"§cIhr seid nicht befreundet.");return;} List<String[]> rows=plugin.db().friendInfo(p.getUniqueId()); String server=null; for(String[] r:rows)if(r[0].equals(id.toString()))server=r[2]; final String s=server; if(s==null){reply(p,"§cKein Server bekannt.");return;} plugin.proxy().getServer(s).ifPresentOrElse(dest->plugin.proxy().getScheduler().buildTask(plugin,()->p.createConnectionRequest(dest).fireAndForget()).schedule(),()->reply(p,"§cServer nicht gefunden."));}); 
            case "tp" -> { msg(p,"§cTeleportieren auf Proxy-Servern ist nicht direkt möglich. Nutze /friend join <Spieler> zum Serverwechsel."); }
            default -> msg(p,"§cUnbekannter Unterbefehl.");
        }
    }
    private void reply(Player p,String s){plugin.proxy().getScheduler().buildTask(plugin,()->msg(p,s)).schedule();}
    private void msg(Player p,String s){p.sendMessage(net.kyori.adventure.text.Component.text(s));}
    @Override public List<String> suggest(Invocation inv){return List.of("add","remove","accept","deny","block","msg","join","tp","list","gui");}
}
