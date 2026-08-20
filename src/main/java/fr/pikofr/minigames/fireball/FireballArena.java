package fr.pikofr.minigames.fireball;

import fr.pikofr.minigames.arena.GameState;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class FireballArena {

    private final String name;
    private Location floorReference;
    private Location lobbyLocation;
    private final List<Location> spawnPoints = new ArrayList<>();
    private Integer minPlayersOverride;

    private GameState state = GameState.WAITING;
    private final Set<UUID> waitingPlayers = new LinkedHashSet<>();
    private final Set<UUID> alivePlayers = new LinkedHashSet<>();

    public FireballArena(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public Location getFloorReference() {
        return floorReference;
    }

    public void setFloorReference(Location floorReference) {
        this.floorReference = floorReference;
    }

    public Location getLobbyLocation() {
        return lobbyLocation;
    }

    public void setLobbyLocation(Location lobbyLocation) {
        this.lobbyLocation = lobbyLocation;
    }

    public List<Location> getSpawnPoints() {
        return spawnPoints;
    }

    public void addSpawnPoint(Location location) {
        spawnPoints.add(location);
    }

    public Integer getMinPlayersOverride() {
        return minPlayersOverride;
    }

    public void setMinPlayersOverride(Integer minPlayersOverride) {
        this.minPlayersOverride = minPlayersOverride;
    }

    public GameState getState() {
        return state;
    }

    public void setState(GameState state) {
        this.state = state;
    }

    public Set<UUID> getWaitingPlayers() {
        return waitingPlayers;
    }

    public Set<UUID> getAlivePlayers() {
        return alivePlayers;
    }

    public boolean isReady() {
        return floorReference != null && !spawnPoints.isEmpty();
    }

    public Location getExitLocation() {
        return lobbyLocation != null ? lobbyLocation : floorReference;
    }

    /** En dessous de ce niveau Y, un joueur est considéré comme tombé et éliminé. */
    public double getVoidY() {
        return floorReference != null ? floorReference.getY() - 3.0 : Double.NEGATIVE_INFINITY;
    }
}
