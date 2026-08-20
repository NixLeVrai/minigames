package fr.pikofr.minigames.bedwars;

import fr.pikofr.minigames.arena.CountdownTask;
import fr.pikofr.minigames.arena.GameState;
import fr.pikofr.minigames.util.LocationUtil;
import fr.pikofr.minigames.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Bed;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public class BedwarsManager implements Listener {

    public static final String SHOP_TITLE = ChatColor.DARK_GRAY + "Boutique Bedwars";

    private static final List<ShopItem> SHOP_ITEMS = Arrays.asList(
            new ShopItem(10, Material.WHITE_WOOL, 16, "Laine (pont)", Material.IRON_INGOT, 4),
            new ShopItem(11, Material.STONE_SWORD, 1, "Épée en pierre", Material.IRON_INGOT, 10),
            new ShopItem(12, Material.BOW, 1, "Arc", Material.GOLD_INGOT, 12),
            new ShopItem(13, Material.ARROW, 4, "Flèches", Material.GOLD_INGOT, 2),
            new ShopItem(14, Material.IRON_PICKAXE, 1, "Pioche en fer", Material.IRON_INGOT, 10),
            new ShopItem(15, Material.WOODEN_AXE, 1, "Hache en bois", Material.IRON_INGOT, 10),
            new ShopItem(16, Material.TNT, 1, "TNT", Material.GOLD_INGOT, 4),
            new ShopItem(17, Material.ENDER_PEARL, 1, "Perle d'Ender", Material.DIAMOND, 1)
    );

    private static final List<Material> ALLOWED_GENERATOR_MATERIALS = Arrays.asList(
            Material.IRON_INGOT, Material.GOLD_INGOT, Material.DIAMOND, Material.EMERALD
    );

    private final JavaPlugin plugin;
    private final File arenasFile;

    private final Map<String, BedwarsArena> arenas = new HashMap<>();
    private final Map<String, CountdownTask> countdowns = new HashMap<>();
    private final Map<String, BukkitTask> generatorTasks = new HashMap<>();

    public BedwarsManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.arenasFile = new File(plugin.getDataFolder(), "bedwars_arenas.yml");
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
        arenas.put(key, new BedwarsArena(key));
        saveArenas();
        return true;
    }

    public boolean deleteArena(String name) {
        String key = name.toLowerCase();
        BedwarsArena removed = arenas.remove(key);
        if (removed == null) {
            return false;
        }
        cancelCountdown(key);
        stopGenerators(key);
        saveArenas();
        return true;
    }

    public BedwarsArena getArena(String name) {
        return arenas.get(name.toLowerCase());
    }

    public Map<String, BedwarsArena> getArenas() {
        return arenas;
    }

    public void markDirty() {
        saveArenas();
    }

    public String addTeam(BedwarsArena arena, String teamName, String colorName) {
        int maxTeams = plugin.getConfig().getInt("bedwars.max-teams", 4);
        if (arena.getTeams().size() >= maxTeams) {
            return "Nombre maximum d'équipes atteint (" + maxTeams + ").";
        }
        String key = teamName.toLowerCase();
        if (arena.getTeams().containsKey(key)) {
            return "Une équipe avec ce nom existe déjà sur cette arène.";
        }
        ChatColor color;
        try {
            color = ChatColor.valueOf(colorName.toUpperCase());
        } catch (IllegalArgumentException e) {
            return "Couleur invalide. Exemples: RED, BLUE, GREEN, YELLOW, AQUA, LIGHT_PURPLE.";
        }
        arena.getTeams().put(key, new BedwarsTeam(key, color));
        saveArenas();
        return null;
    }

    /** Capture le lit visé par le joueur (les deux blocs) pour l'équipe donnée. */
    public String setBed(Player player, BedwarsTeam team) {
        Block block = player.getTargetBlockExact(6);
        if (block == null || !block.getType().name().endsWith("_BED")) {
            return "Regarde un lit valide (à moins de 6 blocs) puis réessaie.";
        }
        List<Location> beds = new ArrayList<>();
        beds.add(block.getLocation());
        BlockData data = block.getBlockData();
        if (data instanceof Bed bedData) {
            BlockFace facing = bedData.getFacing();
            Block other = bedData.getPart() == Bed.Part.HEAD
                    ? block.getRelative(facing.getOppositeFace())
                    : block.getRelative(facing);
            beds.add(other.getLocation());
        }
        team.getBedBlocks().clear();
        team.getBedBlocks().addAll(beds);
        saveArenas();
        return null;
    }

    public void setSpawn(BedwarsTeam team, Location location) {
        team.setSpawnLocation(location);
        saveArenas();
    }

    public void setLobby(BedwarsArena arena, Location location) {
        arena.setLobbyLocation(location);
        saveArenas();
    }

    public String addGenerator(BedwarsArena arena, Location location, String materialName) {
        Material material = Material.matchMaterial(materialName.toUpperCase());
        if (material == null || !ALLOWED_GENERATOR_MATERIALS.contains(material)) {
            return "Matériau invalide. Choix possibles: IRON_INGOT, GOLD_INGOT, DIAMOND, EMERALD.";
        }
        arena.getGenerators().add(new Generator(location, material));
        saveArenas();
        return null;
    }

    // ----------------------------------------------------------------
    // Cycle de jeu
    // ----------------------------------------------------------------

    private BedwarsArena findArenaOf(UUID uuid) {
        for (BedwarsArena arena : arenas.values()) {
            if (arena.getPlayerTeams().containsKey(uuid)) {
                return arena;
            }
        }
        return null;
    }

    public String join(Player player, BedwarsArena arena, String teamNameOrNull) {
        if (!arena.isReady()) {
            return "Cette arène n'est pas encore configurée (il faut au moins 2 équipes prêtes).";
        }
        if (arena.getState() == GameState.RUNNING || arena.getState() == GameState.ENDING) {
            return "Une partie est déjà en cours sur cette arène.";
        }
        if (findArenaOf(player.getUniqueId()) != null) {
            return "Tu es déjà inscrit sur une partie de bedwars.";
        }
        int maxPerTeam = plugin.getConfig().getInt("bedwars.max-players-per-team", 2);

        BedwarsTeam team;
        if (teamNameOrNull != null) {
            team = arena.getTeams().get(teamNameOrNull.toLowerCase());
            if (team == null) {
                return "Cette équipe n'existe pas.";
            }
            if (team.getMembers().size() >= maxPerTeam) {
                return "Cette équipe est complète.";
            }
        } else {
            team = arena.getTeams().values().stream()
                    .filter(t -> t.getMembers().size() < maxPerTeam)
                    .min((a, b) -> Integer.compare(a.getMembers().size(), b.getMembers().size()))
                    .orElse(null);
            if (team == null) {
                return "Toutes les équipes sont complètes.";
            }
        }

        team.getMembers().add(player.getUniqueId());
        arena.getPlayerTeams().put(player.getUniqueId(), team.getName());
        if (arena.getLobbyLocation() != null) {
            player.teleport(arena.getLobbyLocation());
        }
        player.setGameMode(GameMode.SURVIVAL);
        broadcastArena(arena, team.getColor() + player.getName() + " &7a rejoint l'équipe " + team.getColor() + team.getName()
                + " &7(&f" + arena.totalPlayers() + "&7 joueurs).");

        if (arena.getState() == GameState.WAITING && arena.totalPlayers() >= 2 && arena.activeTeamCount() >= 2) {
            startCountdown(arena);
        }
        return null;
    }

    public boolean leave(Player player, boolean feedback) {
        BedwarsArena arena = findArenaOf(player.getUniqueId());
        if (arena == null) {
            if (feedback) {
                MessageUtil.error(player, "Tu n'es inscrit sur aucune partie de bedwars.");
            }
            return false;
        }
        BedwarsTeam team = arena.getTeamOf(player.getUniqueId());
        if (team != null) {
            team.getMembers().remove(player.getUniqueId());
            team.getEliminated().remove(player.getUniqueId());
        }
        arena.getPlayerTeams().remove(player.getUniqueId());
        resetPlayerState(player, arena);

        if (feedback) {
            MessageUtil.send(player, "Tu as quitté la partie de bedwars.");
        }
        broadcastArena(arena, "&e" + player.getName() + " &7a quitté la partie.");

        if (arena.getState() == GameState.STARTING && (arena.totalPlayers() < 2 || arena.activeTeamCount() < 2)) {
            cancelCountdown(arena.getName());
            arena.setState(GameState.WAITING);
            broadcastArena(arena, "&cPas assez de joueurs, compte à rebours annulé.");
        } else if (arena.getState() == GameState.RUNNING) {
            checkWinCondition(arena);
        }
        return true;
    }

    private void startCountdown(BedwarsArena arena) {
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

    public boolean forceStart(BedwarsArena arena) {
        if (arena.totalPlayers() < 2 || arena.activeTeamCount() < 2) {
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

    private void startGame(BedwarsArena arena) {
        cancelCountdown(arena.getName());
        arena.setState(GameState.RUNNING);

        for (BedwarsTeam team : arena.getTeams().values()) {
            if (team.getMembers().isEmpty()) {
                continue;
            }
            team.setBedDestroyed(false);
            team.getEliminated().clear();
            for (UUID uuid : team.getMembers()) {
                Player player = Bukkit.getPlayer(uuid);
                if (player == null) {
                    continue;
                }
                if (team.getSpawnLocation() != null) {
                    player.teleport(team.getSpawnLocation());
                }
                giveKit(player, team);
            }
        }

        startGenerators(arena);
        broadcastArena(arena, "&aLa partie commence ! Protégez votre lit et détruisez ceux des adversaires.");
    }

    private void startGenerators(BedwarsArena arena) {
        int interval = plugin.getConfig().getInt("bedwars.generator-interval-seconds", 5);
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Generator generator : arena.getGenerators()) {
                Location loc = generator.getLocation();
                if (loc.getWorld() == null) {
                    continue;
                }
                Location dropAt = loc.clone().add(0.5, 0.6, 0.5);
                loc.getWorld().dropItemNaturally(dropAt, new ItemStack(generator.getMaterial()));
            }
        }, interval * 20L, interval * 20L);
        generatorTasks.put(arena.getName(), task);
    }

    private void stopGenerators(String arenaName) {
        BukkitTask task = generatorTasks.remove(arenaName);
        if (task != null) {
            task.cancel();
        }
    }

    private void giveKit(Player player, BedwarsTeam team) {
        PlayerInventory inv = player.getInventory();
        inv.clear();
        inv.addItem(new ItemStack(Material.WOODEN_SWORD));

        Color color = chatColorToColor(team.getColor());
        inv.setHelmet(dye(new ItemStack(Material.LEATHER_HELMET), color));
        inv.setChestplate(dye(new ItemStack(Material.LEATHER_CHESTPLATE), color));
        inv.setLeggings(dye(new ItemStack(Material.LEATHER_LEGGINGS), color));
        inv.setBoots(dye(new ItemStack(Material.LEATHER_BOOTS), color));

        player.setGameMode(GameMode.SURVIVAL);
    }

    private ItemStack dye(ItemStack stack, Color color) {
        if (stack.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(color);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private Color chatColorToColor(ChatColor color) {
        switch (color) {
            case RED:
                return Color.RED;
            case BLUE:
                return Color.BLUE;
            case DARK_GREEN:
            case GREEN:
                return Color.GREEN;
            case YELLOW:
                return Color.YELLOW;
            case AQUA:
                return Color.AQUA;
            case LIGHT_PURPLE:
                return Color.FUCHSIA;
            case DARK_PURPLE:
                return Color.PURPLE;
            case GOLD:
                return Color.ORANGE;
            case GRAY:
            case DARK_GRAY:
                return Color.GRAY;
            case BLACK:
                return Color.BLACK;
            default:
                return Color.WHITE;
        }
    }

    private void checkWinCondition(BedwarsArena arena) {
        if (arena.getState() != GameState.RUNNING) {
            return;
        }
        List<BedwarsTeam> active = new ArrayList<>();
        for (BedwarsTeam team : arena.getTeams().values()) {
            if (!team.getMembers().isEmpty()) {
                active.add(team);
            }
        }
        List<BedwarsTeam> remaining = new ArrayList<>();
        for (BedwarsTeam team : active) {
            if (!team.isDefeated()) {
                remaining.add(team);
            }
        }
        if (remaining.size() <= 1) {
            endGame(arena, remaining.isEmpty() ? null : remaining.get(0));
        }
    }

    private void endGame(BedwarsArena arena, BedwarsTeam winner) {
        arena.setState(GameState.ENDING);
        stopGenerators(arena.getName());

        if (winner != null) {
            broadcastArena(arena, "&6L'équipe " + winner.getColor() + winner.getName() + "&6 remporte la partie !");
        } else {
            broadcastArena(arena, "&7Partie terminée, aucune équipe victorieuse.");
        }

        for (BedwarsTeam team : arena.getTeams().values()) {
            for (UUID uuid : new ArrayList<>(team.getMembers())) {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null) {
                    resetPlayerState(player, arena);
                }
            }
            team.resetForNewGame();
        }
        arena.getPlayerTeams().clear();
        arena.setState(GameState.WAITING);
    }

    private void resetPlayerState(Player player, BedwarsArena arena) {
        player.setGameMode(GameMode.SURVIVAL);
        player.getInventory().clear();
        player.getInventory().setHelmet(null);
        player.getInventory().setChestplate(null);
        player.getInventory().setLeggings(null);
        player.getInventory().setBoots(null);
        if (arena.getLobbyLocation() != null) {
            player.teleport(arena.getLobbyLocation());
        }
    }

    private void broadcastArena(BedwarsArena arena, String message) {
        String formatted = MessageUtil.PREFIX + MessageUtil.color(message);
        for (UUID uuid : arena.getPlayerTeams().keySet()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.sendMessage(formatted);
            }
        }
    }

    // ----------------------------------------------------------------
    // Boutique
    // ----------------------------------------------------------------

    public void openShop(Player player) {
        ShopHolder holder = new ShopHolder();
        Inventory inventory = Bukkit.createInventory(holder, 27, SHOP_TITLE);
        holder.setInventory(inventory);
        for (ShopItem item : SHOP_ITEMS) {
            inventory.setItem(item.getSlot(), item.toDisplayStack());
        }
        player.openInventory(inventory);
    }

    @EventHandler
    public void onShopClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ShopHolder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int slot = event.getRawSlot();
        ShopItem shopItem = null;
        for (ShopItem item : SHOP_ITEMS) {
            if (item.getSlot() == slot) {
                shopItem = item;
                break;
            }
        }
        if (shopItem == null) {
            return;
        }
        int owned = 0;
        for (ItemStack stack : player.getInventory().all(shopItem.getCostMaterial()).values()) {
            owned += stack.getAmount();
        }
        if (owned < shopItem.getCostAmount()) {
            MessageUtil.error(player, "Il te manque des ressources pour acheter ça.");
            return;
        }
        player.getInventory().removeItem(new ItemStack(shopItem.getCostMaterial(), shopItem.getCostAmount()));
        player.getInventory().addItem(new ItemStack(shopItem.getMaterial(), shopItem.getAmount()));
        MessageUtil.send(player, "Achat effectué.");
    }

    // ----------------------------------------------------------------
    // Listener
    // ----------------------------------------------------------------

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Location loc = event.getBlock().getLocation();
        for (BedwarsArena arena : arenas.values()) {
            if (arena.getState() != GameState.RUNNING) {
                continue;
            }
            for (BedwarsTeam team : arena.getTeams().values()) {
                if (!team.getBedBlocks().contains(loc)) {
                    continue;
                }
                if (team.isBedDestroyed()) {
                    return;
                }
                BedwarsTeam breakerTeam = arena.getTeamOf(event.getPlayer().getUniqueId());
                if (breakerTeam == team) {
                    event.setCancelled(true);
                    MessageUtil.error(event.getPlayer(), "Tu ne peux pas casser ton propre lit.");
                    return;
                }
                team.setBedDestroyed(true);
                broadcastArena(arena, "&c" + team.getColor() + "Le lit de l'équipe " + team.getName()
                        + " &ca été détruit par " + event.getPlayer().getName() + " !");
                return;
            }
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        BedwarsArena arena = findArenaOf(player.getUniqueId());
        if (arena == null || arena.getState() != GameState.RUNNING) {
            return;
        }
        BedwarsTeam team = arena.getTeamOf(player.getUniqueId());
        if (team == null) {
            return;
        }
        if (team.isBedDestroyed()) {
            team.getEliminated().add(player.getUniqueId());
            broadcastArena(arena, "&c" + player.getName() + " est définitivement éliminé !");
            checkWinCondition(arena);
        } else {
            broadcastArena(arena, "&e" + player.getName() + " est mort et va réapparaître.");
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        BedwarsArena arena = findArenaOf(player.getUniqueId());
        if (arena == null || arena.getState() != GameState.RUNNING) {
            return;
        }
        BedwarsTeam team = arena.getTeamOf(player.getUniqueId());
        if (team == null) {
            return;
        }
        if (team.getEliminated().contains(player.getUniqueId())) {
            Location loc = arena.getLobbyLocation() != null ? arena.getLobbyLocation() : team.getSpawnLocation();
            if (loc != null) {
                event.setRespawnLocation(loc);
            }
            Bukkit.getScheduler().runTask(plugin, () -> player.setGameMode(GameMode.SPECTATOR));
        } else {
            Location spawn = team.getSpawnLocation() != null ? team.getSpawnLocation() : arena.getLobbyLocation();
            if (spawn != null) {
                event.setRespawnLocation(spawn);
            }
            Bukkit.getScheduler().runTask(plugin, () -> giveKit(player, team));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        BedwarsArena arena = findArenaOf(event.getPlayer().getUniqueId());
        if (arena == null) {
            return;
        }
        BedwarsTeam team = arena.getTeamOf(event.getPlayer().getUniqueId());
        if (team != null) {
            team.getMembers().remove(event.getPlayer().getUniqueId());
        }
        arena.getPlayerTeams().remove(event.getPlayer().getUniqueId());

        if (arena.getState() == GameState.STARTING && (arena.totalPlayers() < 2 || arena.activeTeamCount() < 2)) {
            cancelCountdown(arena.getName());
            arena.setState(GameState.WAITING);
        } else if (arena.getState() == GameState.RUNNING) {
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
            BedwarsArena arena = new BedwarsArena(key);
            arena.setLobbyLocation(LocationUtil.load(section, "lobby"));

            ConfigurationSection teamsSection = section.getConfigurationSection("teams");
            if (teamsSection != null) {
                for (String teamKey : teamsSection.getKeys(false)) {
                    ConfigurationSection teamSection = teamsSection.getConfigurationSection(teamKey);
                    if (teamSection == null) {
                        continue;
                    }
                    ChatColor color;
                    try {
                        color = ChatColor.valueOf(teamSection.getString("color", "WHITE"));
                    } catch (IllegalArgumentException e) {
                        color = ChatColor.WHITE;
                    }
                    BedwarsTeam team = new BedwarsTeam(teamKey, color);
                    team.setSpawnLocation(LocationUtil.load(teamSection, "spawn"));
                    ConfigurationSection bedSection = teamSection.getConfigurationSection("bed");
                    if (bedSection != null) {
                        for (String bedKey : bedSection.getKeys(false)) {
                            Location loc = LocationUtil.load(bedSection, bedKey);
                            if (loc != null) {
                                team.getBedBlocks().add(loc);
                            }
                        }
                    }
                    arena.getTeams().put(teamKey, team);
                }
            }

            ConfigurationSection gensSection = section.getConfigurationSection("generators");
            if (gensSection != null) {
                for (String genKey : gensSection.getKeys(false)) {
                    ConfigurationSection genSection = gensSection.getConfigurationSection(genKey);
                    if (genSection == null) {
                        continue;
                    }
                    Location loc = LocationUtil.load(genSection, "location");
                    String materialName = genSection.getString("material", "IRON_INGOT");
                    Material material = Material.matchMaterial(materialName);
                    if (loc != null && material != null) {
                        arena.getGenerators().add(new Generator(loc, material));
                    }
                }
            }

            arenas.put(key, arena);
        }
    }

    public void saveArenas() {
        YamlConfiguration config = new YamlConfiguration();
        for (BedwarsArena arena : arenas.values()) {
            String path = "arenas." + arena.getName();
            if (arena.getLobbyLocation() != null) {
                LocationUtil.save(config, path + ".lobby", arena.getLobbyLocation());
            }
            for (BedwarsTeam team : arena.getTeams().values()) {
                String teamPath = path + ".teams." + team.getName();
                config.set(teamPath + ".color", team.getColor().name());
                if (team.getSpawnLocation() != null) {
                    LocationUtil.save(config, teamPath + ".spawn", team.getSpawnLocation());
                }
                List<Location> beds = team.getBedBlocks();
                for (int i = 0; i < beds.size(); i++) {
                    LocationUtil.save(config, teamPath + ".bed." + i, beds.get(i));
                }
            }
            List<Generator> generators = arena.getGenerators();
            for (int i = 0; i < generators.size(); i++) {
                Generator generator = generators.get(i);
                String genPath = path + ".generators." + i;
                LocationUtil.save(config, genPath + ".location", generator.getLocation());
                config.set(genPath + ".material", generator.getMaterial().name());
            }
        }
        try {
            plugin.getDataFolder().mkdirs();
            config.save(arenasFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Impossible de sauvegarder bedwars_arenas.yml", e);
        }
    }
}
