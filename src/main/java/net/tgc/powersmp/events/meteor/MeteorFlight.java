package net.tgc.powersmp.events.meteor;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/**
 * A burning rock that flies from the sky to a point on the ground. Purely visual: it never
 * changes blocks and hurts nobody. What happens on impact is up to the caller.
 */
public final class MeteorFlight extends BukkitRunnable {
    private final Location target;
    private final float size;
    private final int flightTicks;
    private final Runnable onImpact;
    private final Vector step;
    private final BlockDisplay rock;
    private int ticks;

    private MeteorFlight(Location target, float size, int flightTicks, double height, Runnable onImpact) {
        this.target = target.clone();
        this.size = size;
        this.flightTicks = flightTicks;
        this.onImpact = onImpact;

        Location start = startAbove(target, height);
        this.step = target.toVector().subtract(start.toVector()).multiply(1.0 / flightTicks);
        this.rock = target.getWorld().spawn(start, BlockDisplay.class, display -> {
            display.setPersistent(false);
            display.setBlock(Material.MAGMA_BLOCK.createBlockData());
            display.setBrightness(new Display.Brightness(15, 15));
            display.setViewRange(4f);
            display.setTeleportDuration(1);
            display.setGlowing(true);
            display.setGlowColorOverride(Color.fromRGB(0xFF7A1A));
            // Blocks are drawn from a corner, so move the rock to its centre.
            display.setTransformation(new Transformation(
                    new Vector3f(-size / 2, -size / 2, -size / 2), new AxisAngle4f(),
                    new Vector3f(size, size, size), new AxisAngle4f()));
        });
    }

    public static void launch(Plugin plugin, Location target, float size, int flightTicks, double height,
                              Runnable onImpact) {
        new MeteorFlight(target, size, flightTicks, height, onImpact).runTaskTimer(plugin, 1L, 1L);
    }

    /** A slanted path looks better, but it must not start in an unloaded chunk. */
    private static Location startAbove(Location target, double height) {
        double angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        double distance = height * 0.5;
        Location slanted = target.clone().add(Math.cos(angle) * distance, height, Math.sin(angle) * distance);
        boolean loaded = target.getWorld().isChunkLoaded(slanted.getBlockX() >> 4, slanted.getBlockZ() >> 4);
        return loaded ? slanted : target.clone().add(0, height, 0);
    }

    @Override
    public void run() {
        if (!rock.isValid()) {
            cancel();
            return;
        }
        if (++ticks >= flightTicks) {
            cancel();
            rock.remove();
            impact();
            return;
        }

        World world = target.getWorld();
        Location position = rock.getLocation().add(step);
        rock.teleport(position);
        world.spawnParticle(Particle.FLAME, position, 12, size / 3, size / 3, size / 3, 0.02, null, true);
        world.spawnParticle(Particle.LAVA, position, 2, size / 4, size / 4, size / 4, 0, null, true);
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, position, 3, size / 3, size / 3, size / 3, 0.01, null, true);
        if (ticks % 8 == 0) {
            world.playSound(position, Sound.ENTITY_BLAZE_SHOOT, SoundCategory.AMBIENT, 5f, 0.5f);
        }
        if (ticks % 4 == 0) warn(world);
    }

    /** A ring of fire shows where it will land. */
    private void warn(World world) {
        double radius = size + 1.5;
        for (int i = 0; i < 16; i++) {
            double angle = Math.PI * 2 * i / 16;
            world.spawnParticle(Particle.SMALL_FLAME,
                    target.clone().add(Math.cos(angle) * radius, 0.15, Math.sin(angle) * radius),
                    1, 0, 0, 0, 0);
        }
    }

    private void impact() {
        World world = target.getWorld();
        world.spawnParticle(Particle.EXPLOSION_EMITTER, target, 1, 0, 0, 0, 0, null, true);
        world.spawnParticle(Particle.LAVA, target, (int) (30 * size), size, 0.5, size, 0, null, true);
        world.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, target, 12, size / 2, 0.3, size / 2, 0.04, null, true);
        world.playSound(target, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.AMBIENT, 5f, 0.6f);
        onImpact.run();
    }
}
