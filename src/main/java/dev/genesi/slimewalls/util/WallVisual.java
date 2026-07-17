package dev.genesi.slimewalls.util;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Slime wall built from {@link BlockDisplay} cubes (no armor stands).
 */
public final class WallVisual {

    private final List<BlockDisplay> displays = new ArrayList<>();
    private final boolean[][] solids;
    private final int width;
    private final int height;

    private WallVisual(boolean[][] solids) {
        this.solids = solids;
        this.height = solids.length;
        this.width = solids.length == 0 ? 0 : solids[0].length;
    }

    public static WallVisual spawn(
            World world,
            Location originCorner,
            boolean[][] solids,
            Material material,
            float scale,
            boolean glow,
            Color glowColor,
            float viewRange,
            int teleportDuration
    ) {
        WallVisual visual = new WallVisual(solids);
        if (world == null || originCorner == null || solids.length == 0) {
            return visual;
        }

        BlockData data = material.createBlockData();
        float halfGap = (1.0f - scale) / 2.0f;

        for (int row = 0; row < visual.height; row++) {
            for (int col = 0; col < visual.width; col++) {
                if (!solids[row][col]) {
                    continue;
                }
                // originCorner is the min-X / floor-Y / min-Z of the wall plane for EAST/WEST walls,
                // or similarly for NORTH/SOUTH — caller places cells along local axes.
                Location cell = originCorner.clone().add(col + halfGap, (visual.height - 1 - row) + halfGap, halfGap);
                BlockDisplay display = world.spawn(cell, BlockDisplay.class, entity -> {
                    entity.setBlock(data);
                    entity.setBillboard(Display.Billboard.FIXED);
                    entity.setTransformation(new Transformation(
                            new Vector3f(0f, 0f, 0f),
                            new AxisAngle4f(0f, 0f, 1f, 0f),
                            new Vector3f(scale, scale, scale),
                            new AxisAngle4f(0f, 0f, 1f, 0f)
                    ));
                    entity.setPersistent(false);
                    entity.setInvulnerable(true);
                    entity.setShadowStrength(0f);
                    entity.setShadowRadius(0f);
                    entity.setViewRange(viewRange);
                    entity.setTeleportDuration(Math.max(0, teleportDuration));
                    if (glow) {
                        entity.setGlowing(true);
                        entity.setGlowColorOverride(glowColor);
                    }
                });
                visual.displays.add(display);
            }
        }
        return visual;
    }

    /**
     * Spawn a wall whose cells are laid out on a plane facing the travel direction.
     * For walls moving along Z (N/S): columns along X, rows along Y.
     * For walls moving along X (E/W): columns along Z, rows along Y.
     */
    public static WallVisual spawnOriented(
            World world,
            double planeCoord,
            double minCross,
            double floorY,
            boolean axisXTravel,
            boolean[][] solids,
            Material material,
            float scale,
            boolean glow,
            Color glowColor,
            float viewRange,
            int teleportDuration
    ) {
        WallVisual visual = new WallVisual(solids);
        if (world == null || solids.length == 0) {
            return visual;
        }

        BlockData data = material.createBlockData();
        float halfGap = (1.0f - scale) / 2.0f;

        for (int row = 0; row < visual.height; row++) {
            for (int col = 0; col < visual.width; col++) {
                if (!solids[row][col]) {
                    continue;
                }
                double y = floorY + (visual.height - 1 - row) + halfGap;
                Location cell;
                if (axisXTravel) {
                    // traveling east/west: plane is at X=planeCoord, columns along Z
                    cell = new Location(world, planeCoord + halfGap, y, minCross + col + halfGap);
                } else {
                    // traveling north/south: plane is at Z=planeCoord, columns along X
                    cell = new Location(world, minCross + col + halfGap, y, planeCoord + halfGap);
                }
                BlockDisplay display = world.spawn(cell, BlockDisplay.class, entity -> {
                    entity.setBlock(data);
                    entity.setBillboard(Display.Billboard.FIXED);
                    entity.setTransformation(new Transformation(
                            new Vector3f(0f, 0f, 0f),
                            new AxisAngle4f(0f, 0f, 1f, 0f),
                            new Vector3f(scale, scale, scale),
                            new AxisAngle4f(0f, 0f, 1f, 0f)
                    ));
                    entity.setPersistent(false);
                    entity.setInvulnerable(true);
                    entity.setShadowStrength(0f);
                    entity.setShadowRadius(0f);
                    entity.setViewRange(viewRange);
                    entity.setTeleportDuration(Math.max(0, teleportDuration));
                    if (glow) {
                        entity.setGlowing(true);
                        entity.setGlowColorOverride(glowColor);
                    }
                });
                visual.displays.add(display);
            }
        }
        return visual;
    }

    public void moveBy(double dx, double dy, double dz) {
        for (BlockDisplay display : displays) {
            if (display == null || display.isDead()) {
                continue;
            }
            Location loc = display.getLocation();
            display.teleport(loc.add(dx, dy, dz));
        }
    }

    public void remove() {
        for (BlockDisplay display : displays) {
            if (display != null && !display.isDead()) {
                display.remove();
            }
        }
        displays.clear();
    }

    public boolean[][] getSolids() {
        return solids;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public List<BlockDisplay> getDisplays() {
        return displays;
    }

    public boolean isEmpty() {
        return displays.isEmpty();
    }
}
