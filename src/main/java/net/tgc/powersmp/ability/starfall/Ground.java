package net.tgc.powersmp.ability.starfall;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

/** Finds the floor around a point, so effects follow hills and stairs. */
final class Ground {
    private static final int SEARCH = 5;

    private Ground() {}

    /** The highest solid block with free space above it near the given height, or null. */
    static Block find(World world, double x, double nearY, double z) {
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        if (!world.isChunkLoaded(blockX >> 4, blockZ >> 4)) return null;

        int top = (int) Math.floor(nearY) + SEARCH;
        for (int y = top; y >= top - SEARCH * 2; y--) {
            Block block = world.getBlockAt(blockX, y, blockZ);
            if (block.isSolid() && !block.getRelative(0, 1, 0).isSolid()) return block;
        }
        return null;
    }

    /** A point just above the floor. Falls back to the given height over holes. */
    static Location above(World world, double x, double nearY, double z, double offset) {
        Block block = find(world, x, nearY, z);
        return new Location(world, x, (block == null ? nearY : block.getY() + 1) + offset, z);
    }
}
