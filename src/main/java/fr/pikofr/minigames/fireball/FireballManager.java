package fr.pikofr.minigames.fireball;

import fr.pikofr.minigames.arena.CountdownTask;
import fr.pikofr.minigames.arena.GameState;
import fr.pikofr.minigames.util.LocationUtil;
import fr.pikofr.minigames.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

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

public class FireballManager implements Listener {

    private static final long SHOT_COOLDOWN_MILLIS = 350L;

    private final JavaPlugin plugin;
    private final File arenasFile;

    private final Map<String, FireballArena> arenas = new HashMap<>();
    private final Map<String, CountdownTask> countdowns = new HashMap<>();
    private final Map<UUID, Long> lastShot = new HashMap<>();

    public FireballManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.arenasFile = new File(plugin.getDataFolder(), "fireball_arenas.yml");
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
        arenas.put(key, new FireballArena(key));
        saveArenas();
        return true;
    }

    public boolean deleteArena(String name) {
        String key = name.toLowerCase();
        FireballArena removed = arenas.remove(key);
        if (removed == null) {
            return false;
        }
        cancelCountdown(key);
        saveArenas();
        return true;
    }

    public FireballArena getArena(String name) {
        return arenas.get(name.toLowerCase());
    }

    public Map<String, FireballArena> getArenas() {
        return arenas;
    }

    public void markDirty() {
        saveArenas();
    }

    // ----------------------------------------------------------------
    // Cycle de jeu
    // ----------------------------------------------------------------

    private FireballArena findArenaOf(UUID uuid) {
        for (FireballArena arena : arenas.values()) {
            if (arena.getWaitingPlayers().contains(uuid) || arena.getAlivePlayers().contains(uuid)) {
                return arena;
            }
        }
        return null;
    }

    private FireballArena findAliveArena(UUID uuid) {
        for (FireballArena arena : arenas.values()) {
            if (arena.getAlivePlayers().contains(uuid)) {
                return arena;
            }
        }
        return null;
    }

    public boolean join(Player player, FireballArena arena) {
        if (!arena.isReady()) {
            MessageUtil.error(player, "Cette arène n'est pas encore configurée.");
            return false;
        }
        if (arena.getState() == GameState.RUNNING || arena.getState() == GameState.ENDING) {
            MessageUtil.error(player, "Une partie est déjà en cours sur cette arène.");
            return false;
        }
        if (findArenaOf(player.getUniqueId()) != null) {
            MessageUtil.error(player, "Tu es déjà inscrit sur une arène de fireball fight.");
            return false;
        }
        int maxPlayers = Math.min(arena.getSpawnPoints().size(), plugin.getConfig().getInt("fireball.max-players", 12));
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
        FireballArena arena = findArenaOf(player.getUniqueId());
        if (arena == null) {
            if (feedback) {
                MessageUtil.error(player, "Tu n'es inscrit sur aucune arène de fireball fight.");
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

    private int minPlayers(FireballArena arena) {
        return arena.getMinPlayersOverride() != null
                ? arena.getMinPlayersOverride()
                : plugin.getConfig().getInt("fireball.min-players", 2);
    }

    private void startCountdown(FireballArena arena) {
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

    public boolean forceStart(FireballArena arena) {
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

    private void startGame(FireballArena arena) {
        cancelCountdown(arena.getName());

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
            player.getInventory().addItem(new ItemStack(Material.FIRE_CHARGE));
            player.setGameMode(GameMode.SURVIVAL);
            player.setHealth(20.0);
            player.setFireTicks(0);
        }
        broadcastArena(arena, "&aLa partie commence ! Propulsez les autres joueurs hors de la plateforme.");
    }

    private void eliminate(Player player, FireballArena arena) {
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

    private void checkWinCondition(FireballArena arena) {
        if (arena.getState() != GameState.RUNNING) {
            return;
        }
        if (arena.getAlivePlayers().size() <= 1) {
            UUID winner = arena.getAlivePlayers().stream().findFirst().orElse(null);
            endGame(arena, winner);
        }
    }

    private void endGame(FireballArena arena, UUID winner) {
        arena.setState(GameState.ENDING);
        if (winner != null) {
            Player winningPlayer = Bukkit.getPlayer(winner);
            String name = winningPlayer != null ? winningPlayer.getName() : "???";
            broadcastArena(arena, "&6" + name + " remporte le fireball fight !");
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
        arena.setState(GameState.WAITING);
    }

    private void resetPlayerState(Player player, FireballArena arena) {
        player.setGameMode(GameMode.SURVIVAL);
        player.getInventory().clear();
        player.setFireTicks(0);
        if (arena.getExitLocation() != null) {
            player.teleport(arena.getExitLocation());
        }
    }

    private void broadcastArena(FireballArena arena, String message) {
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
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getItem() == null || event.getItem().getType() != Material.FIRE_CHARGE) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        FireballArena arena = findAliveArena(player.getUniqueId());
        if (arena == null || arena.getState() != GameState.RUNNING) {
            return;
        }
        event.setCancelled(true);

        long now = System.currentTimeMillis();
        long last = lastShot.getOrDefault(player.getUniqueId(), 0L);
        if (now - last < SHOT_COOLDOWN_MILLIS) {
            return;
        }
        lastShot.put(player.getUniqueId(), now);

        Vector direction = player.getEyeLocation().getDirection();
        Location spawnLoc = player.getEyeLocation().add(direction.clone().multiply(1.2));
        Fireball fireball = player.getWorld().spawn(spawnLoc, Fireball.class);
        fireball.setShooter(player);
        fireball.setIsIncendiary(false);
        fireball.setYield(0f);
        fireball.setDirection(direction);
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent event) {
        if (event.getEntity() instanceof Fireball) {
            event.blockList().clear();
            event.setYield(0f);
        }
    }

    @EventHandler
    public void onCombust(EntityCombustEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        FireballArena arena = findAliveArena(player.getUniqueId());
        if (arena != null && arena.getState() == GameState.RUNNING) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        FireballArena arena = findAliveArena(player.getUniqueId());
        if (arena == null || arena.getState() != GameState.RUNNING) {
            return;
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || event.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) {
            // On garde le recul de l'explosion mais on annule les dégâts :
            // mettre setDamage(0) préserve le knockback, contrairement à cancel().
            event.setDamage(0.0);
        } else {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent event) {
        FireballArena arena = findAliveArena(event.getPlayer().getUniqueId());
        if (arena != null && arena.getState() == GameState.RUNNING) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(BlockPlaceEvent event) {
        FireballArena arena = findAliveArena(event.getPlayer().getUniqueId());
        if (arena != null && arena.getState() == GameState.RUNNING) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        FireballArena arena = findAliveArena(player.getUniqueId());
        if (arena == null || arena.getState() != GameState.RUNNING) {
            return;
        }
        Location to = event.getTo();
        if (to != null && to.getY() < arena.getVoidY()) {
            eliminate(player, arena);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        FireballArena arena = findArenaOf(event.getPlayer().getUniqueId());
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
            FireballArena arena = new FireballArena(key);
            arena.setFloorReference(LocationUtil.load(section, "floor"));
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
        }
    }

    public void saveArenas() {
        YamlConfiguration config = new YamlConfiguration();
        for (FireballArena arena : arenas.values()) {
            String path = "arenas." + arena.getName();
            if (arena.getFloorReference() != null) {
                LocationUtil.save(config, path + ".floor", arena.getFloorReference());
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
            plugin.getLogger().log(Level.SEVERE, "Impossible de sauvegarder fireball_arenas.yml", e);
        }
    }
}
