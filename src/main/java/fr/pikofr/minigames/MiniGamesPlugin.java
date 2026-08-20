package fr.pikofr.minigames;

import fr.pikofr.minigames.bedwars.BedwarsManager;
import fr.pikofr.minigames.commands.BedwarsCommand;
import fr.pikofr.minigames.commands.FireballCommand;
import fr.pikofr.minigames.commands.MiniGamesCommand;
import fr.pikofr.minigames.commands.ParkourCommand;
import fr.pikofr.minigames.commands.SpleefCommand;
import fr.pikofr.minigames.fireball.FireballManager;
import fr.pikofr.minigames.parkour.ParkourManager;
import fr.pikofr.minigames.setup.QuickSetupService;
import fr.pikofr.minigames.spleef.SpleefManager;
import fr.pikofr.minigames.util.LocationUtil;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class MiniGamesPlugin extends JavaPlugin implements Listener {

    private ParkourManager parkourManager;
    private SpleefManager spleefManager;
    private BedwarsManager bedwarsManager;
    private FireballManager fireballManager;

    private Location hubLocation;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getDataFolder().mkdirs();

        hubLocation = LocationUtil.load(getConfig(), "hub");

        parkourManager = new ParkourManager(this);
        spleefManager = new SpleefManager(this);
        bedwarsManager = new BedwarsManager(this);
        fireballManager = new FireballManager(this);
        QuickSetupService quickSetupService = new QuickSetupService(parkourManager, spleefManager, bedwarsManager, fireballManager);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(this, this);
        pm.registerEvents(parkourManager, this);
        pm.registerEvents(spleefManager, this);
        pm.registerEvents(bedwarsManager, this);
        pm.registerEvents(fireballManager, this);

        registerCommand("minigames", new MiniGamesCommand(this, quickSetupService), null);

        ParkourCommand parkourCommand = new ParkourCommand(parkourManager);
        registerCommand("parkour", parkourCommand, parkourCommand);

        SpleefCommand spleefCommand = new SpleefCommand(spleefManager);
        registerCommand("spleef", spleefCommand, spleefCommand);

        BedwarsCommand bedwarsCommand = new BedwarsCommand(bedwarsManager);
        registerCommand("bedwars", bedwarsCommand, bedwarsCommand);

        FireballCommand fireballCommand = new FireballCommand(fireballManager);
        registerCommand("fireball", fireballCommand, fireballCommand);

        getLogger().info("MiniGamesServer activé : Parkour, Spleef, Bedwars et Fireball Fight sont prêts !");
    }

    @Override
    public void onDisable() {
        if (parkourManager != null) {
            parkourManager.saveArenas();
        }
        if (spleefManager != null) {
            spleefManager.saveArenas();
        }
        if (bedwarsManager != null) {
            bedwarsManager.saveArenas();
        }
        if (fireballManager != null) {
            fireballManager.saveArenas();
        }
    }

    private void registerCommand(String name, org.bukkit.command.CommandExecutor executor, org.bukkit.command.TabCompleter tabCompleter) {
        org.bukkit.command.PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().warning("Commande '" + name + "' introuvable dans plugin.yml !");
            return;
        }
        command.setExecutor(executor);
        if (tabCompleter != null) {
            command.setTabCompleter(tabCompleter);
        }
    }

    public Location getHubLocation() {
        return hubLocation;
    }

    public void setHubLocation(Location location) {
        this.hubLocation = location;
        LocationUtil.save(getConfig(), "hub", location);
        saveConfig();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (hubLocation != null) {
            event.getPlayer().teleport(hubLocation);
        }
    }
}
