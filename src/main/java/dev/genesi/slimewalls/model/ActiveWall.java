package dev.genesi.slimewalls.model;

import dev.genesi.slimewalls.util.WallVisual;
import org.bukkit.entity.Player;

/**
 * A moving slime wall tracked during a round.
 */
public final class ActiveWall {

    private final WallDirection direction;
    private final WallPattern pattern;
    private final boolean[][] solids;
    private final WallVisual visual;
    private final double minCross;
    private final double floorY;
    private final boolean axisXTravel;
    private double planeCoord;
    private final double endCoord;
    private boolean finished;

    public ActiveWall(
            WallDirection direction,
            WallPattern pattern,
            boolean[][] solids,
            WallVisual visual,
            double planeCoord,
            double endCoord,
            double minCross,
            double floorY,
            boolean axisXTravel
    ) {
        this.direction = direction;
        this.pattern = pattern;
        this.solids = solids;
        this.visual = visual;
        this.planeCoord = planeCoord;
        this.endCoord = endCoord;
        this.minCross = minCross;
        this.floorY = floorY;
        this.axisXTravel = axisXTravel;
    }

    public WallDirection getDirection() {
        return direction;
    }

    public WallPattern getPattern() {
        return pattern;
    }

    public boolean[][] getSolids() {
        return solids;
    }

    public WallVisual getVisual() {
        return visual;
    }

    public double getPlaneCoord() {
        return planeCoord;
    }

    public double getMinCross() {
        return minCross;
    }

    public double getFloorY() {
        return floorY;
    }

    public boolean isAxisXTravel() {
        return axisXTravel;
    }

    public boolean isFinished() {
        return finished;
    }

    public void advance(double distance) {
        double sign = switch (direction) {
            case EAST, SOUTH -> 1.0;
            case WEST, NORTH -> -1.0;
        };
        double delta = distance * sign;
        if (axisXTravel) {
            visual.moveBy(delta, 0, 0);
        } else {
            visual.moveBy(0, 0, delta);
        }
        planeCoord += delta;

        if (sign > 0 && planeCoord >= endCoord) {
            finished = true;
        } else if (sign < 0 && planeCoord <= endCoord) {
            finished = true;
        }
    }

    public void remove() {
        visual.remove();
        finished = true;
    }

    /**
     * Returns true if the player's body intersects a solid cell of this wall.
     */
    public boolean collides(Player player) {
        if (finished || player == null || !player.isOnline()) {
            return false;
        }

        var box = player.getBoundingBox();
        double thickness = 0.85;

        if (axisXTravel) {
            double wallMinX = planeCoord;
            double wallMaxX = planeCoord + thickness;
            if (box.getMaxX() < wallMinX || box.getMinX() > wallMaxX) {
                return false;
            }
            return overlapsSolid(box.getMinZ(), box.getMaxZ(), box.getMinY(), box.getMaxY());
        }

        double wallMinZ = planeCoord;
        double wallMaxZ = planeCoord + thickness;
        if (box.getMaxZ() < wallMinZ || box.getMinZ() > wallMaxZ) {
            return false;
        }
        return overlapsSolid(box.getMinX(), box.getMaxX(), box.getMinY(), box.getMaxY());
    }

    private boolean overlapsSolid(double crossMin, double crossMax, double yMin, double yMax) {
        int colStart = (int) Math.floor(crossMin - minCross);
        int colEnd = (int) Math.floor(crossMax - minCross);
        int rowBottom = (int) Math.floor(yMin - floorY);
        int rowTop = (int) Math.floor(yMax - floorY);

        for (int col = colStart; col <= colEnd; col++) {
            for (int localY = rowBottom; localY <= rowTop; localY++) {
                int row = solids.length - 1 - localY;
                if (row < 0 || row >= solids.length || col < 0 || col >= solids[0].length) {
                    continue;
                }
                if (solids[row][col]) {
                    return true;
                }
            }
        }
        return false;
    }
}
