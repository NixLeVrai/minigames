package fr.pikofr.minigames.bedwars;

import fr.pikofr.minigames.arena.GameState;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BedwarsArena {

    private final String name;
    private Location lobbyLocation;
    private final Map<String, BedwarsTeam> teams = new LinkedHashMap<>();
    private final List<Generator> generators = new ArrayList<>();

    private GameState state = GameState.WAITING;
    /** UUID -> nom d'équipe, pour retrouver rapidement l'équipe d'un joueur. */
    private final Map<UUID, String> playerTeams = new HashMap<>();

    public BedwarsArena(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public Location getLobbyLocation() {
        return lobbyLocation;
    }

    public void setLobbyLocation(Location lobbyLocation) {
        this.lobbyLocation = lobbyLocation;
    }

    public Map<String, BedwarsTeam> getTeams() {
        return teams;
    }

    public List<Generator> getGenerators() {
        return generators;
    }

    public GameState getState() {
        return state;
    }

    public void setState(GameState state) {
        this.state = state;
    }

    public Map<UUID, String> getPlayerTeams() {
        return playerTeams;
    }

    public BedwarsTeam getTeamOf(UUID uuid) {
        String teamName = playerTeams.get(uuid);
        return teamName != null ? teams.get(teamName) : null;
    }

    public int totalPlayers() {
        return playerTeams.size();
    }

    public long activeTeamCount() {
        return teams.values().stream().filter(t -> !t.getMembers().isEmpty()).count();
    }

    public boolean isReady() {
        if (teams.size() < 2) {
            return false;
        }
        return teams.values().stream().allMatch(BedwarsTeam::isReady);
    }
}
