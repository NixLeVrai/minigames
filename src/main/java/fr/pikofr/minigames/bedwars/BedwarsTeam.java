package fr.pikofr.minigames.bedwars;

import org.bukkit.ChatColor;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class BedwarsTeam {

    private final String name;
    private final ChatColor color;
    /** 1 ou 2 blocs (tête + pied du lit). */
    private final List<Location> bedBlocks = new ArrayList<>();
    private Location spawnLocation;
    private boolean bedDestroyed = false;

    /** Joueurs assignés à cette équipe pour la manche en cours. */
    private final Set<UUID> members = new LinkedHashSet<>();
    /** Sous-ensemble de members : joueurs définitivement éliminés (lit détruit + mort). */
    private final Set<UUID> eliminated = new LinkedHashSet<>();

    public BedwarsTeam(String name, ChatColor color) {
        this.name = name;
        this.color = color;
    }

    public String getName() {
        return name;
    }

    public ChatColor getColor() {
        return color;
    }

    public List<Location> getBedBlocks() {
        return bedBlocks;
    }

    public Location getSpawnLocation() {
        return spawnLocation;
    }

    public void setSpawnLocation(Location spawnLocation) {
        this.spawnLocation = spawnLocation;
    }

    public boolean isBedDestroyed() {
        return bedDestroyed;
    }

    public void setBedDestroyed(boolean bedDestroyed) {
        this.bedDestroyed = bedDestroyed;
    }

    public Set<UUID> getMembers() {
        return members;
    }

    public Set<UUID> getEliminated() {
        return eliminated;
    }

    public boolean isReady() {
        return !bedBlocks.isEmpty() && spawnLocation != null;
    }

    /** Une équipe est vaincue quand son lit est détruit et que tous ses membres sont éliminés. */
    public boolean isDefeated() {
        return bedDestroyed && !members.isEmpty() && eliminated.containsAll(members);
    }

    public void resetForNewGame() {
        bedDestroyed = false;
        members.clear();
        eliminated.clear();
    }
}
