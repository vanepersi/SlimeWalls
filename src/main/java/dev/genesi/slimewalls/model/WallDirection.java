package dev.genesi.slimewalls.model;

import org.bukkit.util.Vector;

public enum WallDirection {
    NORTH(0, 0, -1),
    SOUTH(0, 0, 1),
    EAST(1, 0, 0),
    WEST(-1, 0, 0);

    private final Vector travel;

    WallDirection(double x, double y, double z) {
        this.travel = new Vector(x, y, z);
    }

    public Vector getTravel() {
        return travel.clone();
    }

    public boolean isAxisX() {
        return this == EAST || this == WEST;
    }

    public WallDirection opposite() {
        return switch (this) {
            case NORTH -> SOUTH;
            case SOUTH -> NORTH;
            case EAST -> WEST;
            case WEST -> EAST;
        };
    }

    public static WallDirection random(java.util.concurrent.ThreadLocalRandom random) {
        WallDirection[] values = values();
        return values[random.nextInt(values.length)];
    }
}
