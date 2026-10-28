package de.example.friends.velocity;

import com.mongodb.client.*;
import com.mongodb.client.model.*;
import org.bson.Document;
import java.nio.file.Path;
import java.nio.file.Files;
import java.io.Reader;
import java.util.*;
import java.util.concurrent.*;

import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;

final class Database {
    private final Path configPath;
    private MongoClient client;
    private MongoDatabase database;
    private MongoCollection<Document> players, links, requests, blocks;
    private final ExecutorService worker = Executors.newFixedThreadPool(2, r -> { Thread t=new Thread(r,"friends-db"); t.setDaemon(true); return t; });
    private int friendLimit=50;
    Database(Path configPath) { this.configPath=configPath; }

    void init() throws Exception {
        Properties p=new Properties();
        try(Reader r=Files.newBufferedReader(configPath)){p.load(r);}
        String uri=p.getProperty("mongodb.uri","mongodb://127.0.0.1:27017");
        String dbName=p.getProperty("mongodb.database","minecraft");
        friendLimit=Integer.parseInt(p.getProperty("friend-limit","50"));
        client=MongoClients.create(uri); database=client.getDatabase(dbName);
        players=database.getCollection("friends_players");
        links=database.getCollection("friends_links");
        requests=database.getCollection("friends_requests");
        blocks=database.getCollection("friends_blocks");
        players.createIndex(Indexes.ascending("uuid"),new IndexOptions().unique(true));
        players.createIndex(Indexes.ascending("username"));
        links.createIndex(Indexes.compoundIndex(Indexes.ascending("player_uuid"),Indexes.ascending("friend_uuid")),new IndexOptions().unique(true));
        links.createIndex(Indexes.ascending("friend_uuid"));
        requests.createIndex(Indexes.compoundIndex(Indexes.ascending("sender_uuid"),Indexes.ascending("target_uuid")),new IndexOptions().unique(true));
        blocks.createIndex(Indexes.compoundIndex(Indexes.ascending("player_uuid"),Indexes.ascending("blocked_uuid")),new IndexOptions().unique(true));
    }
    void async(Runnable r){worker.submit(()->{try{r.run();}catch(Exception e){e.printStackTrace();}});}
    void ensurePlayer(UUID id,String name){players.updateOne(eq("uuid",id.toString()),combine(set("username",name),setOnInsert("uuid",id.toString()),setOnInsert("last_server",null)),new UpdateOptions().upsert(true));}
    void updateServer(UUID id,String server){players.updateOne(eq("uuid",id.toString()),set("last_server",server));}
    List<UUID> friends(UUID id){List<UUID> out=new ArrayList<>(); for(Document d:links.find(eq("player_uuid",id.toString()))) try{out.add(UUID.fromString(d.getString("friend_uuid")));}catch(Exception ignored){} return out;}
    int friendLimit(){return friendLimit;}
    Optional<UUID> uuidByName(String name){Document d=players.find(regex("username","^"+java.util.regex.Pattern.quote(name)+"$", "i")).first(); return d==null?Optional.empty():Optional.of(UUID.fromString(d.getString("uuid")));}
    String name(UUID id){Document d=players.find(eq("uuid",id.toString())).first();return d==null?id.toString():d.getString("username");}
    boolean blocked(UUID by,UUID who){return blocks.find(and(eq("player_uuid",by.toString()),eq("blocked_uuid",who.toString()))).first()!=null;}
    boolean linked(UUID a,UUID b){return links.find(and(eq("player_uuid",a.toString()),eq("friend_uuid",b.toString()))).first()!=null;}
    boolean addRequest(UUID from,UUID to){
        if(from.equals(to)||blocked(from,to)||blocked(to,from)||linked(from,to)||friends(from).size()>=friendLimit||friends(to).size()>=friendLimit)return false;
        try{requests.insertOne(new Document("sender_uuid",from.toString()).append("target_uuid",to.toString()).append("created_at",new Date()));return true;}catch(com.mongodb.MongoWriteException e){return false;}
    }
    boolean accept(UUID target,UUID sender){
        if(blocked(target,sender)||blocked(sender,target)||friends(target).size()>=friendLimit||friends(sender).size()>=friendLimit)return false;
        if(requests.find(and(eq("sender_uuid",sender.toString()),eq("target_uuid",target.toString()))).first()==null)return false;
        links.updateOne(and(eq("player_uuid",target.toString()),eq("friend_uuid",sender.toString())),new Document("$setOnInsert",new Document("player_uuid",target.toString()).append("friend_uuid",sender.toString()).append("created_at",new Date())),new UpdateOptions().upsert(true));
        links.updateOne(and(eq("player_uuid",sender.toString()),eq("friend_uuid",target.toString())),new Document("$setOnInsert",new Document("player_uuid",sender.toString()).append("friend_uuid",target.toString()).append("created_at",new Date())),new UpdateOptions().upsert(true));
        requests.deleteOne(and(eq("sender_uuid",sender.toString()),eq("target_uuid",target.toString())));return true;
    }
    void remove(UUID a,UUID b){links.deleteOne(and(eq("player_uuid",a.toString()),eq("friend_uuid",b.toString())));links.deleteOne(and(eq("player_uuid",b.toString()),eq("friend_uuid",a.toString())));}
    void deny(UUID a,UUID b){requests.deleteOne(and(eq("sender_uuid",b.toString()),eq("target_uuid",a.toString())));}
    void block(UUID a,UUID b){blocks.updateOne(and(eq("player_uuid",a.toString()),eq("blocked_uuid",b.toString())),new Document("$setOnInsert",new Document("player_uuid",a.toString()).append("blocked_uuid",b.toString())),new UpdateOptions().upsert(true));remove(a,b);deny(a,b);deny(b,a);}
    List<String[]> requests(UUID target){List<String[]> out=new ArrayList<>();for(Document r:requests.find(eq("target_uuid",target.toString()))){Document p=players.find(eq("uuid",r.getString("sender_uuid"))).first();if(p!=null)out.add(new String[]{p.getString("uuid"),p.getString("username")});}return out;}
    List<String[]> friendInfo(UUID id){List<String[]> out=new ArrayList<>();for(Document f:links.find(eq("player_uuid",id.toString()))){Document p=players.find(eq("uuid",f.getString("friend_uuid"))).first();if(p!=null)out.add(new String[]{p.getString("uuid"),p.getString("username"),Optional.ofNullable(p.getString("last_server")).orElse("-")});}out.sort(Comparator.comparing(a->a[1],String.CASE_INSENSITIVE_ORDER));return out;}
    void close(){if(client!=null)client.close();worker.shutdown();}
}
