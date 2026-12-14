package net.tgc.powersmp.civilization;

import net.tgc.powersmp.Main;
import net.tgc.powersmp.civilization.defense.Tower;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Every civilization has its own file in the civilizations folder, so a change only writes that
 * one. Files are written by a single background thread, which also keeps them in order.
 */
final class CivilizationStorage {
    private final Main plugin;
    private final Path folder;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(task -> new Thread(task, "Civilization storage"));

    CivilizationStorage(Main plugin) {
        this.plugin = plugin;
        this.folder = plugin.getDataFolder().toPath().resolve("civilizations");
    }

    /** A file that cannot be read is left alone. Its name stays taken, so nothing overwrites it. */
    boolean hasFile(String key) {
        return Files.exists(file(key));
    }

    List<Civilization> load() {
        List<Civilization> result = new ArrayList<>();
        File[] files = folder.toFile().listFiles((directory, name) -> name.endsWith(".yml"));
        if (files == null) return result;
        for (File file : files) {
            try {
                YamlConfiguration data = new YamlConfiguration();
                data.load(file);
                result.add(read(data));
            } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
                plugin.getLogger().log(Level.SEVERE, "[Civilization] " + file.getName() + " cannot be read and was skipped.", exception);
            }
        }
        return result;
    }

    private static Civilization read(ConfigurationSection data) {
        Civilization civ = new Civilization(data.getString("name"),
                UUID.fromString(data.getString("owner", "")), data.getLong("founded"));
        data.getStringList("members").forEach(id -> civ.getMembers().add(UUID.fromString(id)));
        data.getStringList("requests").forEach(id -> civ.getRequests().add(UUID.fromString(id)));
        civ.setLevel(Math.max(1, data.getInt("level", 1)));
        civ.setXp(data.getInt("xp"));
        civ.setTreasury(data.getDouble("treasury"));
        civ.setGuarded(data.getBoolean("guarded"));
        civ.setCoreToken(data.getString("core.token", ""));
        if (data.getBoolean("core.placed")) {
            civ.setPlace(data.getString("core.world"), data.getInt("core.x"), data.getInt("core.y"),
                    data.getInt("core.z"), data.getInt("core.radius"));
        }
        for (Map<?, ?> tower : data.getMapList("towers")) civ.getTowers().add(Tower.read(tower));
        ConfigurationSection stored = data.getConfigurationSection("stored-towers");
        if (stored != null) stored.getKeys(false).forEach(type -> civ.storeTower(type, stored.getInt(type)));
        if (data.isSet("war.enemy")) civ.setWar(data.getString("war.enemy"), data.getLong("war.ends"));
        civ.setWarPauseUntil(data.getLong("war.pause-until"));
        return civ;
    }

    /** Copies the state on the main thread. Turning it into text and writing it happens in the background. */
    void save(Civilization civ) {
        YamlConfiguration data = copy(civ);
        Path target = file(civ.getKey());
        writer.execute(() -> {
            try {
                Files.createDirectories(folder);
                // Writes a new file first and then swaps it in, so a crash never leaves half a file.
                Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
                Files.writeString(temporary, data.saveToString());
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException exception) {
                plugin.getLogger().log(Level.SEVERE, "[Civilization] Could not save " + target.getFileName(), exception);
            }
        });
    }

    void delete(String key) {
        writer.execute(() -> {
            try {
                Files.deleteIfExists(file(key));
            } catch (IOException exception) {
                plugin.getLogger().log(Level.SEVERE, "[Civilization] Could not delete " + key + ".yml", exception);
            }
        });
    }

    /** Waits until everything is written. */
    void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(30, TimeUnit.SECONDS)) {
                plugin.getLogger().severe("[Civilization] Not everything could be saved in time.");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private Path file(String key) {
        return folder.resolve(key + ".yml");
    }

    private static YamlConfiguration copy(Civilization civ) {
        YamlConfiguration data = new YamlConfiguration();
        data.set("name", civ.getName());
        data.set("founded", civ.getFounded());
        data.set("owner", civ.getOwner().toString());
        data.set("members", civ.getMembers().stream().map(UUID::toString).toList());
        data.set("requests", civ.getRequests().stream().map(UUID::toString).toList());
        data.set("level", civ.getLevel());
        data.set("xp", civ.getXp());
        data.set("treasury", civ.getTreasury());
        data.set("guarded", civ.isGuarded());
        data.set("core.token", civ.getCoreToken());
        data.set("core.placed", civ.isPlaced());
        if (civ.isPlaced()) {
            data.set("core.world", civ.getWorldName());
            data.set("core.x", civ.getX());
            data.set("core.y", civ.getY());
            data.set("core.z", civ.getZ());
            data.set("core.radius", civ.getRadius());
        }
        data.set("towers", civ.getTowers().stream().map(Tower::write).toList());
        data.createSection("stored-towers", civ.getStoredTowers());
        if (civ.isAtWar()) {
            data.set("war.enemy", civ.getEnemy());
            data.set("war.ends", civ.getWarEnds());
        }
        data.set("war.pause-until", civ.getWarPauseUntil());
        return data;
    }
}
