package fr.pikofr.minigames.spleef;

import fr.pikofr.minigames.arena.CountdownTask;
import fr.pikofr.minigames.arena.GameState;
import fr.pikofr.minigames.util.LocationUtil;
import fr.pikofr.minigames.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

public class SpleefManager implements Listener {

    private final JavaPlugin plugin;
    private final File arenasFile;

    private final Map<String, SpleefArena> arenas = new HashMap<>();
    private final Map<String, CountdownTask> countdowns = new HashMap<>();

    public SpleefManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.arenasFile = new File(plugin.getDataFolder(), "spleef_arenas.yml");
        loadArenas();
    }

    // ----------------------------------------------------------------
    // Administration
    // ----------------------------------------------------------------

    public boolean createArena(String name) {
        String key = name.toLowerCase();
        if (arenas.containsKey(key)) {
            return false;
        }
        arenas.put(key, new SpleefArena(key));
        saveArenas();
        return true;
    }

    public boolean deleteArena(String name) {
        String key = name.toLowerCase();
        SpleefArena removed = arenas.remove(key);
        if (removed == null) {
            return false;
        }
        cancelCountdown(key);
        saveArenas();
        return true;
    }

    public SpleefArena getArena(String name) {
        return arenas.get(name.toLowerCase());
    }

    public Map<String, SpleefArena> getArenas() {
        return arenas;
    }

    public void recomputeFloorSnapshot(SpleefArena arena) {
        arena.getFloorSnapshot().clear();
        Location pos1 = arena.getPos1();
        Location pos2 = arena.getPos2();
        if (pos1 == null || pos2 == null || pos1.getWorld() == null) {
            return;
        }
        int minX = (int) Math.floor(Math.min(pos1.getX(), pos2.getX()));
        int maxX = (int) Math.floor(Math.max(pos1.getX(), pos2.getX()));
        // pos1/pos2 sont les pieds du joueur qui se tenait DEBOUT SUR le sol au moment de la
        // commande (voir /spleef setpos1|setpos2) : le bloc du sol est donc un niveau EN DESSOUS
        // de leur Y, d'où le -1 pour retomber sur le bloc réellement cassable.
        int minY = (int) Math.floor(Math.min(pos1.getY(), pos2.getY())) - 1;
        int maxY = (int) Math.floor(Math.max(pos1.getY(), pos2.getY())) - 1;
        int minZ = (int) Math.floor(Math.min(pos1.getZ(), pos2.getZ()));
        int maxZ = (int) Math.floor(Math.max(pos1.getZ(), pos2.getZ()));

        Map<Location, BlockData> snapshot = arena.getFloorSnapshot();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Block block = pos1.getWorld().getBlockAt(x, y, z);
                    snapshot.put(block.getLocation(), block.getBlockData().clone());
                }
            }
        }
        markDirty();
    }

    public void markDirty() {
        saveArenas();
    }

    public void resetFloor(SpleefArena arena) {
        for (Map.Entry<Location, BlockData> entry : arena.getFloorSnapshot().entrySet()) {
            Location loc = entry.getKey();
            if (loc.getWorld() != null) {
                loc.getWorld().getBlockAt(loc).setBlockData(entry.getValue(), false);
            }
        }
    }

    // ----------------------------------------------------------------
    // Cycle de jeu
    // ----------------------------------------------------------------

    private SpleefArena findArenaOf(UUID uuid) {
        for (SpleefArena arena : arenas.values()) {
            if (arena.getWaitingPlayers().contains(uuid) || arena.getAlivePlayers().contains(uuid)) {
                return arena;
            }
        }
        return null;
    }

    public boolean join(Player player, SpleefArena arena) {
        if (!arena.isReady()) {
            MessageUtil.error(player, "Cette arène n'est pas encore configurée.");
            return false;
        }
        if (arena.getState() == GameState.RUNNING || arena.getState() == GameState.ENDING) {
            MessageUtil.error(player, "Une partie est déjà en cours sur cette arène.");
            return false;
        }
        if (findArenaOf(player.getUniqueId()) != null) {
            MessageUtil.error(player, "Tu es déjà inscrit sur une arène de spleef.");
            return false;
        }
        int maxPlayers = Math.min(arena.getSpawnPoints().size(), plugin.getConfig().getInt("spleef.max-players", 8));
        if (arena.getWaitingPlayers().size() >= maxPlayers) {
            MessageUtil.error(player, "Cette arène est complète.");
            return false;
        }

        arena.getWaitingPlayers().add(player.getUniqueId());
        if (arena.getLobbyLocation() != null) {
            player.teleport(arena.getLobbyLocation());
        }
        player.setGameMode(GameMode.SURVIVAL);
        broadcastArena(arena, "&e" + player.getName() + " &7a rejoint (&f" + arena.getWaitingPlayers().size() + "&7/&f" + minPlayers(arena) + "&7 min).");

        if (arena.getState() == GameState.WAITING && arena.getWaitingPlayers().size() >= minPlayers(arena)) {
            startCountdown(arena);
        }
        return true;
    }

    public boolean leave(Player player, boolean feedback) {
        SpleefArena arena = findArenaOf(player.getUniqueId());
        if (arena == null) {
            if (feedback) {
                MessageUtil.error(player, "Tu n'es inscrit sur aucune arène de spleef.");
            }
            return false;
        }
        boolean wasAlive = arena.getAlivePlayers().remove(player.getUniqueId());
        arena.getWaitingPlayers().remove(player.getUniqueId());
        resetPlayerState(player, arena);

        if (feedback) {
            MessageUtil.send(player, "Tu as quitté l'arène '" + arena.getName() + "'.");
        }
        broadcastArena(arena, "&e" + player.getName() + " &7a quitté la partie.");

        if (arena.getState() == GameState.STARTING && arena.getWaitingPlayers().size() < minPlayers(arena)) {
            cancelCountdown(arena.getName());
            arena.setState(GameState.WAITING);
            broadcastArena(arena, "&cPas assez de joueurs, compte à rebours annulé.");
        } else if (arena.getState() == GameState.RUNNING && wasAlive) {
            checkWinCondition(arena);
        }
        return true;
    }

    private int minPlayers(SpleefArena arena) {
        return arena.getMinPlayersOverride() != null
                ? arena.getMinPlayersOverride()
                : plugin.getConfig().getInt("spleef.min-players", 2);
    }

    private void startCountdown(SpleefArena arena) {
        arena.setState(GameState.STARTING);
        int seconds = plugin.getConfig().getInt("countdown-seconds", 15);
        int announceEvery = Math.max(1, plugin.getConfig().getInt("countdown-announce-every", 5));
        CountdownTask task = new CountdownTask(plugin, seconds,
                remaining -> {
                    if (remaining <= 5 || remaining % announceEvery == 0) {
                        broadcastArena(arena, "&7Début de la partie dans &e" + remaining + "&7s...");
                    }
                },
                () -> startGame(arena),
                cancelled -> {
                }
        );
        countdowns.put(arena.getName(), task);
        task.start();
    }

    public boolean forceStart(SpleefArena arena) {
        if (arena.getWaitingPlayers().size() < 2) {
            return false;
        }
        cancelCountdown(arena.getName());
        startGame(arena);
        return true;
    }

    private void cancelCountdown(String arenaName) {
        CountdownTask task = countdowns.remove(arenaName);
        if (task != null) {
            task.cancel();
        }
    }

    private void startGame(SpleefArena arena) {
        cancelCountdown(arena.getName());
        resetFloor(arena);

        List<UUID> players = new ArrayList<>(arena.getWaitingPlayers());
        List<Location> spawns = arena.getSpawnPoints();
        arena.getAlivePlayers().clear();
        arena.getAlivePlayers().addAll(players);
        arena.setState(GameState.RUNNING);

        for (int i = 0; i < players.size(); i++) {
            Player player = Bukkit.getPlayer(players.get(i));
            if (player == null) {
                continue;
            }
            Location spawn = spawns.get(i % spawns.size());
            player.teleport(spawn);
            player.getInventory().clear();
            player.getInventory().addItem(new ItemStack(Material.WOODEN_SHOVEL));
            player.setGameMode(GameMode.SURVIVAL);
        }
        broadcastArena(arena, "&aLa partie commence ! Faites tomber les autres joueurs.");
    }

    private void eliminate(Player player, SpleefArena arena) {
        if (!arena.getAlivePlayers().remove(player.getUniqueId())) {
            return;
        }
        player.setGameMode(GameMode.SPECTATOR);
        if (arena.getLobbyLocation() != null) {
            player.teleport(arena.getLobbyLocation());
        }
        broadcastArena(arena, "&c" + player.getName() + " est éliminé !");
        checkWinCondition(arena);
    }

    private void checkWinCondition(SpleefArena arena) {
        if (arena.getState() != GameState.RUNNING) {
            return;
        }
        if (arena.getAlivePlayers().size() <= 1) {
            UUID winner = arena.getAlivePlayers().stream().findFirst().orElse(null);
            endGame(arena, winner);
        }
    }

    private void endGame(SpleefArena arena, UUID winner) {
        arena.setState(GameState.ENDING);
        if (winner != null) {
            Player winningPlayer = Bukkit.getPlayer(winner);
            String name = winningPlayer != null ? winningPlayer.getName() : "???";
            broadcastArena(arena, "&6" + name + " remporte la partie de spleef !");
        } else {
            broadcastArena(arena, "&7Partie terminée, aucun vainqueur.");
        }

        Set<UUID> everyone = new HashSet<>(arena.getWaitingPlayers());
        everyone.addAll(arena.getAlivePlayers());
        for (UUID uuid : everyone) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                resetPlayerState(player, arena);
            }
        }
        arena.getWaitingPlayers().clear();
        arena.getAlivePlayers().clear();

        int delay = plugin.getConfig().getInt("spleef.floor-regen-delay", 3);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            resetFloor(arena);
            arena.setState(GameState.WAITING);
        }, delay * 20L);
    }

    private void resetPlayerState(Player player, SpleefArena arena) {
        player.setGameMode(GameMode.SURVIVAL);
        player.getInventory().clear();
        if (arena.getExitLocation() != null) {
            player.teleport(arena.getExitLocation());
        }
    }

    private void broadcastArena(SpleefArena arena, String message) {
        Set<UUID> everyone = new HashSet<>(arena.getWaitingPlayers());
        everyone.addAll(arena.getAlivePlayers());
        String formatted = MessageUtil.PREFIX + MessageUtil.color(message);
        for (UUID uuid : everyone) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.sendMessage(formatted);
            }
        }
    }

    // ----------------------------------------------------------------
    // Listener
    // ----------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        SpleefArena arena = findAliveArena(player.getUniqueId());
        if (arena == null) {
            return;
        }
        if (arena.getState() != GameState.RUNNING || !arena.getFloorSnapshot().containsKey(event.getBlock().getLocation())) {
            event.setCancelled(true);
            return;
        }
        event.setDropItems(false);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(BlockPlaceEvent event) {
        SpleefArena arena = findAliveArena(event.getPlayer().getUniqueId());
        if (arena != null && arena.getState() == GameState.RUNNING) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        SpleefArena arena = findAliveArena(player.getUniqueId());
        if (arena == null || arena.getState() != GameState.RUNNING) {
            return;
        }
        Location to = event.getTo();
        if (to != null && to.getY() < arena.getVoidY()) {
            eliminate(player, arena);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        SpleefArena arena = findAliveArena(player.getUniqueId());
        if (arena == null || arena.getState() != GameState.RUNNING) {
            return;
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.VOID
                || event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        SpleefArena arena = findArenaOf(event.getPlayer().getUniqueId());
        if (arena == null) {
            return;
        }
        boolean wasAlive = arena.getAlivePlayers().remove(event.getPlayer().getUniqueId());
        arena.getWaitingPlayers().remove(event.getPlayer().getUniqueId());
        if (arena.getState() == GameState.STARTING && arena.getWaitingPlayers().size() < minPlayers(arena)) {
            cancelCountdown(arena.getName());
            arena.setState(GameState.WAITING);
        } else if (arena.getState() == GameState.RUNNING && wasAlive) {
            checkWinCondition(arena);
        }
    }

    private SpleefArena findAliveArena(UUID uuid) {
        for (SpleefArena arena : arenas.values()) {
            if (arena.getAlivePlayers().contains(uuid)) {
                return arena;
            }
        }
        return null;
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
            SpleefArena arena = new SpleefArena(key);
            arena.setPos1(LocationUtil.load(section, "pos1"));
            arena.setPos2(LocationUtil.load(section, "pos2"));
            arena.setLobbyLocation(LocationUtil.load(section, "lobby"));
            if (section.isInt("minPlayers")) {
                arena.setMinPlayersOverride(section.getInt("minPlayers"));
            }
            ConfigurationSection spawnsSection = section.getConfigurationSection("spawns");
            if (spawnsSection != null) {
                for (String spawnKey : spawnsSection.getKeys(false)) {
                    Location loc = LocationUtil.load(spawnsSection, spawnKey);
                    if (loc != null) {
                        arena.addSpawnPoint(loc);
                    }
                }
            }
            arenas.put(key, arena);
            if (arena.getPos1() != null && arena.getPos2() != null) {
                recomputeFloorSnapshot(arena);
            }
        }
    }

    public void saveArenas() {
        YamlConfiguration config = new YamlConfiguration();
        for (SpleefArena arena : arenas.values()) {
            String path = "arenas." + arena.getName();
            if (arena.getPos1() != null) {
                LocationUtil.save(config, path + ".pos1", arena.getPos1());
            }
            if (arena.getPos2() != null) {
                LocationUtil.save(config, path + ".pos2", arena.getPos2());
            }
            if (arena.getLobbyLocation() != null) {
                LocationUtil.save(config, path + ".lobby", arena.getLobbyLocation());
            }
            if (arena.getMinPlayersOverride() != null) {
                config.set(path + ".minPlayers", arena.getMinPlayersOverride());
            }
            List<Location> spawns = arena.getSpawnPoints();
            for (int i = 0; i < spawns.size(); i++) {
                LocationUtil.save(config, path + ".spawns." + i, spawns.get(i));
            }
        }
        try {
            plugin.getDataFolder().mkdirs();
            config.save(arenasFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Impossible de sauvegarder spleef_arenas.yml", e);
        }
    }
}
