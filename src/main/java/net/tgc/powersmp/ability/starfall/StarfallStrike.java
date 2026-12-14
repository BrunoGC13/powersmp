package net.tgc.powersmp.ability.starfall;

import net.tgc.powersmp.Main;
import net.tgc.powersmp.events.SkyFrame;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * The Starcaller Staff's meteor, from the first rune to the shockwave:
 * the circle appears and night falls, the meteor enters the atmosphere in a ring of fire,
 * the sky turns red, and the impact lights it up.
 */
public final class StarfallStrike extends BukkitRunnable {
    private static final int CHARGE_TICKS = 20;
    private static final int FALL_TICKS = 60;
    private static final int TOTAL_TICKS = CHARGE_TICKS + FALL_TICKS;
    private static final double HEIGHT = 220;
    private static final double NETHER_HEIGHT = 30;
    private static final float SIZE = 4.5f;
    private static final double SKY_RANGE = 160;
    private static final double DAMAGE_RADIUS = 4;
    private static final double DAMAGE = 12;

    private static final List<SkyFrame> SKY = List.of(
            new SkyFrame(18000, CHARGE_TICKS),
            new SkyFrame(18000, 16),
            new SkyFrame(12900, FALL_TICKS - 16),
            new SkyFrame(6000, 2),
            new SkyFrame(6000, 6),
            new SkyFrame(SkyFrame.REAL, 50)
    );

    private final Main plugin;
    private final Player caster;
    private final Location target;
    private final World world;
    private final Vector path;
    private final MagicCircle circle;
    private BlockDisplay core;
    private BlockDisplay shell;
    private int tick;

    private StarfallStrike(Main plugin, Player caster, Location target) {
        this.plugin = plugin;
        this.caster = caster;
        this.target = target.clone();
        this.world = target.getWorld();
        this.path = findPath();
        this.circle = new MagicCircle(target, (float) path.getY());
    }

    public static void launch(Main plugin, Player caster, Location target) {
        StarfallStrike strike = new StarfallStrike(plugin, caster, target);
        strike.begin();
        strike.runTaskTimer(plugin, 1L, 1L);
    }

    /** From the target up to the start. It comes in over the caster's target, so they can see it fall. */
    private Vector findPath() {
        if (world.getEnvironment() == World.Environment.NETHER) return new Vector(0, NETHER_HEIGHT, 0);

        Vector away = target.toVector().subtract(caster.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 0.01) return new Vector(0, HEIGHT, 0);
        Vector slanted = away.normalize().multiply(HEIGHT * 0.3).setY(HEIGHT);
        Location start = target.clone().add(slanted);
        // Entities cannot be shown in chunks that are not loaded.
        return world.isChunkLoaded(start.getBlockX() >> 4, start.getBlockZ() >> 4) ? slanted : new Vector(0, HEIGHT, 0);
    }

    private void begin() {
        for (Player player : world.getNearbyPlayers(target, SKY_RANGE, world.getMaxHeight())) {
            plugin.getWorldEventManager().getSky().playMoment(player, SKY);
        }
        sound(Sound.BLOCK_END_PORTAL_SPAWN, 4f, 0.5f);
        sound(Sound.BLOCK_BEACON_ACTIVATE, 4f, 0.5f);
        sound(Sound.ENTITY_WARDEN_SONIC_CHARGE, 4f, 0.6f);
    }

    @Override
    public void run() {
        tick++;
        double progress = tick / (double) TOTAL_TICKS;
        if (tick >= TOTAL_TICKS) {
            cancel();
            removeAll();
            impact();
            return;
        }

        if (tick % 2 == 0) circle.update(tick, progress, (float) path.getY());
        // A heartbeat that gets faster towards the impact.
        if (tick % (progress < 0.4 ? 14 : progress < 0.75 ? 8 : 4) == 0) {
            sound(Sound.ENTITY_WARDEN_HEARTBEAT, 4f, 0.5f + (float) progress * 0.7f);
        }

        if (tick == CHARGE_TICKS) spawnMeteor();
        if (tick > CHARGE_TICKS) fall(tick - CHARGE_TICKS);
    }

    private void spawnMeteor() {
        Location start = target.clone().add(path);
        core = rock(start, Material.MAGMA_BLOCK, SIZE);
        core.setGlowing(true);
        core.setGlowColorOverride(Color.fromRGB(0xFF5A1A));
        shell = rock(start, Material.ORANGE_STAINED_GLASS, SIZE * 1.3f);
        sound(Sound.ENTITY_ENDER_DRAGON_GROWL, 6f, 0.5f);
    }

    private BlockDisplay rock(Location location, Material material, float size) {
        return world.spawn(location, BlockDisplay.class, display -> {
            display.setPersistent(false);
            display.setBlock(material.createBlockData());
            display.setBrightness(new Display.Brightness(15, 15));
            display.setViewRange(8f);
            display.setTeleportDuration(1);
            display.setInterpolationDuration(2);
            display.setTransformation(spun(size, 0));
        });
    }

    private void fall(int fallTick) {
        if (!core.isValid()) return; // its chunk was unloaded, the impact still happens

        double progress = fallTick / (double) FALL_TICKS;
        // Starts slowly and keeps getting faster.
        Location position = target.clone().add(path.clone().multiply(1 - Math.pow(progress, 1.7)));
        core.teleport(position);
        shell.teleport(position);
        if (fallTick % 2 == 0) {
            spin(core, SIZE, fallTick * 0.12f);
            spin(shell, SIZE * 1.3f, fallTick * -0.09f);
        }

        burn(position, progress);
        if (fallTick == 14) enterAtmosphere(position, 1.1);
        if (fallTick == 30) enterAtmosphere(position, 1.6);
        if (fallTick % 5 == 0) {
            sound(Sound.ENTITY_BLAZE_SHOOT, 5f, 0.5f);
            sound(Sound.ENTITY_GHAST_SHOOT, 3f + (float) progress * 3f, 0.5f);
        }
    }

    /** The fire around the meteor grows the deeper it gets. */
    private void burn(Location position, double progress) {
        double spread = SIZE * (0.3 + progress * 0.5);
        Vector up = path.clone().normalize();
        world.spawnParticle(Particle.FLAME, position, 20 + (int) (progress * 50), spread, spread, spread, 0.08, null, true);
        world.spawnParticle(Particle.LAVA, position, 4, spread, spread, spread, 0, null, true);

        // A cone of fire that widens behind the meteor.
        for (int i = 1; i <= 5; i++) {
            Location behind = position.clone().add(up.clone().multiply(i * 3.0));
            double width = SIZE * (0.5 - i * 0.07);
            world.spawnParticle(Particle.FLAME, behind, 8, width, width, width, 0.04, null, true);
            world.spawnParticle(Particle.LARGE_SMOKE, behind, 3, width, width, width, 0.02, null, true);
        }
        world.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, position, 2, spread, spread, spread, 0.01, null, true);

        // Flames are pressed outwards at the front.
        for (int i = 0; i < 16; i++) {
            double angle = Math.PI * 2 * i / 16 + progress * 12;
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, position.clone().subtract(up.clone().multiply(SIZE * 0.6)),
                    0, Math.cos(angle), 0.5, Math.sin(angle), 0.25 + progress * 0.3, null, true);
        }
    }

    /** A ring of fire bursts outwards with a sonic boom. */
    private void enterAtmosphere(Location position, double speed) {
        for (int i = 0; i < 90; i++) {
            double angle = Math.PI * 2 * i / 90;
            world.spawnParticle(i % 3 == 0 ? Particle.SOUL_FIRE_FLAME : Particle.FLAME, position,
                    0, Math.cos(angle), 0, Math.sin(angle), speed, null, true);
            if (i % 3 == 0) {
                world.spawnParticle(Particle.CLOUD, position,
                        0, Math.cos(angle), 0, Math.sin(angle), speed * 0.8, null, true);
            }
        }
        world.spawnParticle(Particle.EXPLOSION_EMITTER, position, 1, 0, 0, 0, 0, null, true);
        sound(Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 6f, 0.5f);
        sound(Sound.ENTITY_WARDEN_SONIC_BOOM, 6f, 0.5f);
    }

    private void impact() {
        world.spawnParticle(Particle.FLASH, target.clone().add(0, 1, 0), 2, 0, 0, 0, 0, Color.fromRGB(0xFFE0B0), true);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, target, 6, 2.5, 1, 2.5, 0, null, true);
        world.spawnParticle(Particle.LAVA, target, 120, 2, 0.5, 2, 0, null, true);
        world.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, target, 40, 2, 0.5, 2, 0.08, null, true);
        // A pillar of fire shoots back up.
        for (int y = 0; y < 24; y++) {
            world.spawnParticle(Particle.FLAME, target.clone().add(0, y, 0), 10, 0.5, 0.5, 0.5, 0.06, null, true);
        }

        sound(Sound.ENTITY_GENERIC_EXPLODE, 10f, 0.5f);
        sound(Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 8f, 0.5f);
        sound(Sound.ITEM_TRIDENT_THUNDER, 8f, 0.5f);
        sound(Sound.ENTITY_WITHER_BREAK_BLOCK, 5f, 0.5f);
        sound(Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 8f, 0.5f);

        if (caster.isOnline()) damageNearby();
        Shockwave.start(plugin, caster, target);
    }

    private void damageNearby() {
        for (LivingEntity entity : target.getNearbyLivingEntities(DAMAGE_RADIUS)) {
            // Normal player damage, so safe zones and AFK protection still apply.
            if (!entity.equals(caster) && (entity instanceof Enemy || entity instanceof Player)) {
                entity.damage(DAMAGE, caster);
            }
        }
    }

    private void removeAll() {
        circle.remove();
        if (core != null) core.remove();
        if (shell != null) shell.remove();
    }

    private void sound(Sound sound, float volume, float pitch) {
        world.playSound(target, sound, volume, pitch);
    }

    private static void spin(BlockDisplay display, float size, float angle) {
        display.setInterpolationDelay(0);
        display.setTransformation(spun(size, angle));
    }

    /** Blocks are drawn from a corner, so the rotated block is moved back onto its centre. */
    private static Transformation spun(float size, float angle) {
        Quaternionf rotation = new Quaternionf().rotationXYZ(angle, angle * 0.7f, angle * 0.4f);
        Vector3f centre = rotation.transform(new Vector3f(size / 2, size / 2, size / 2)).negate();
        return new Transformation(centre, rotation, new Vector3f(size, size, size), new Quaternionf());
    }
}
