package net.tgc.powersmp.civilization;

import org.bukkit.Location;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds civilizations by place without looking at all of them: the map is split into
 * large cells, and every cell knows which land touches it. A margin around the land is
 * included, so towers are visible before someone reaches the border.
 */
final class CivilizationIndex {
    private static final int MARGIN = 64;
    /** Cells are 128 blocks wide (2 to the power of 7), so one civilization only fills a few. */
    private static final int CELL = 7;

    private final Map<String, Map<Long, List<Civilization>>> worlds = new HashMap<>();

    void add(Civilization civ) {
        forEachCell(civ, (cells, key) -> cells.computeIfAbsent(key, ignored -> new ArrayList<>(1)).add(civ));
    }

    /** Must be called before the place or size changes. */
    void remove(Civilization civ) {
        forEachCell(civ, (cells, key) -> cells.computeIfPresent(key, (ignored, list) -> {
            list.remove(civ);
            return list.isEmpty() ? null : list;
        }));
    }

    List<Civilization> near(Location location) {
        Map<Long, List<Civilization>> cells = worlds.get(location.getWorld().getName());
        List<Civilization> cell = cells == null ? null : cells.get(key(location.getBlockX() >> CELL, location.getBlockZ() >> CELL));
        if (cell == null) return List.of();
        return cell.stream().filter(civ -> {
            int reach = civ.getRadius() + MARGIN;
            return Math.abs(location.getBlockX() - civ.getX()) <= reach && Math.abs(location.getBlockZ() - civ.getZ()) <= reach;
        }).toList();
    }

    private interface CellAction {
        void run(Map<Long, List<Civilization>> cells, long key);
    }

    private void forEachCell(Civilization civ, CellAction action) {
        if (!civ.isPlaced()) return;
        Map<Long, List<Civilization>> cells = worlds.computeIfAbsent(civ.getWorldName(), ignored -> new HashMap<>());
        int reach = civ.getRadius() + MARGIN;
        for (int x = (civ.getX() - reach) >> CELL; x <= (civ.getX() + reach) >> CELL; x++) {
            for (int z = (civ.getZ() - reach) >> CELL; z <= (civ.getZ() + reach) >> CELL; z++) {
                action.run(cells, key(x, z));
            }
        }
    }

    private static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }
}
