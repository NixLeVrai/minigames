package fr.pikofr.minigames.parkour;

import java.util.UUID;

public class ParkourRecord implements Comparable<ParkourRecord> {

    private final UUID uuid;
    private final String playerName;
    private final long millis;

    public ParkourRecord(UUID uuid, String playerName, long millis) {
        this.uuid = uuid;
        this.playerName = playerName;
        this.millis = millis;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public long getMillis() {
        return millis;
    }

    public static String format(long millis) {
        long minutes = millis / 60000;
        long seconds = (millis % 60000) / 1000;
        long ms = millis % 1000;
        return String.format("%02d:%02d.%03d", minutes, seconds, ms);
    }

    @Override
    public int compareTo(ParkourRecord other) {
        return Long.compare(this.millis, other.millis);
    }
}
