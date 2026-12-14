package net.tgc.powersmp.civilization;

import net.tgc.powersmp.Main;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.List;

/** Everything from civilization_settings.yml. */
public final class CivilizationSettings {
    public final int foundingCost;
    public final List<String> worlds;
    public final int distanceFromSpawn;
    public final long protectionMillis;
    public final int maxMembers;
    public final int xpPerLevel;
    public final int coinsPerLevel;
    public final long repairMillis;
    public final long hostileMillis;
    public final double siegeRadius;
    public final int fuseSeconds;
    public final int cannonHealth;
    public final boolean defenderOnline;
    public final long warMillis;
    public final long warCooldownMillis;

    private final int radius;
    private final int radiusPerLevel;
    private final int maxRadius;
    private final int slots;
    private final int slotsPerLevel;
    private final int maxSlots;
    private final ConfigurationSection towers;

    CivilizationSettings(Main plugin) {
        File file = new File(plugin.getDataFolder(), "civilization_settings.yml");
        if (!file.exists()) plugin.saveResource("civilization_settings.yml", false);
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

        foundingCost = Math.max(0, config.getInt("founding.cost", 50_000));
        worlds = config.isSet("founding.worlds") ? config.getStringList("founding.worlds") : List.of("world");
        distanceFromSpawn = config.getInt("founding.distance-from-spawn", 200);
        protectionMillis = config.getLong("founding.protection-hours", 24) * 3_600_000L;
        maxMembers = Math.max(1, config.getInt("members.max", 20));
        radius = Math.max(8, config.getInt("land.radius", 50));
        radiusPerLevel = Math.max(0, config.getInt("land.radius-per-level", 5));
        maxRadius = Math.max(radius, config.getInt("land.max-radius", 100));
        xpPerLevel = Math.max(1, config.getInt("levels.xp", 50));
        coinsPerLevel = Math.max(0, config.getInt("levels.coins", 2500));
        slots = config.getInt("towers.slots", 2);
        slotsPerLevel = config.getInt("towers.slots-per-level", 1);
        maxSlots = config.getInt("towers.max-slots", 12);
        repairMillis = config.getLong("towers.repair-seconds", 300) * 1000L;
        hostileMillis = config.getLong("towers.hostile-seconds", 60) * 1000L;
        ConfigurationSection types = config.getConfigurationSection("towers.types");
        towers = types == null ? new YamlConfiguration() : types;
        siegeRadius = Math.max(2, config.getDouble("siege.radius", 6));
        fuseSeconds = Math.max(5, config.getInt("siege.fuse-seconds", 45));
        cannonHealth = Math.max(1, config.getInt("siege.cannon-health", 20));
        defenderOnline = config.getBoolean("siege.require-defender-online", true);
        warMillis = Math.max(1, config.getLong("war.duration-hours", 24)) * 3_600_000L;
        warCooldownMillis = Math.max(0, config.getLong("war.cooldown-hours", 12)) * 3_600_000L;
    }

    public int radiusAt(int level) {
        return Math.min(maxRadius, radius + (level - 1) * radiusPerLevel);
    }

    public int towerSlotsAt(int level) {
        return Math.min(maxSlots, slots + (level - 1) * slotsPerLevel);
    }

    /** A value of one tower type, such as its price or range. */
    public double tower(String type, String value, double fallback) {
        return towers.getDouble(type + "." + value, fallback);
    }
}
