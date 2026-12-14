package net.tgc.powersmp.moments;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The animations used by {@link Moments}. */
final class MomentEffects {
    private static final int SHOW_TICKS = 34;

    private MomentEffects() {}

    /** Plays the same sound several times with different pitches, like a short melody. */
    static void notes(Plugin plugin, Player player, Sound sound, float volume, int ticksApart, float... pitches) {
        new BukkitRunnable() {
            private int note;

            @Override
            public void run() {
                if (note >= pitches.length || !player.isOnline()) {
                    cancel();
                    return;
                }
                player.playSound(player.getLocation(), sound, volume, pitches[note++]);
            }
        }.runTaskTimer(plugin, 0L, ticksApart);
    }

    /** A thin ring that moves up around the player once. */
    static void risingRing(Plugin plugin, Player player, Color color, boolean visibleToOthers) {
        Particle.DustOptions dust = new Particle.DustOptions(color, 0.9f);
        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (tick > 16 || !player.isOnline()) {
                    cancel();
                    return;
                }
                for (int i = 0; i < 10; i++) {
                    double angle = Math.PI * 2 * i / 10 + tick * 0.15;
                    Location point = player.getLocation().add(Math.cos(angle) * 0.8, tick * 0.13, Math.sin(angle) * 0.8);
                    if (visibleToOthers) {
                        player.getWorld().spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, dust);
                    } else {
                        player.spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, dust);
                    }
                }
                tick += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    /** The item rises, turns and then flies to the player. Only that player sees it. */
    static void showItem(Plugin plugin, Player player, ItemStack item, Location where) {
        Location start = where.clone();
        start.setYaw(0);
        start.setPitch(0);
        ItemDisplay display = start.getWorld().spawn(start, ItemDisplay.class, entity -> {
            entity.setVisibleByDefault(false);
            entity.setPersistent(false);
            entity.setItemStack(item);
            entity.setBrightness(new Display.Brightness(15, 15));
            entity.setTeleportDuration(2);
            entity.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f(0.6f, 0.6f, 0.6f), new Quaternionf()));
        });
        player.showEntity(plugin, display);

        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                tick += 2;
                if (tick > SHOW_TICKS || !player.isOnline() || !display.isValid()
                        || !display.getWorld().equals(player.getWorld())) {
                    display.remove();
                    cancel();
                    return;
                }
                Location spot = start.clone().add(0, Math.min(1, tick / 12.0) * 0.9, 0);
                if (tick > SHOW_TICKS - 10) {
                    Location goal = player.getLocation().add(0, 1, 0);
                    double part = (tick - (SHOW_TICKS - 10)) / 10.0;
                    spot.add(goal.subtract(spot).toVector().multiply(part * part));
                }
                spot.setYaw(tick * 12);
                display.teleport(spot);
                player.spawnParticle(Particle.END_ROD, spot, 1, 0.15, 0.15, 0.15, 0.01);
            }
        }.runTaskTimer(plugin, 1L, 2L);
    }
}
