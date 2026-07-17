package dev.genesi.slimewalls.model;

import dev.genesi.slimewalls.util.LocationUtil;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.util.BoundingBox;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class Arena {

    private final String name;
    private Location lobby;
    private Location spectator;
    private Location pos1;
    private Location pos2;
    private Double entryFeeOverride;

    public Arena(String name) {
        this.name = name.toLowerCase();
    }

    public String getName() {
        return name;
    }

    public Location getLobby() {
        return LocationUtil.clone(lobby);
    }

    public void setLobby(Location lobby) {
        this.lobby = LocationUtil.clone(lobby);
    }

    public Location getSpectator() {
        return LocationUtil.clone(spectator);
    }

    public void setSpectator(Location spectator) {
        this.spectator = LocationUtil.clone(spectator);
    }

    public Location getPos1() {
        return LocationUtil.clone(pos1);
    }

    public void setPos1(Location pos1) {
        this.pos1 = LocationUtil.clone(pos1);
    }

    public Location getPos2() {
        return LocationUtil.clone(pos2);
    }

    public void setPos2(Location pos2) {
        this.pos2 = LocationUtil.clone(pos2);
    }

    public Double getEntryFeeOverride() {
        return entryFeeOverride;
    }

    public void setEntryFeeOverride(Double entryFeeOverride) {
        this.entryFeeOverride = entryFeeOverride;
    }

    public boolean isReady() {
        return lobby != null && spectator != null && pos1 != null && pos2 != null
                && pos1.getWorld() != null && pos2.getWorld() != null
                && Objects.equals(pos1.getWorld(), pos2.getWorld());
    }

    public World getWorld() {
        return pos1 == null ? null : pos1.getWorld();
    }

    public double getMinX() {
        return Math.min(pos1.getX(), pos2.getX());
    }

    public double getMaxX() {
        return Math.max(pos1.getX(), pos2.getX());
    }

    public double getMinZ() {
        return Math.min(pos1.getZ(), pos2.getZ());
    }

    public double getMaxZ() {
        return Math.max(pos1.getZ(), pos2.getZ());
    }

    public double getFloorY() {
        return Math.min(pos1.getY(), pos2.getY());
    }

    public double getCeilingY() {
        return Math.max(pos1.getY(), pos2.getY());
    }

    public int getPlatformWidthX() {
        return Math.max(1, (int) Math.floor(getMaxX() - getMinX()) + 1);
    }

    public int getPlatformWidthZ() {
        return Math.max(1, (int) Math.floor(getMaxZ() - getMinZ()) + 1);
    }

    public int getPlatformHeight() {
        return Math.max(1, (int) Math.floor(getCeilingY() - getFloorY()) + 1);
    }

    public Location getCenterSpawn() {
        if (!isReady()) {
            return null;
        }
        return new Location(
                getWorld(),
                (getMinX() + getMaxX()) / 2.0,
                getFloorY() + 1.0,
                (getMinZ() + getMaxZ()) / 2.0
        );
    }

    public BoundingBox platformBox() {
        return new BoundingBox(getMinX(), getFloorY(), getMinZ(), getMaxX() + 1, getCeilingY() + 1, getMaxZ() + 1);
    }

    public Map<String, Object> serialize() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("lobby", LocationUtil.serialize(lobby));
        map.put("spectator", LocationUtil.serialize(spectator));
        map.put("pos1", LocationUtil.serialize(pos1));
        map.put("pos2", LocationUtil.serialize(pos2));
        if (entryFeeOverride != null) {
            map.put("entry-fee", entryFeeOverride);
        }
        return map;
    }

    public static Arena deserialize(String name, ConfigurationSection section) {
        Arena arena = new Arena(name);
        if (section == null) {
            return arena;
        }
        arena.lobby = LocationUtil.deserialize(section.getConfigurationSection("lobby"));
        arena.spectator = LocationUtil.deserialize(section.getConfigurationSection("spectator"));
        arena.pos1 = LocationUtil.deserialize(section.getConfigurationSection("pos1"));
        arena.pos2 = LocationUtil.deserialize(section.getConfigurationSection("pos2"));
        if (section.contains("entry-fee")) {
            arena.entryFeeOverride = section.getDouble("entry-fee");
        }
        return arena;
    }
}
