package net.tgc.powersmp.events;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.Main;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

/**
 * Base class for overworld events.
 *
 * <p>To add an event: extend this class, register it in {@link WorldEventManager} and add
 * a section with the same id to events.yml. The manager takes care of scheduling, the sky,
 * the boss bar and clean-up. {@code @EventHandler} methods in the subclass are active from
 * the warm-up until the event ends.</p>
 */
public abstract class WorldEvent implements Listener {
    public enum EndReason {
        /** The full duration passed. */
        TIME_UP,
        /** The event called {@link #finish()}. */
        FINISHED,
        /** An admin, an error or a server stop ended it. */
        CANCELLED
    }

    protected static final MiniMessage MM = MiniMessage.miniMessage();

    protected final Main plugin;
    protected final ConfigurationSection config;
    protected final World world;
    private boolean finished;

    protected WorldEvent(Main plugin, ConfigurationSection config, World world) {
        this.plugin = plugin;
        this.config = config;
        this.world = world;
    }

    public abstract Component title();

    public abstract SkyPreset sky();

    public abstract BossBar.Color color();

    /** Checks whether the event can run now and prepares it. */
    public boolean prepare() {
        return true;
    }

    /** Called once when the sky starts to change, before the event begins. */
    public void warmup(int seconds) {
    }

    /** Called when the warm-up is over. Return false to call the event off. */
    public abstract boolean start();

    /** Called once per second while the event runs. */
    public abstract void tick(int elapsed, int remaining);

    /** Called exactly once for every event that was started. */
    public abstract void end(EndReason reason);

    /** Boss bar text. It can differ per player. */
    public Component barTitle(Player viewer, int remaining) {
        return title().append(MM.deserialize(" <dark_gray>• <white>" + formatTime(remaining)));
    }

    public int durationSeconds() {
        return Math.max(10, config.getInt("duration-seconds", 300));
    }

    /** Ends the event early, on the manager's next tick. */
    protected final void finish() {
        finished = true;
    }

    final boolean isFinished() {
        return finished;
    }

    protected final void broadcast(String message) {
        plugin.getServer().broadcast(MM.deserialize(message));
    }

    protected static String formatTime(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
