package fr.pikofr.minigames.parkour;

import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;

public class ParkourArena {

    private final String name;
    private Location startLocation;
    private Location finishLocation;
    private Location lobbyLocation;
    private final List<Location> checkpoints = new ArrayList<>();

    public ParkourArena(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public Location getStartLocation() {
        return startLocation;
    }

    public void setStartLocation(Location startLocation) {
        this.startLocation = startLocation;
    }

    public Location getFinishLocation() {
        return finishLocation;
    }

    public void setFinishLocation(Location finishLocation) {
        this.finishLocation = finishLocation;
    }

    public Location getLobbyLocation() {
        return lobbyLocation;
    }

    public void setLobbyLocation(Location lobbyLocation) {
        this.lobbyLocation = lobbyLocation;
    }

    public List<Location> getCheckpoints() {
        return checkpoints;
    }

    public void addCheckpoint(Location location) {
        checkpoints.add(location);
    }

    public void clearCheckpoints() {
        checkpoints.clear();
    }

    /** Emplacement où téléporter le joueur en cas de sortie (lobby, sinon départ). */
    public Location getExitLocation() {
        return lobbyLocation != null ? lobbyLocation : startLocation;
    }

    public boolean isReady() {
        return startLocation != null && finishLocation != null;
    }
}
