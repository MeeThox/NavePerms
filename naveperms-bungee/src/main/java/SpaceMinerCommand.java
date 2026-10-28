package de.cytooxien.spaceminer.commands;

import de.cytooxien.spaceminer.SpaceMiner;
import de.cytooxien.spaceminer.models.PlayerData;
import de.cytooxien.spaceminer.utils.MenuBuilder;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class SpaceMinerCommand implements CommandExecutor, TabCompleter {

    private final SpaceMiner plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();

    public SpaceMinerCommand(SpaceMiner plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Nur für Spieler!");
            return true;
        }

        if (args.length == 0) {
            MenuBuilder.openMainMenu(plugin, player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "join", "start" -> handleJoin(player);
            case "leave", "quit" -> handleLeave(player);
            case "hub", "spawn" -> {
                // Zum Raumhafen
                Location hubSpawn = plugin.getSpawnManager().getSpawnPoint();
                if (hubSpawn != null) {
                    plugin.getHyperspaceManager().jumpToPlanet(player, "hub");
                    // Fallback direkt teleportieren
                    player.teleport(hubSpawn);
                    player.sendMessage(mm.deserialize("<green>Willkommen im Raumhafen!"));
                }
            }
            case "station", "base", "schiff" -> {
                PlayerData joinData = plugin.getPlayerDataManager().getOrCreate(player.getUniqueId());
                if (!joinData.hasCrashed()) {
                    player.sendMessage(mm.deserialize("<red>Du hast noch keine Station! Schließe erst die Missionen ab."));
                } else {
                    plugin.getStationManager().teleportToStation(player);
                }
            }
            case "visit", "besuchen" -> {
                if (args.length < 2) {
                    player.sendMessage(mm.deserialize("<red>/sm visit <Spielername>"));
                } else {
                    org.bukkit.entity.Player target = org.bukkit.Bukkit.getPlayer(args[1]);
                    if (target == null || !target.isOnline()) {
                        player.sendMessage(mm.deserialize("<red>Spieler nicht online!"));
                    } else {
                        plugin.getStationManager().visitStation(player, target);
                    }
                }
            }
            case "planet" -> {
                if (args.length < 2) {
                    MenuBuilder.openPlanetMenu(plugin, player);
                } else {
                    plugin.getPlanetManager().teleportToPlanet(player, args[1]);
                }
            }
            case "sell" -> {
                if (args.length < 2 || args[1].equalsIgnoreCase("all")) {
                    plugin.getEconomyManager().sellAll(player);
                } else {
                    int amount = args.length >= 3 ? parseInt(args[2], 1) : 1;
                    plugin.getEconomyManager().sellOre(player, args[1], amount);
                }
            }
            case "ores", "erze" -> MenuBuilder.openOreInventory(plugin, player);
            case "machines", "maschinen" -> MenuBuilder.openMachineShop(plugin, player);
            case "boss" -> {
                if (args.length < 2) {
                    PlayerData data = plugin.getPlayerDataManager().getOrCreate(player.getUniqueId());
                    plugin.getMobManager().spawnBoss(player, data.getCurrentPlanet());
                } else {
                    plugin.getMobManager().spawnBoss(player, args[1]);
                }
            }
            case "stats" -> showStats(player);
            case "prestige" -> handlePrestige(player);
            case "meteor" -> {
                if (player.hasPermission("spaceminer.admin")) {
                    plugin.getAsteroidManager().triggerMeteorShower(player);
                }
            }
            case "setlevel" -> {
                if (player.hasPermission("spaceminer.admin") && args.length >= 2) {
                    PlayerData data = plugin.getPlayerDataManager().getOrCreate(player.getUniqueId());
                    data.setLevel(parseInt(args[1], 1));
                    player.sendMessage(mm.deserialize("<green>Level auf " + args[1] + " gesetzt."));
                }
            }
            case "givecredits" -> {
                if (player.hasPermission("spaceminer.admin") && args.length >= 2) {
                    PlayerData data = plugin.getPlayerDataManager().getOrCreate(player.getUniqueId());
                    data.addCredits(parseLong(args[1], 0));
                    player.sendMessage(mm.deserialize("<green>+" + args[1] + " Credits."));
                }
            }
            case "ship", "schiff" -> {
                if (args.length < 2) {
                    showShipMenu(player);
                } else {
                    handleShipBuy(player, args[1]);
                }
            }
            case "missions", "mission" -> plugin.getTutorialManager().showCurrentMission(player);
            case "complete" -> {
                if (player.hasPermission("spaceminer.admin")) {
                    plugin.getTutorialManager().completeMission(player);
                }
            }
            case "repair", "reparieren" -> {
                PlayerData repData = plugin.getPlayerDataManager().getOrCreate(player.getUniqueId());
                if (!repData.hasCrashed()) {
                    player.sendMessage(mm.deserialize("<gray>Noch keine Reparatur nötig."));
                } else if (args.length >= 2 && args[1].equalsIgnoreCase("confirm")) {
                    plugin.getTutorialManager().tryRepairStep(player);
                } else {
                    plugin.getTutorialManager().showRepairProgress(player);
                    player.sendMessage(mm.deserialize("<yellow>Nutze <white>/sm repair confirm <yellow>um den nächsten Schritt zu reparieren."));
                }
            }
            case "season" -> plugin.getSeasonManager().showSeasonInfo(player);
            case "daily", "quests" -> {
                // Scoreboard manuell refreshen
                plugin.getDailyQuestManager().updateScoreboard(player);
                player.sendMessage(mm.deserialize("<gold>Daily Quests aktualisiert! Scoreboard rechts →"));
            }
            case "resetseason" -> {
                if (player.hasPermission("spaceminer.admin")) {
                    plugin.getSeasonManager().resetSeason();
                }
            }
            case "tutorial" -> {
                if (player.hasPermission("spaceminer.admin")) {
                    plugin.getTutorialManager().advanceTutorial(player);
                }
            }
            case "suit", "anzug" -> {
                if (args.length < 2) {
                    player.sendMessage(mm.deserialize("<gold>Anzüge: basic, advanced, elite, void_suit"));
                } else {
                    try {
                        var tier = de.cytooxien.spaceminer.managers.OxygenManager.SuitTier.valueOf(args[1].toUpperCase());
                        plugin.getOxygenManager().equipSuit(player, tier);
                    } catch (IllegalArgumentException e) {
                        player.sendMessage(mm.deserialize("<red>Unbekannter Anzug!"));
                    }
                }
            }
            case "help", "hilfe" -> showHelp(player);
            default -> player.sendMessage(mm.deserialize("<red>/sm help für Hilfe"));
        }

        return true;
    }

    private void handleJoin(Player player) {
        PlayerData data = plugin.getPlayerDataManager().getOrCreate(player.getUniqueId());

        // Zum Hub teleportieren
        Location hubSpawn = plugin.getSpawnManager().getSpawnPoint();
        if (hubSpawn != null) {
            player.teleport(hubSpawn);
        }

        if (!data.isTutorialComplete()) {
            // Tutorial starten/fortsetzen
            plugin.getTutorialManager().startTutorial(player);
        } else if (data.hasCrashed() && !data.isShipRepaired()) {
            player.sendMessage(mm.deserialize("<yellow>Dein Schiff wartet auf Reparatur!"));
            player.sendMessage(mm.deserialize("<gray>Nutze <yellow>/sm station <gray>um zu deinem Schiff zu fliegen."));
            player.sendMessage(mm.deserialize("<gray>Nutze <yellow>/sm repair <gray>um den Fortschritt zu sehen."));
        } else if (data.isShipRepaired()) {
            player.sendMessage(mm.deserialize("<green>Willkommen zurück im Raumhafen!"));
        } else {
            player.sendMessage(mm.deserialize("<green>Willkommen zurück! Nutze <yellow>/sm missions <green>für deine nächste Aufgabe."));
        }
    }

    private void handleLeave(Player player) {
        // Zurück zur Hauptwelt
        org.bukkit.World mainWorld = org.bukkit.Bukkit.getWorlds().get(0);
        player.teleport(mainWorld.getSpawnLocation());
        player.sendMessage(mm.deserialize("<yellow>Space Miner verlassen."));
    }

    private void showStats(Player player) {
        PlayerData data = plugin.getPlayerDataManager().getOrCreate(player.getUniqueId());
        player.sendMessage(mm.deserialize("<gold>═══ Space Miner Stats ═══"));
        player.sendMessage(mm.deserialize("<gray>Level: <white>" + data.getLevel()));
        player.sendMessage(mm.deserialize("<gray>XP: <white>" + data.getExperience() + "/" + data.getExpForNextLevel()));
        player.sendMessage(mm.deserialize("<gray>Credits: <yellow>" + data.getCredits()));
        player.sendMessage(mm.deserialize("<gray>Energie: <aqua>" + data.getEnergy() + "/" + data.getMaxEnergy()));
        player.sendMessage(mm.deserialize("<gray>Planet: <white>" + data.getCurrentPlanet()));
        player.sendMessage(mm.deserialize("<gray>Prestige: <light_purple>" + data.getPrestigeLevel()));
        player.sendMessage(mm.deserialize("<gray>Planeten: <white>" + data.getUnlockedPlanets().size() + "/5"));
        player.sendMessage(mm.deserialize("<gray>Bosse: <white>" + data.getDefeatedBosses().size() + "/5"));
    }

    private void handlePrestige(Player player) {
        PlayerData data = plugin.getPlayerDataManager().getOrCreate(player.getUniqueId());
        if (data.getLevel() >= 50) {
            data.prestige();
            player.sendMessage(mm.deserialize("<gold><bold>★ PRESTIGE " + data.getPrestigeLevel() + " ★"));
            player.sendMessage(mm.deserialize("<gray>+10% Verkaufsbonus, +250 Max-Energie"));
        } else {
            player.sendMessage(mm.deserialize("<red>Du brauchst mindestens Level 50!"));
        }
    }

    private void showShipMenu(Player player) {
        player.sendMessage(mm.deserialize("<gold>═══ Raumschiffe ═══"));
        for (de.cytooxien.spaceminer.managers.ShipManager.ShipTier tier :
                de.cytooxien.spaceminer.managers.ShipManager.ShipTier.values()) {
            player.sendMessage(mm.deserialize(
                tier.getDisplayName() + " <gray>- Speed x" + tier.getSpeedMultiplier() +
                " - <yellow>" + tier.getCost() + " Credits <gray>(Lvl " + tier.getLevelRequired() + ")"
            ));
        }
        player.sendMessage(mm.deserialize("<gray>Kaufe mit: <yellow>/sm ship <name>"));
    }

    private void handleShipBuy(Player player, String tierName) {
        try {
            de.cytooxien.spaceminer.managers.ShipManager.ShipTier tier =
                de.cytooxien.spaceminer.managers.ShipManager.ShipTier.valueOf(tierName.toUpperCase());
            plugin.getShipManager().buyShip(player, tier);
        } catch (IllegalArgumentException e) {
            player.sendMessage(mm.deserialize("<red>Unbekanntes Schiff! Optionen: shuttle, fighter, cruiser, destroyer, void_runner"));
        }
    }

    private void showHelp(Player player) {
        player.sendMessage(mm.deserialize("<gold>═══ Space Miner Hilfe ═══"));
        player.sendMessage(mm.deserialize("<yellow>/sm <gray>- Hauptmenü"));
        player.sendMessage(mm.deserialize("<yellow>/sm join <gray>- Beitritt / Station erstellen"));
        player.sendMessage(mm.deserialize("<yellow>/sm station <gray>- Zurück zu deinem Raumschiff"));
        player.sendMessage(mm.deserialize("<yellow>/sm visit <Name> <gray>- Station besuchen"));
        player.sendMessage(mm.deserialize("<yellow>/sm planet [id] <gray>- Zu Planet reisen (shared!)"));
        player.sendMessage(mm.deserialize("<yellow>/sm leave <gray>- Verlassen"));
        player.sendMessage(mm.deserialize("<yellow>/sm sell [ore] [n] <gray>- Verkaufen"));
        player.sendMessage(mm.deserialize("<yellow>/sm ores <gray>- Erz-Inventar"));
        player.sendMessage(mm.deserialize("<yellow>/sm boss <gray>- Boss spawnen"));
        player.sendMessage(mm.deserialize("<yellow>/sm ship [tier] <gray>- Raumschiff kaufen"));
        player.sendMessage(mm.deserialize("<yellow>/sm stats <gray>- Statistiken"));
        player.sendMessage(mm.deserialize("<yellow>/sm prestige <gray>- Prestige-Reset"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            completions.addAll(List.of("join", "leave", "hub", "station", "visit", "planet", "sell", "ores", "machines", "boss", "stats", "prestige", "ship", "missions", "repair", "suit", "season", "help"));
            if (sender.hasPermission("spaceminer.admin")) {
                completions.addAll(List.of("meteor", "setlevel", "givecredits"));
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("planet")) {
            completions.addAll(List.of("mond", "mars", "eisplanet", "vulkanplanet", "schwarzes_loch"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("ship")) {
            completions.addAll(List.of("shuttle", "fighter", "cruiser", "destroyer", "void_runner"));
        }
        return completions.stream().filter(s -> s.startsWith(args[args.length - 1].toLowerCase())).toList();
    }

    private int parseInt(String s, int def) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return def; }
    }
    private long parseLong(String s, long def) {
        try { return Long.parseLong(s); } catch (NumberFormatException e) { return def; }
    }
}
