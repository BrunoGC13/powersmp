package net.tgc.powersmp.events;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.WeatherType;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Fades the sky of one world to a {@link SkyPreset} and back, per player. */
public final class SkyController implements Listener {
    private static final int STEP_TICKS = 2;
    private static final double FADE_TICKS = 120;
    private static final long DAY = 24000;

    private final Set<UUID> affected = new HashSet<>();
    private final Map<UUID, WorldBorder> tints = new HashMap<>();
    private final Map<UUID, Moment> moments = new HashMap<>();

    /** A running sky animation. It stores the distance to the normal sky, so both can change at once. */
    private static final class Moment {
        private List<SkyFrame> frames;
        private int frame;
        private int elapsed;
        private double from;
        private double to;
        private double offset;
    }

    private World world;
    private SkyPreset preset;
    private boolean active;
    private double blend;
    private boolean forward;

    public SkyController(Plugin plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::step, STEP_TICKS, STEP_TICKS);
    }

    public void fadeTo(World world, SkyPreset preset) {
        if (this.world != null && !this.world.equals(world)) {
            resetAll();
        }
        this.world = world;
        this.preset = preset;
        this.active = true;
        chooseDirection();
    }

    public void fadeOut() {
        if (preset == null) return;
        active = false;
        chooseDirection();
    }

    /**
     * Plays a short sky animation for one player, on top of a running event if there is one.
     * A new animation continues from where the previous one was.
     */
    public void playMoment(Player player, List<SkyFrame> frames) {
        if (frames.isEmpty()) return;
        Moment moment = moments.computeIfAbsent(player.getUniqueId(), id -> new Moment());
        moment.frames = List.copyOf(frames);
        moment.frame = 0;
        beginFrame(player, moment);
    }

    /** Ends everything at once, for when the plugin is turned off. */
    public void shutdown() {
        for (UUID id : moments.keySet()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) player.resetPlayerTime();
        }
        moments.clear();
        resetAll();
    }

    /** Ends the event sky for every player at once. */
    public void resetAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            restore(player);
            clearTint(player);
        }
        affected.clear();
        tints.clear();
        preset = null;
        world = null;
        active = false;
        blend = 0;
    }

    /**
     * Draws the red vignette around a player's screen.
     *
     * @param strength 0 (off) to 1 (strongest)
     */
    public void setTint(Player player, double strength) {
        if (strength <= 0.01) {
            clearTint(player);
            return;
        }

        // The client reddens the screen when the border is closer than the warning
        // distance. A copy of the real border keeps the border itself unchanged.
        WorldBorder real = player.getWorld().getWorldBorder();
        WorldBorder border = tints.get(player.getUniqueId());
        if (border == null) {
            border = Bukkit.createWorldBorder();
            border.setCenter(real.getCenter().getX(), real.getCenter().getZ());
            border.setSize(real.getSize());
            tints.put(player.getUniqueId(), border);
            player.setWorldBorder(border);
        }

        Location location = player.getLocation();
        double offset = Math.max(
                Math.abs(location.getX() - border.getCenter().getX()),
                Math.abs(location.getZ() - border.getCenter().getZ())
        );
        double distance = Math.max(0, border.getSize() / 2 - offset);
        double warning = distance / (1 - Math.min(strength, 0.95));
        border.setWarningDistance((int) Math.min(Integer.MAX_VALUE, Math.ceil(warning)));
    }

    public void clearTint(Player player) {
        if (tints.remove(player.getUniqueId()) != null) {
            player.setWorldBorder(null);
        }
    }

    private void step() {
        stepEvent();
        stepMoments();
    }

    private void stepMoments() {
        moments.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            Moment moment = entry.getValue();
            if (player == null) return true;

            SkyFrame frame = moment.frames.get(moment.frame);
            moment.elapsed += STEP_TICKS;
            double progress = Math.min(1, moment.elapsed / (double) Math.max(1, frame.ticks()));
            moment.offset = moment.from + (moment.to - moment.from) * progress;

            if (progress >= 1 && ++moment.frame >= moment.frames.size()) {
                // While an event runs, its next step takes over again.
                if (!affected.contains(player.getUniqueId())) player.resetPlayerTime();
                return true;
            }
            long shown = normalTime(player) + Math.round(moment.offset);
            // Negative on the first day of a world; whole days can be added without a visible change.
            player.setPlayerTime(shown < 0 ? shown + DAY * 8 : shown, false);
            if (progress >= 1) beginFrame(player, moment);
            return false;
        });
    }

    private void beginFrame(Player player, Moment moment) {
        SkyFrame frame = moment.frames.get(moment.frame);
        moment.elapsed = 0;
        moment.from = moment.offset;
        if (frame.dayTime() == SkyFrame.REAL) {
            moment.to = 0;
            return;
        }
        // Take the shorter way around the clock.
        long distance = Math.floorMod(frame.dayTime() - normalTime(player) - Math.round(moment.from), DAY);
        moment.to = moment.from + (distance > DAY / 2 ? distance - DAY : distance);
    }

    /** The time the player would see without an animation. */
    private long normalTime(Player player) {
        return preset != null && player.getWorld().equals(world) ? shownTime() : player.getWorld().getFullTime();
    }

    private void stepEvent() {
        if (preset == null) return;

        double change = STEP_TICKS / FADE_TICKS;
        blend = Math.clamp(blend + (active ? change : -change), 0, 1);
        if (!active && blend <= 0) {
            resetAll();
            return;
        }

        long shown = shownTime();
        for (Player player : world.getPlayers()) {
            if (affected.add(player.getUniqueId())) {
                player.setPlayerWeather(preset.storm() ? WeatherType.DOWNFALL : WeatherType.CLEAR);
            }
            if (moments.containsKey(player.getUniqueId())) continue;
            if (player.getPlayerTime() != shown || player.isPlayerTimeRelative()) {
                player.setPlayerTime(shown, false);
            }
        }
    }

    private long shownTime() {
        long offset = Math.floorMod(preset.dayTime() - world.getTime(), DAY);
        if (!forward) offset -= DAY;

        double eased = blend * blend * (3 - 2 * blend);
        // Keeps the day count, and with it the moon phase.
        long shown = world.getFullTime() + Math.round(offset * eased);
        return shown < 0 ? shown + DAY * 8 : shown;
    }

    private void chooseDirection() {
        // Switching direction mid-fade would make the sky jump.
        if (blend > 0 && blend < 1) return;
        forward = Math.floorMod(preset.dayTime() - world.getTime(), DAY) <= DAY / 2;
    }

    private void restore(Player player) {
        if (affected.remove(player.getUniqueId())) {
            if (!moments.containsKey(player.getUniqueId())) player.resetPlayerTime();
            player.resetPlayerWeather();
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        clearTint(event.getPlayer());
        if (moments.remove(event.getPlayer().getUniqueId()) != null) event.getPlayer().resetPlayerTime();
        if (!event.getPlayer().getWorld().equals(world)) {
            restore(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        affected.remove(event.getPlayer().getUniqueId());
        tints.remove(event.getPlayer().getUniqueId());
        moments.remove(event.getPlayer().getUniqueId());
    }
}
