package fr.pikofr.minigames.spleef;

import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import fr.pikofr.minigames.arena.GameState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class SpleefArena {

    private final String name;
    private Location pos1;
    private Location pos2;
    private Location lobbyLocation;
    private final List<Location> spawnPoints = new ArrayList<>();
    private Integer minPlayersOverride;

    /** Bloc d'origine (matériau+orientation) pour chaque position de la zone, utilisé pour régénérer le sol. */
    private final Map<Location, BlockData> floorSnapshot = new LinkedHashMap<>();

    private GameState state = GameState.WAITING;
    private final Set<UUID> waitingPlayers = new LinkedHashSet<>();
    private final Set<UUID> alivePlayers = new LinkedHashSet<>();

    public SpleefArena(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public Location getPos1() {
        return pos1;
    }

    public void setPos1(Location pos1) {
        this.pos1 = pos1;
    }

    public Location getPos2() {
        return pos2;
    }

    public void setPos2(Location pos2) {
        this.pos2 = pos2;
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

    public Map<Location, BlockData> getFloorSnapshot() {
        return floorSnapshot;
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
        return pos1 != null && pos2 != null && !spawnPoints.isEmpty() && !floorSnapshot.isEmpty();
    }

    public Location getExitLocation() {
        return lobbyLocation != null ? lobbyLocation : (pos1 != null ? pos1 : pos2);
    }

    /** Y minimal de la zone : en dessous, un joueur est éliminé (tombé dans le vide). */
    public double getVoidY() {
        if (pos1 == null || pos2 == null) {
            return Double.NEGATIVE_INFINITY;
        }
        return Math.min(pos1.getY(), pos2.getY()) - 1.5;
    }

    public boolean isInsideFloorBounds(Location loc) {
        if (pos1 == null || pos2 == null || loc.getWorld() == null || !loc.getWorld().equals(pos1.getWorld())) {
            return false;
        }
        double minX = Math.min(pos1.getX(), pos2.getX());
        double maxX = Math.max(pos1.getX(), pos2.getX());
        double minY = Math.min(pos1.getY(), pos2.getY());
        double maxY = Math.max(pos1.getY(), pos2.getY());
        double minZ = Math.min(pos1.getZ(), pos2.getZ());
        double maxZ = Math.max(pos1.getZ(), pos2.getZ());
        return loc.getX() >= minX && loc.getX() <= maxX + 1
                && loc.getY() >= minY && loc.getY() <= maxY + 1
                && loc.getZ() >= minZ && loc.getZ() <= maxZ + 1;
    }
}
