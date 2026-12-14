package net.tgc.powersmp.ability.starfall;

import net.tgc.powersmp.Main;
import net.tgc.powersmp.events.RegionProtection;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A wave that runs outwards over the ground. The floor seems to lift as it passes, and
 * everyone it reaches is thrown away from the centre. No real blocks are changed.
 */
public final class Shockwave extends BukkitRunnable {
    static final double RANGE = 18;
    private static final double HEIGHT = 8;
    private static final int RIPPLE_TICKS = 8;

    private record Ripple(BlockDisplay display, int born) {}

    private final Main plugin;
    private final Player caster;
    private final Location centre;
    private final World world;
    private final List<Ripple> ripples = new ArrayList<>();
    private final Set<UUID> thrown = new HashSet<>();
    private int tick;

    private Shockwave(Main plugin, Player caster, Location centre) {
        this.plugin = plugin;
        this.caster = caster;
        this.centre = centre.clone();
        this.world = centre.getWorld();
    }

    /** The caster is thrown even in safe zones. It may be null. */
    public static void start(Main plugin, Player caster, Location centre) {
        new Shockwave(plugin, caster, centre).runTaskTimer(plugin, 0L, 1L);
    }

    @Override
    public void run() {
        tick++;
        double radius = tick + 1;

        if (radius <= RANGE) {
            drawFront(radius);
            if (tick % 2 == 0) liftGround(radius);
            throwEntities(radius);
        }
        animateRipples();
        if (radius > RANGE && ripples.isEmpty()) cancel();
    }

    private void drawFront(double radius) {
        int points = (int) (radius * 5);
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            Location spot = Ground.above(world, centre.getX() + cos * radius, centre.getY(),
                    centre.getZ() + sin * radius, 0.3);
            // A count of 0 makes the offset a direction, so the flames race outwards.
            world.spawnParticle(i % 2 == 0 ? Particle.FLAME : Particle.SOUL_FIRE_FLAME, spot,
                    0, cos, 0.15, sin, 0.35, null, true);
            if (i % 3 == 0) world.spawnParticle(Particle.CLOUD, spot, 0, cos, 0.4, sin, 0.25, null, true);
        }
        if (tick % 3 == 0) {
            world.playSound(centre, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 3f, 0.5f + (float) (radius / RANGE) * 0.4f);
        }
    }

    private void liftGround(double radius) {
        int blocks = (int) (Math.PI * 2 * radius / 1.6);
        for (int i = 0; i < blocks; i++) {
            double angle = Math.PI * 2 * i / blocks;
            Block floor = Ground.find(world, centre.getX() + Math.cos(angle) * radius, centre.getY(),
                    centre.getZ() + Math.sin(angle) * radius);
            if (floor == null) continue;

            ripples.add(new Ripple(world.spawn(floor.getLocation(), BlockDisplay.class, display -> {
                display.setPersistent(false);
                display.setBlock(floor.getBlockData());
                display.setInterpolationDuration(3);
                display.setTransformation(raised(0));
            }), tick));
        }
    }

    private void animateRipples() {
        for (Iterator<Ripple> iterator = ripples.iterator(); iterator.hasNext(); ) {
            Ripple ripple = iterator.next();
            int age = tick - ripple.born();
            if (age >= RIPPLE_TICKS) {
                ripple.display().remove();
                iterator.remove();
            } else if (age == 1 || age == 4) {
                // The client can only animate from a shape it has already shown.
                ripple.display().setInterpolationDelay(0);
                ripple.display().setTransformation(raised(age == 1 ? 0.9f : 0));
            }
        }
    }

    private void throwEntities(double radius) {
        for (LivingEntity entity : centre.getNearbyLivingEntities(RANGE, HEIGHT)) {
            Vector away = entity.getLocation().toVector().subtract(centre.toVector()).setY(0);
            double distance = away.length();
            if (distance > radius || !thrown.add(entity.getUniqueId()) || !canThrow(entity)) continue;

            if (distance < 0.1) {
                away = new Vector(1, 0, 0);
            } else {
                away.multiply(1 / distance);
            }
            double strength = 1 - distance / RANGE;
            entity.setVelocity(away.multiply(0.9 + strength * 1.5).setY(0.5 + strength * 0.5));

            if (entity instanceof Player player) {
                player.sendHurtAnimation(0); // shakes the camera without doing damage
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1f, 0.5f);
            }
        }
    }

    private boolean canThrow(LivingEntity entity) {
        if (!(entity instanceof Player player)) return entity instanceof Enemy;
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) return false;
        if (player.equals(caster)) return true;
        // Safe zones and AFK players are protected, just like from damage.
        return !plugin.getAfkManager().checkPlayer(player) && !RegionProtection.isPvpDenied(player.getLocation());
    }

    private static Transformation raised(float height) {
        // Slightly larger than a block, so it does not flicker against the real one.
        return new Transformation(new Vector3f(-0.01f, height - 0.005f, -0.01f), new Quaternionf(),
                new Vector3f(1.02f, 1.02f, 1.02f), new Quaternionf());
    }
}
