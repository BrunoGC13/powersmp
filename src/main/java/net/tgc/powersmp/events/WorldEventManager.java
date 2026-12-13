package net.tgc.powersmp.events;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.events.hunt.HuntEvent;
import net.tgc.powersmp.events.meteor.MeteorManager;
import net.tgc.powersmp.events.meteor.MeteorShowerEvent;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/** Schedules world events and runs one at a time. */
public final class WorldEventManager {
    @FunctionalInterface
    public interface Factory {
        WorldEvent create(Main plugin, ConfigurationSection config, World world);
    }

    private enum Phase { IDLE, WARMUP, RUNNING }

    private static final int RETRY_SECONDS = 300;

    private final Main plugin;
    private final SkyController sky;
    private final MeteorManager meteors;
    private final Map<String, Factory> factories = new LinkedHashMap<>();
    private final Map<UUID, BossBar> bars = new HashMap<>();

    private YamlConfiguration config;
    private Phase phase = Phase.IDLE;
    private WorldEvent active;
    private String activeId;
    private int elapsed;
    private int duration;
    private int secondsUntilNext;

    public WorldEventManager(Main plugin) {
        this.plugin = plugin;
        this.sky = new SkyController(plugin);
        this.meteors = new MeteorManager(plugin);
        reload();

        // Register new events here and add a matching section to events.yml.
        register("hunt", HuntEvent::new);
        register("meteor_shower", MeteorShowerEvent::new);

        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void register(String id, Factory factory) {
        factories.put(id, factory);
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "events.yml");
        if (!file.exists()) plugin.saveResource("events.yml", false);
        config = YamlConfiguration.loadConfiguration(file);
        scheduleNext();
    }

    public List<String> getEventIds() {
        return new ArrayList<>(factories.keySet());
    }

    public SkyController getSky() {
        return sky;
    }

    public MeteorManager getMeteors() {
        return meteors;
    }

    public String status() {
        return switch (phase) {
            case IDLE -> config.getBoolean("enabled", true)
                    ? "No event is running. The next one is due in " + WorldEvent.formatTime(secondsUntilNext)
                            + " of play time."
                    : "No event is running. Automatic events are turned off.";
            case WARMUP -> activeId + " is about to begin.";
            case RUNNING -> activeId + " is running, "
                    + WorldEvent.formatTime(duration - elapsed) + " left.";
        };
    }

    /** Starts an event's warm-up. Returns false if one is running or it cannot run now. */
    public boolean begin(String id) {
        Factory factory = factories.get(id);
        ConfigurationSection section = config.getConfigurationSection("events." + id);
        World world = Bukkit.getWorld(plugin.getConfig().getString("worlds.world", "world"));
        if (phase != Phase.IDLE || factory == null || section == null || world == null) return false;

        WorldEvent event = factory.create(plugin, section, world);
        if (!event.prepare()) return false;

        active = event;
        activeId = id;
        elapsed = 0;
        duration = event.durationSeconds();
        phase = Phase.WARMUP;
        Bukkit.getPluginManager().registerEvents(event, plugin);
        sky.fadeTo(world, event.sky());
        event.warmup(warmupSeconds());
        return true;
    }

    public boolean cancel() {
        if (phase == Phase.IDLE) return false;
        stop(WorldEvent.EndReason.CANCELLED);
        return true;
    }

    public void shutdown() {
        cancel();
        sky.resetAll();
        meteors.removeAll();
    }

    private void tick() {
        try {
            switch (phase) {
                case IDLE -> tickIdle();
                case WARMUP -> tickWarmup();
                case RUNNING -> tickRunning();
            }
        } catch (Exception exception) {
            // Never leave players stuck with a changed sky.
            plugin.getLogger().log(Level.SEVERE, "[Events] " + activeId + " failed and was stopped.", exception);
            cancel();
        }
    }

    private void tickIdle() {
        if (!config.getBoolean("enabled", true)) return;
        // Time only counts while enough players are online to enjoy the event.
        if (Bukkit.getOnlinePlayers().size() < config.getInt("min-players", 2)) return;
        if (--secondsUntilNext > 0) return;

        if (!beginRandom()) secondsUntilNext = RETRY_SECONDS;
    }

    private void tickWarmup() {
        if (++elapsed < warmupSeconds()) return;

        elapsed = 0;
        phase = Phase.RUNNING;
        if (!active.start()) {
            stop(WorldEvent.EndReason.CANCELLED);
            return;
        }
        updateBars();
    }

    private void tickRunning() {
        if (active.isFinished()) {
            stop(WorldEvent.EndReason.FINISHED);
            return;
        }
        if (++elapsed >= duration) {
            stop(WorldEvent.EndReason.TIME_UP);
            return;
        }
        active.tick(elapsed, duration - elapsed);
        updateBars();
    }

    private void stop(WorldEvent.EndReason reason) {
        WorldEvent event = active;
        boolean started = phase == Phase.RUNNING;

        // Reset first so a failing event cannot end twice.
        phase = Phase.IDLE;
        active = null;
        HandlerList.unregisterAll(event);
        bars.forEach((id, bar) -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null) player.hideBossBar(bar);
        });
        bars.clear();
        sky.fadeOut();
        scheduleNext();

        if (!started) return;
        try {
            event.end(reason);
        } catch (Exception exception) {
            plugin.getLogger().log(Level.SEVERE, "[Events] " + activeId + " failed while ending.", exception);
        }
    }

    private boolean beginRandom() {
        Map<String, Integer> options = new LinkedHashMap<>();
        for (String id : factories.keySet()) {
            int weight = config.getInt("events." + id + ".weight", 0);
            if (weight > 0) options.put(id, weight);
        }

        while (!options.isEmpty()) {
            int roll = ThreadLocalRandom.current().nextInt(
                    options.values().stream().mapToInt(Integer::intValue).sum());
            String chosen = null;
            for (Map.Entry<String, Integer> option : options.entrySet()) {
                roll -= option.getValue();
                if (roll < 0) {
                    chosen = option.getKey();
                    break;
                }
            }
            if (begin(chosen)) return true;
            options.remove(chosen);
        }
        return false;
    }

    private void updateBars() {
        float progress = Math.clamp(1f - elapsed / (float) duration, 0f, 1f);
        bars.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);

        for (Player player : Bukkit.getOnlinePlayers()) {
            Component title = active.barTitle(player, duration - elapsed);
            BossBar bar = bars.computeIfAbsent(player.getUniqueId(), id ->
                    BossBar.bossBar(title, progress, active.color(), BossBar.Overlay.NOTCHED_20));
            bar.name(title);
            bar.progress(progress);
            // Does nothing if it is already shown, but covers players who reconnected.
            player.showBossBar(bar);
        }
    }

    private void scheduleNext() {
        int min = Math.max(1, config.getInt("interval-minutes.min", 45));
        int max = Math.max(min, config.getInt("interval-minutes.max", 90));
        secondsUntilNext = 60 * ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private int warmupSeconds() {
        return Math.max(1, config.getInt("warmup-seconds", 30));
    }
}
