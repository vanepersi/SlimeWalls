package dev.genesi.slimewalls.model;

import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class GameSession {

    public enum State {
        WAITING,
        LOBBY_COUNTDOWN,
        STARTING,
        RUNNING,
        ENDING
    }

    private final String arenaName;
    private final Map<UUID, PlayerState> players = new LinkedHashMap<>();
    private final List<Team> teams = new ArrayList<>();
    private final List<ActiveWall> walls = new ArrayList<>();
    private State state = State.WAITING;
    private BukkitTask lobbyTask;
    private BukkitTask startTask;
    private BukkitTask tickTask;
    private int lobbySecondsLeft;
    private int startSecondsLeft;
    private int secondsRemaining;
    private double currentSpeed;
    private double currentSpawnInterval;
    private double spawnAccumulator;
    private int speedRampCount;
    private int shrinkCount;
    private double playMinX;
    private double playMaxX;
    private double playMinZ;
    private double playMaxZ;
    private double floorY;
    private double ceilingY;
    private long tickCounter;

    public GameSession(String arenaName) {
        this.arenaName = arenaName.toLowerCase();
    }

    public String getArenaName() {
        return arenaName;
    }

    public Map<UUID, PlayerState> getPlayers() {
        return players;
    }

    public PlayerState getPlayer(UUID uuid) {
        return players.get(uuid);
    }

    public int playerCount() {
        return players.size();
    }

    public List<Team> getTeams() {
        return teams;
    }

    public List<ActiveWall> getWalls() {
        return walls;
    }

    public State getState() {
        return state;
    }

    public void setState(State state) {
        this.state = state;
    }

    public BukkitTask getLobbyTask() {
        return lobbyTask;
    }

    public void setLobbyTask(BukkitTask lobbyTask) {
        this.lobbyTask = lobbyTask;
    }

    public BukkitTask getStartTask() {
        return startTask;
    }

    public void setStartTask(BukkitTask startTask) {
        this.startTask = startTask;
    }

    public BukkitTask getTickTask() {
        return tickTask;
    }

    public void setTickTask(BukkitTask tickTask) {
        this.tickTask = tickTask;
    }

    public int getLobbySecondsLeft() {
        return lobbySecondsLeft;
    }

    public void setLobbySecondsLeft(int lobbySecondsLeft) {
        this.lobbySecondsLeft = lobbySecondsLeft;
    }

    public int getStartSecondsLeft() {
        return startSecondsLeft;
    }

    public void setStartSecondsLeft(int startSecondsLeft) {
        this.startSecondsLeft = startSecondsLeft;
    }

    public int getSecondsRemaining() {
        return secondsRemaining;
    }

    public void setSecondsRemaining(int secondsRemaining) {
        this.secondsRemaining = secondsRemaining;
    }

    public double getCurrentSpeed() {
        return currentSpeed;
    }

    public void setCurrentSpeed(double currentSpeed) {
        this.currentSpeed = currentSpeed;
    }

    public double getCurrentSpawnInterval() {
        return currentSpawnInterval;
    }

    public void setCurrentSpawnInterval(double currentSpawnInterval) {
        this.currentSpawnInterval = currentSpawnInterval;
    }

    public double getSpawnAccumulator() {
        return spawnAccumulator;
    }

    public void setSpawnAccumulator(double spawnAccumulator) {
        this.spawnAccumulator = spawnAccumulator;
    }

    public int getSpeedRampCount() {
        return speedRampCount;
    }

    public void setSpeedRampCount(int speedRampCount) {
        this.speedRampCount = speedRampCount;
    }

    public int getShrinkCount() {
        return shrinkCount;
    }

    public void setShrinkCount(int shrinkCount) {
        this.shrinkCount = shrinkCount;
    }

    public double getPlayMinX() {
        return playMinX;
    }

    public void setPlayMinX(double playMinX) {
        this.playMinX = playMinX;
    }

    public double getPlayMaxX() {
        return playMaxX;
    }

    public void setPlayMaxX(double playMaxX) {
        this.playMaxX = playMaxX;
    }

    public double getPlayMinZ() {
        return playMinZ;
    }

    public void setPlayMinZ(double playMinZ) {
        this.playMinZ = playMinZ;
    }

    public double getPlayMaxZ() {
        return playMaxZ;
    }

    public void setPlayMaxZ(double playMaxZ) {
        this.playMaxZ = playMaxZ;
    }

    public double getFloorY() {
        return floorY;
    }

    public void setFloorY(double floorY) {
        this.floorY = floorY;
    }

    public double getCeilingY() {
        return ceilingY;
    }

    public void setCeilingY(double ceilingY) {
        this.ceilingY = ceilingY;
    }

    public long getTickCounter() {
        return tickCounter;
    }

    public void incrementTick() {
        tickCounter++;
    }

    public long aliveCount() {
        return players.values().stream().filter(PlayerState::isAlive).count();
    }

    public void cancelTasks() {
        if (lobbyTask != null) {
            lobbyTask.cancel();
            lobbyTask = null;
        }
        if (startTask != null) {
            startTask.cancel();
            startTask = null;
        }
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
    }
}
