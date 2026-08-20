package fr.pikofr.minigames.parkour;

public class ParkourSession {

    private final String arenaName;
    private final long startTimeMillis;
    private int nextCheckpointIndex;

    public ParkourSession(String arenaName, long startTimeMillis) {
        this.arenaName = arenaName;
        this.startTimeMillis = startTimeMillis;
        this.nextCheckpointIndex = 0;
    }

    public String getArenaName() {
        return arenaName;
    }

    public long getStartTimeMillis() {
        return startTimeMillis;
    }

    public int getNextCheckpointIndex() {
        return nextCheckpointIndex;
    }

    public void advanceCheckpoint() {
        nextCheckpointIndex++;
    }

    public long elapsedMillis() {
        return System.currentTimeMillis() - startTimeMillis;
    }
}
