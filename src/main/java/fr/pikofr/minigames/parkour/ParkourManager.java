package fr.pikofr.minigames.parkour;

import fr.pikofr.minigames.util.LocationUtil;
import fr.pikofr.minigames.util.MessageUtil;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public class ParkourManager implements Listener {

    private static final int MAX_RECORDS_PER_ARENA = 10;
    /** Sous ce niveau Y (relatif au monde), le joueur est renvoyé au dernier checkpoint. */
    private static final int VOID_MARGIN = 5;

    private final JavaPlugin plugin;
    private final File arenasFile;
    private final File recordsFile;

    private final Map<String, ParkourArena> arenas = new HashMap<>();
    private final Map<UUID, ParkourSession> sessions = new HashMap<>();
    private final Map<String, List<ParkourRecord>> records = new HashMap<>();

    public ParkourManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.arenasFile = new File(plugin.getDataFolder(), "parkour_arenas.yml");
        this.recordsFile = new File(plugin.getDataFolder(), "parkour_times.yml");
        loadArenas();
        loadRecords();
    }

    // ----------------------------------------------------------------
    // Gestion des arènes (admin)
    // ----------------------------------------------------------------

    public boolean createArena(String name) {
        String key = name.toLowerCase();
        if (arenas.containsKey(key)) {
            return false;
        }
        arenas.put(key, new ParkourArena(key));
        saveArenas();
        return true;
    }

    public boolean deleteArena(String name) {
        String key = name.toLowerCase();
        if (arenas.remove(key) == null) {
            return false;
        }
        records.remove(key);
        saveArenas();
        saveRecords();
        return true;
    }

    public ParkourArena getArena(String name) {
        return arenas.get(name.toLowerCase());
    }

    public Map<String, ParkourArena> getArenas() {
        return arenas;
    }

    public void markDirty() {
        saveArenas();
    }

    // ----------------------------------------------------------------
    // Jeu
    // ----------------------------------------------------------------

    public boolean join(Player player, ParkourArena arena) {
        if (!arena.isReady()) {
            MessageUtil.error(player, "Ce parcours n'est pas encore configuré (départ/arrivée manquants).");
            return false;
        }
        leave(player, false);
        sessions.put(player.getUniqueId(), new ParkourSession(arena.getName(), System.currentTimeMillis()));
        player.teleport(arena.getStartLocation());
        player.setGameMode(GameMode.ADVENTURE);
        MessageUtil.send(player, "Parkour '" + arena.getName() + "' démarré ! Le chrono tourne.");
        return true;
    }

    public boolean leave(Player player, boolean feedback) {
        ParkourSession session = sessions.remove(player.getUniqueId());
        if (session == null) {
            if (feedback) {
                MessageUtil.error(player, "Tu ne fais pas de parkour en ce moment.");
            }
            return false;
        }
        ParkourArena arena = arenas.get(session.getArenaName());
        player.setGameMode(GameMode.SURVIVAL);
        if (arena != null && arena.getExitLocation() != null) {
            player.teleport(arena.getExitLocation());
        }
        if (feedback) {
            MessageUtil.send(player, "Tu as quitté le parkour.");
        }
        return true;
    }

    public void resetSession(Player player) {
        ParkourSession session = sessions.get(player.getUniqueId());
        if (session == null) {
            MessageUtil.error(player, "Tu ne fais pas de parkour en ce moment.");
            return;
        }
        ParkourArena arena = arenas.get(session.getArenaName());
        if (arena == null) {
            return;
        }
        sessions.put(player.getUniqueId(), new ParkourSession(arena.getName(), System.currentTimeMillis()));
        player.teleport(arena.getStartLocation());
        MessageUtil.send(player, "Chrono réinitialisé.");
    }

    public List<ParkourRecord> getTop(String arenaName, int limit) {
        List<ParkourRecord> list = records.getOrDefault(arenaName.toLowerCase(), new ArrayList<>());
        List<ParkourRecord> copy = new ArrayList<>(list);
        copy.sort(Comparator.naturalOrder());
        if (copy.size() > limit) {
            return copy.subList(0, limit);
        }
        return copy;
    }

    // ----------------------------------------------------------------
    // Listener
    // ----------------------------------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        ParkourSession session = sessions.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        Location to = event.getTo();
        Location from = event.getFrom();
        if (to == null) {
            return;
        }
        // On évite de retraiter le même bloc à chaque micro-mouvement.
        if (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY() && from.getBlockZ() == to.getBlockZ()) {
            return;
        }

        ParkourArena arena = arenas.get(session.getArenaName());
        if (arena == null) {
            sessions.remove(player.getUniqueId());
            return;
        }

        // Chute dans le vide -> retour au départ (ou dernier checkpoint validé).
        if (arena.getStartLocation() != null && to.getY() < arena.getStartLocation().getY() - VOID_MARGIN) {
            Location back = lastCheckpointLocation(arena, session);
            player.teleport(back);
            MessageUtil.error(player, "Retour au dernier checkpoint.");
            return;
        }

        List<Location> checkpoints = arena.getCheckpoints();
        int nextIndex = session.getNextCheckpointIndex();
        if (nextIndex < checkpoints.size() && isAtBlock(to, checkpoints.get(nextIndex))) {
            session.advanceCheckpoint();
            MessageUtil.send(player, "Checkpoint " + (nextIndex + 1) + "/" + checkpoints.size() + " !");
            return;
        }

        if (arena.getFinishLocation() != null && isAtBlock(to, arena.getFinishLocation())) {
            finish(player, arena, session);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    private Location lastCheckpointLocation(ParkourArena arena, ParkourSession session) {
        int index = session.getNextCheckpointIndex() - 1;
        if (index >= 0 && index < arena.getCheckpoints().size()) {
            return arena.getCheckpoints().get(index);
        }
        return arena.getStartLocation();
    }

    private boolean isAtBlock(Location a, Location b) {
        if (b == null || a.getWorld() == null || b.getWorld() == null) {
            return false;
        }
        return a.getWorld().equals(b.getWorld())
                && a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }

    private void finish(Player player, ParkourArena arena, ParkourSession session) {
        long elapsed = session.elapsedMillis();
        sessions.remove(player.getUniqueId());
        player.setGameMode(GameMode.SURVIVAL);
        if (arena.getExitLocation() != null) {
            player.teleport(arena.getExitLocation());
        }

        List<ParkourRecord> list = records.computeIfAbsent(arena.getName(), k -> new ArrayList<>());
        list.removeIf(r -> r.getUuid().equals(player.getUniqueId()));
        list.add(new ParkourRecord(player.getUniqueId(), player.getName(), elapsed));
        list.sort(Comparator.naturalOrder());
        while (list.size() > MAX_RECORDS_PER_ARENA) {
            list.remove(list.size() - 1);
        }
        saveRecords();

        player.sendMessage(MessageUtil.PREFIX + ChatColor.GREEN + "Parcours terminé en "
                + ChatColor.GOLD + ParkourRecord.format(elapsed) + ChatColor.GREEN + " !");
    }

    // ----------------------------------------------------------------
    // Persistance
    // ----------------------------------------------------------------

    private void loadArenas() {
        if (!arenasFile.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(arenasFile);
        ConfigurationSection root = config.getConfigurationSection("arenas");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(key);
            if (section == null) {
                continue;
            }
            ParkourArena arena = new ParkourArena(key);
            arena.setStartLocation(LocationUtil.load(section, "start"));
            arena.setFinishLocation(LocationUtil.load(section, "finish"));
            arena.setLobbyLocation(LocationUtil.load(section, "lobby"));
            ConfigurationSection checkpointsSection = section.getConfigurationSection("checkpoints");
            if (checkpointsSection != null) {
                List<String> keys = new ArrayList<>(checkpointsSection.getKeys(false));
                keys.sort(Comparator.comparingInt(Integer::parseInt));
                for (String cpKey : keys) {
                    Location loc = LocationUtil.load(checkpointsSection, cpKey);
                    if (loc != null) {
                        arena.addCheckpoint(loc);
                    }
                }
            }
            arenas.put(key, arena);
        }
    }

    public void saveArenas() {
        YamlConfiguration config = new YamlConfiguration();
        for (ParkourArena arena : arenas.values()) {
            String path = "arenas." + arena.getName();
            if (arena.getStartLocation() != null) {
                LocationUtil.save(config, path + ".start", arena.getStartLocation());
            }
            if (arena.getFinishLocation() != null) {
                LocationUtil.save(config, path + ".finish", arena.getFinishLocation());
            }
            if (arena.getLobbyLocation() != null) {
                LocationUtil.save(config, path + ".lobby", arena.getLobbyLocation());
            }
            List<Location> checkpoints = arena.getCheckpoints();
            for (int i = 0; i < checkpoints.size(); i++) {
                LocationUtil.save(config, path + ".checkpoints." + i, checkpoints.get(i));
            }
        }
        try {
            plugin.getDataFolder().mkdirs();
            config.save(arenasFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Impossible de sauvegarder parkour_arenas.yml", e);
        }
    }

    private void loadRecords() {
        if (!recordsFile.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(recordsFile);
        ConfigurationSection root = config.getConfigurationSection("records");
        if (root == null) {
            return;
        }
        for (String arenaName : root.getKeys(false)) {
            List<Map<?, ?>> rawList = root.getMapList(arenaName);
            List<ParkourRecord> list = new ArrayList<>();
            for (Map<?, ?> raw : rawList) {
                try {
                    UUID uuid = UUID.fromString(String.valueOf(raw.get("uuid")));
                    String name = String.valueOf(raw.get("player"));
                    long millis = Long.parseLong(String.valueOf(raw.get("millis")));
                    list.add(new ParkourRecord(uuid, name, millis));
                } catch (Exception ignored) {
                    // Entrée corrompue, on l'ignore.
                }
            }
            records.put(arenaName, list);
        }
    }

    private void saveRecords() {
        YamlConfiguration config = new YamlConfiguration();
        for (Map.Entry<String, List<ParkourRecord>> entry : records.entrySet()) {
            List<Map<String, Object>> serialized = new ArrayList<>();
            for (ParkourRecord record : entry.getValue()) {
                Map<String, Object> map = new HashMap<>();
                map.put("uuid", record.getUuid().toString());
                map.put("player", record.getPlayerName());
                map.put("millis", record.getMillis());
                serialized.add(map);
            }
            config.set("records." + entry.getKey(), serialized);
        }
        try {
            plugin.getDataFolder().mkdirs();
            config.save(recordsFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Impossible de sauvegarder parkour_times.yml", e);
        }
    }
}
