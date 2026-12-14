package net.tgc.powersmp.civilization.defense;

import net.tgc.powersmp.civilization.StandingModel;

import java.util.Map;

/** One tower on the land of a civilization. */
public final class Tower {
    final String type;
    final int x;
    final double y;
    final int z;
    final float yaw;
    /** Hits it has taken. */
    int damage;
    /** When a broken tower works again, or 0. */
    long repairedAt;

    // Not saved:
    StandingModel model;
    long nextShot;

    Tower(String type, int x, double y, int z, float yaw) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
    }

    public String type() {
        return type;
    }

    boolean isBroken() {
        return repairedAt > 0;
    }

    public Map<String, Object> write() {
        return Map.of("type", type, "x", x, "y", y, "z", z, "yaw", (double) yaw,
                "damage", damage, "repaired-at", repairedAt);
    }

    public static Tower read(Map<?, ?> data) {
        Tower tower = new Tower((String) data.get("type"), number(data, "x").intValue(), number(data, "y").doubleValue(),
                number(data, "z").intValue(), number(data, "yaw").floatValue());
        tower.damage = number(data, "damage").intValue();
        tower.repairedAt = number(data, "repaired-at").longValue();
        return tower;
    }

    private static Number number(Map<?, ?> data, String name) {
        return data.get(name) instanceof Number number ? number : 0;
    }
}
