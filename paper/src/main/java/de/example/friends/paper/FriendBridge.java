package de.example.friends.paper;

import de.example.friends.common.Protocol;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class FriendBridge extends JavaPlugin implements PluginMessageListener, Listener, CommandExecutor {
    private final Map<UUID, Map<Integer, String>> actions = new ConcurrentHashMap<>();
    private final Map<UUID, String> views = new ConcurrentHashMap<>();
    private final Map<UUID, String[]> selectedFriends = new ConcurrentHashMap<>();
    private final Set<UUID> awaitingInput = ConcurrentHashMap.newKeySet();
    private final Map<UUID, String> inputMode = new ConcurrentHashMap<>();
    private String friendsTitle, requestsTitle;

    @Override public void onEnable() {
        saveDefaultConfig();
        friendsTitle = color(getConfig().getString("gui.friends.title", "&8Freunde"));
        requestsTitle = color(getConfig().getString("gui.requests.title", "&8Freundschaftsanfragen"));
        getServer().getMessenger().registerIncomingPluginChannel(this, Protocol.CHANNEL, this);
        getServer().getMessenger().registerOutgoingPluginChannel(this, Protocol.CHANNEL);
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("friends")).setExecutor(this);
        Objects.requireNonNull(getCommand("friend")).setExecutor(this);
    }

    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s); }
    private void send(Player p, String... fields) {
        try { p.sendPluginMessage(this, Protocol.CHANNEL, Protocol.encode(fields)); }
        catch (IOException e) { p.sendMessage("§cFriend-System: Nachricht fehlgeschlagen."); }
    }
    private int guiSize(String path, int fallback) {
        int n = getConfig().getInt(path, fallback);
        return n >= 9 && n <= 54 && n % 9 == 0 ? n : fallback;
    }
    private Component title(String s) { return Component.text(color(s)); }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Nur Spieler."); return true; }
        if (command.getName().equalsIgnoreCase("friends") || args.length == 0) { send(p, "REQ", "OPEN"); return true; }
        if (args.length == 1 && args[0].equalsIgnoreCase("add")) { beginInput(p, "ADD"); return true; }
        String[] out = new String[args.length + 2]; out[0] = "REQ"; out[1] = "COMMAND"; System.arraycopy(args, 0, out, 2, args.length); send(p, out);
        return true;
    }
    private void beginInput(Player p, String mode) {
        awaitingInput.add(p.getUniqueId()); inputMode.put(p.getUniqueId(), mode); p.closeInventory();
        p.sendMessage(color(getConfig().getString("chat.add-prompt", "&eGib den Spielernamen ein. &7Schreibe &ccancel &7zum Abbrechen.")));
    }
    @EventHandler public void onChat(AsyncChatEvent event) {
        Player p = event.getPlayer(); UUID id = p.getUniqueId();
        if (!awaitingInput.remove(id)) return;
        event.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        String mode = inputMode.remove(id);
        Bukkit.getScheduler().runTask(this, () -> {
            if (text.equalsIgnoreCase("cancel")) { p.sendMessage(color(getConfig().getString("chat.add-cancelled", "&7Abgebrochen."))); return; }
            if (mode == null) return;
            if (mode.equals("ADD")) {
                if (!text.matches("[A-Za-z0-9_]{3,16}")) { p.sendMessage(color(getConfig().getString("chat.add-invalid", "&cUngültiger Name."))); return; }
                send(p, "REQ", "COMMAND", "add", text);
            } else if (mode.startsWith("MSG:")) send(p, "REQ", "COMMAND", "msg", mode.substring(4), text);
        });
    }

    @Override public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!Protocol.CHANNEL.equals(channel)) return;
        try {
            String[] a = Protocol.decode(message);
            if (a[0].equals("NOTICE")) {
                switch (a[1]) {
                    case "ONLINE" -> player.sendMessage("§a● §f" + a[3] + " §7ist jetzt online.");
                    case "OFFLINE" -> player.sendMessage("§7● " + a[3] + " ist jetzt offline.");
                    case "REQUEST" -> player.sendMessage(Component.text(a[3] + " möchte mit dir befreundet sein. ", NamedTextColor.YELLOW)
                        .append(Component.text("[ANNEHMEN]", NamedTextColor.GREEN).clickEvent(ClickEvent.runCommand("/friend accept " + a[3])).hoverEvent(HoverEvent.showText(Component.text("Freundschaft annehmen"))))
                        .append(Component.text(" "))
                        .append(Component.text("[ABLEHNEN]", NamedTextColor.RED).clickEvent(ClickEvent.runCommand("/friend deny " + a[3])).hoverEvent(HoverEvent.showText(Component.text("Anfrage ablehnen"))));
                    case "ACCEPTED" -> player.sendMessage("§a" + a[3] + " §7hat deine Anfrage angenommen.");
                    case "MSG" -> player.sendMessage("§d[Friend] §f" + a[3] + ": " + a[4]);
                }
            } else if (a[0].equals("GUI")) {
                if (a[1].equals("FRIENDS")) openFriends(player, a);
                else if (a[1].equals("REQUESTS")) openRequests(player, a);
            } else if (a[0].equals("INFO")) player.sendMessage(color(a[1]));
            else if (a[0].equals("JUMP") && a.length >= 4) {
                Player target = Bukkit.getPlayer(UUID.fromString(a[2]));
                if (target == null) { player.sendMessage("§cDein Freund ist nicht mehr auf diesem Server."); return; }
                player.teleportAsync(target.getLocation()).thenAccept(ok -> Bukkit.getScheduler().runTask(this, () -> player.sendMessage(ok ? "§aDu bist zu §e" + target.getName() + " §agesprungen." : "§cTeleport fehlgeschlagen.")));
            }
        } catch (Exception e) { getLogger().warning("Ungültige Proxy-Nachricht: " + e.getMessage()); }
    }

    private void openFriends(Player p, String[] data) {
        int size = guiSize("gui.friends.size", 54);
        Inventory inv = Bukkit.createInventory(null, size, title(getConfig().getString("gui.friends.title", "&8Freunde")));
        Map<Integer, String> map = new HashMap<>();
        List<Integer> slots = getConfig().getIntegerList("gui.friends.friend-slots");
        if (slots.isEmpty()) for (int i=0;i<size-9;i++) slots.add(i);
        int index = 0;
        for (int i=2; i+2<data.length && index<slots.size(); i+=3) {
            String uuid=data[i], name=data[i+1], server=data[i+2]; int slot=slots.get(index++);
            if (slot<0 || slot>=size) continue;
            ItemStack head = new ItemStack(Material.PLAYER_HEAD); SkullMeta meta=(SkullMeta)head.getItemMeta();
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(name)); meta.setDisplayName(color("&a"+name));
            boolean online = !server.equals("-");
            meta.setLore(List.of(color("&7Status: "+(online?"&aOnline":"&cOffline")), color("&7Server: &f"+(online?server:"-")), color("&eKlicke für Aktionen")));
            head.setItemMeta(meta); inv.setItem(slot,head); map.put(slot,"FRIEND:"+uuid+":"+name+":"+server);
        }
        fill(inv, "gui.friends.size");
        p.openInventory(inv); actions.put(p.getUniqueId(),map); views.put(p.getUniqueId(),"FRIENDS");
    }
    private void openRequests(Player p, String[] data) {
        int size=guiSize("gui.requests.size",54); Inventory inv=Bukkit.createInventory(null,size,title(getConfig().getString("gui.requests.title","&8Freundschaftsanfragen")));
        Map<Integer,String> map=new HashMap<>(); int slot=0;
        for(int i=2;i+1<data.length && slot<size-9;i+=2) { String uuid=data[i],name=data[i+1]; ItemStack item=new ItemStack(Material.PLAYER_HEAD); SkullMeta m=(SkullMeta)item.getItemMeta();m.setOwningPlayer(Bukkit.getOfflinePlayer(name));m.setDisplayName(color("&e"+name));m.setLore(List.of(color("&aLinksklick: Annehmen"),color("&cRechtsklick: Ablehnen")));item.setItemMeta(m);inv.setItem(slot,item);map.put(slot,"REQUEST:"+uuid+":"+name);slot++; }
        fill(inv,"gui.requests.size"); p.openInventory(inv); actions.put(p.getUniqueId(),map); views.put(p.getUniqueId(),"REQUESTS");
    }
    private void openDetail(Player p, String[] friend) {
        selectedFriends.put(p.getUniqueId(), friend);
        int size=guiSize("gui.detail.size",27); String t=getConfig().getString("gui.detail.title","&8Freund: &e%player%").replace("%player%",friend[2]);
        Inventory inv=Bukkit.createInventory(null,size,title(t));
        putConfigured(inv,"gui.detail-buttons.jump"); putConfigured(inv,"gui.detail-buttons.join"); putConfigured(inv,"gui.detail-buttons.message"); putConfigured(inv,"gui.detail-buttons.remove"); putConfigured(inv,"gui.detail-buttons.block");
        putConfigured(inv,"gui.buttons.previous");
        ItemStack back=makeItem("gui.buttons.previous",Material.ARROW,"&eZurück",List.of("&7Zur Freundesliste")); int backSlot=getConfig().getInt("gui.detail.back-slot",22); if(backSlot>=0&&backSlot<size)inv.setItem(backSlot,back);
        Map<Integer,String> map=new HashMap<>();
        for(String key:List.of("jump","join","message","remove","block")){String path="gui.detail-buttons."+key;int slot=getConfig().getInt(path+".slot",-1);if(slot>=0&&slot<size)map.put(slot,"DETAIL:"+key);}
        if(backSlot>=0&&backSlot<size)map.put(backSlot,"BACK");
        p.openInventory(inv); actions.put(p.getUniqueId(),map); views.put(p.getUniqueId(),"DETAIL");
    }
    private void fill(Inventory inv,String sizePath) {
        if(!getConfig().getBoolean("gui.filler.enabled",true))return;
        ItemStack filler=makeItem("gui.filler",Material.GRAY_STAINED_GLASS_PANE," ",List.of());
        for(int i=0;i<inv.getSize();i++)if(inv.getItem(i)==null)inv.setItem(i,filler);
        if(sizePath.equals("gui.friends.size")) { putConfigured(inv,"gui.buttons.add");putConfigured(inv,"gui.buttons.requests"); }
    }
    private void putConfigured(Inventory inv,String path){int slot=getConfig().getInt(path+".slot",-1);if(slot>=0&&slot<inv.getSize())inv.setItem(slot,makeItem(path,Material.PAPER,"&fButton",List.of()));}
    private ItemStack makeItem(String path,Material fallback,String defaultName,List<String> defaultLore) {
        ItemStack item=null; String id=getConfig().getString(path+".nexo-id","");
        if(id!=null&&!id.isBlank()) item=nexoItem(id.trim());
        if(item==null){Material material=Material.matchMaterial(getConfig().getString(path+".material",fallback.name()));item=new ItemStack(material==null?fallback:material);}
        ItemMeta meta=item.getItemMeta(); String name=getConfig().getString(path+".name",defaultName); if(name!=null)meta.setDisplayName(color(name));
        List<String> lore=getConfig().getStringList(path+".lore"); if(lore.isEmpty())lore=defaultLore; if(!lore.isEmpty())meta.setLore(lore.stream().map(this::color).toList()); item.setItemMeta(meta);return item;
    }
    // Reflection avoids a hard compile dependency on a particular Nexo release.
    private ItemStack nexoItem(String id) {
        try {
            Class<?> api=Class.forName("com.nexomc.nexo.api.NexoItems");
            for(Method method:api.getMethods()) if(method.getName().equals("itemFromId")&&method.getParameterCount()==1) {
                Object result=method.invoke(null,id);
                if(result instanceof Optional<?> optional && optional.orElse(null) instanceof ItemStack stack)return stack.clone();
                if(result instanceof ItemStack stack)return stack.clone();
            }
        } catch(Throwable ex) { getLogger().fine("Nexo-Item '"+id+"' nicht geladen: "+ex.getMessage()); }
        return null;
    }
    @EventHandler public void onClick(InventoryClickEvent e) {
        if(!(e.getWhoClicked() instanceof Player p))return; String view=views.get(p.getUniqueId());if(view==null)return;
        e.setCancelled(true);int slot=e.getRawSlot();if(slot<0||slot>=e.getView().getTopInventory().getSize())return;
        String action=actions.getOrDefault(p.getUniqueId(),Map.of()).get(slot);
        if(view.equals("FRIENDS")) {
            if(slot==getConfig().getInt("gui.buttons.add.slot",49)){beginInput(p,"ADD");return;}
            if(slot==getConfig().getInt("gui.buttons.requests.slot",48)){send(p,"REQ","REQUESTS");return;}
            if(action!=null&&action.startsWith("FRIEND:")){String[] a=action.split(":",4);openDetail(p,a);}
        } else if(view.equals("REQUESTS")&&action!=null&&action.startsWith("REQUEST:")){String[] a=action.split(":");send(p,"REQ",e.isRightClick()?"DENY":"ACCEPT",a[1]);}
        else if(view.equals("DETAIL")&&action!=null){String[] friend=selectedFriends.get(p.getUniqueId());if(friend==null)return;String uuid=friend[1],name=friend[2];
            switch(action){case "jump"->send(p,"REQ","JUMP",uuid);case "join"->send(p,"REQ","JOIN",uuid);case "message"->beginInput(p,"MSG:"+name);case "remove"-> {send(p,"REQ","REMOVE",uuid);p.closeInventory();}case "block"->{send(p,"REQ","BLOCK",uuid);p.closeInventory();}case "BACK"->send(p,"REQ","OPEN");}
        }
    }
    @EventHandler public void onClose(InventoryCloseEvent e){UUID id=e.getPlayer().getUniqueId();actions.remove(id);views.remove(id);}
}
