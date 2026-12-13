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

    /** Gives every player their real sky back at once. */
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
            player.resetPlayerTime();
            player.resetPlayerWeather();
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        clearTint(event.getPlayer());
        if (!event.getPlayer().getWorld().equals(world)) {
            restore(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        affected.remove(event.getPlayer().getUniqueId());
        tints.remove(event.getPlayer().getUniqueId());
    }
}
