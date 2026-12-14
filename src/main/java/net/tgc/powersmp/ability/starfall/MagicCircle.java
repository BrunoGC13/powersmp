package net.tgc.powersmp.ability.starfall;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The rune circle that marks the impact point: a ring of turning runes, arrows that point
 * to the centre, a six-pointed star and a beam into the sky. Nothing here is saved.
 */
final class MagicCircle {
    private static final double RADIUS = 7;
    private static final int RUNES = 14;
    private static final int ARROWS = 6;
    private static final Key RUNE_FONT = Key.key("minecraft:alt");
    private static final Color GOLD = Color.fromRGB(0xFFB347);
    private static final Color VIOLET = Color.fromRGB(0xB06BFF);

    private final Location centre;
    private final World world;
    private final List<TextDisplay> runes = new ArrayList<>();
    private final List<TextDisplay> arrows = new ArrayList<>();
    private final BlockDisplay beam;

    MagicCircle(Location centre, float beamHeight) {
        this.centre = centre.clone();
        this.world = centre.getWorld();

        for (int i = 0; i < RUNES; i++) {
            char letter = (char) ('a' + ThreadLocalRandom.current().nextInt(26));
            runes.add(flatText(Component.text(letter).font(RUNE_FONT).color(TextColor.color(VIOLET.asRGB())), 4f));
        }
        for (int i = 0; i < ARROWS; i++) {
            arrows.add(flatText(Component.text("▲").color(TextColor.color(GOLD.asRGB())), 4.5f));
        }
        beam = world.spawn(centre, BlockDisplay.class, display -> {
            display.setPersistent(false);
            display.setBlock(Material.MAGENTA_STAINED_GLASS.createBlockData());
            display.setBrightness(new Display.Brightness(15, 15));
            display.setViewRange(6f);
            display.setInterpolationDuration(2);
            display.setTransformation(beamShape(0.05f, beamHeight));
        });
    }

    /** @param progress 0 when the circle appears, 1 at impact */
    void update(int tick, double progress, float beamHeight) {
        // Turns faster and faster, and the arrows close in on the centre.
        double angle = tick * 0.03 + progress * progress * 5;
        double size = RADIUS * Math.min(1, tick / 12.0);
        double pulse = (tick % 16) / 16.0;

        place(runes, angle, size);
        place(arrows, -angle * 0.6, size * (0.75 - pulse * 0.35));

        drawRing(size + 0.8, -angle, 30, VIOLET);
        drawRing(size - 0.9, angle, 22, GOLD);
        drawStar(size - 1.1, angle);
        drawInwardStreams(size, progress);

        beam.setInterpolationDelay(0);
        beam.setTransformation(beamShape((float) (0.1 + progress * 0.5), beamHeight));
    }

    void remove() {
        runes.forEach(TextDisplay::remove);
        arrows.forEach(TextDisplay::remove);
        beam.remove();
    }

    private TextDisplay flatText(Component text, float scale) {
        return world.spawn(centre, TextDisplay.class, display -> {
            display.setPersistent(false);
            display.text(text);
            display.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            display.setBrightness(new Display.Brightness(15, 15));
            display.setViewRange(3f);
            display.setTeleportDuration(2);
            // Lay the text flat on the floor, facing up.
            display.setTransformation(new Transformation(new Vector3f(),
                    new Quaternionf().rotationX((float) -Math.PI / 2),
                    new Vector3f(scale, scale, scale), new Quaternionf()));
        });
    }

    private void place(List<TextDisplay> displays, double angle, double radius) {
        for (int i = 0; i < displays.size(); i++) {
            double position = angle + Math.PI * 2 * i / displays.size();
            Location spot = onCircle(position, radius, 0.12);
            // Looking outwards turns the top of the letter towards the centre.
            spot.setYaw((float) Math.toDegrees(Math.atan2(-Math.cos(position), Math.sin(position))));
            displays.get(i).teleport(spot);
        }
    }

    private void drawRing(double radius, double angle, int points, Color color) {
        if (radius <= 0) return;
        Particle.DustOptions dust = new Particle.DustOptions(color, 1.3f);
        for (int i = 0; i < points; i++) {
            spawnDust(onCircle(angle + Math.PI * 2 * i / points, radius, 0.15), dust);
        }
    }

    private void drawStar(double radius, double angle) {
        if (radius <= 0) return;
        Particle.DustOptions dust = new Particle.DustOptions(VIOLET, 0.9f);
        for (int corner = 0; corner < 6; corner++) {
            double from = angle + Math.PI * 2 * corner / 6;
            double to = from + Math.PI * 2 / 3;
            for (int step = 0; step < 6; step++) {
                double part = step / 6.0;
                double x = (Math.cos(from) * (1 - part) + Math.cos(to) * part) * radius;
                double z = (Math.sin(from) * (1 - part) + Math.sin(to) * part) * radius;
                spawnDust(Ground.above(world, centre.getX() + x, centre.getY(), centre.getZ() + z, 0.15), dust);
            }
        }
    }

    /** Sparks that fly from the edge to the impact point. */
    private void drawInwardStreams(double radius, double progress) {
        int amount = 3 + (int) (progress * 9);
        for (int i = 0; i < amount; i++) {
            double angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
            Location from = onCircle(angle, radius + 2, 0.3);
            world.spawnParticle(Particle.TRAIL, from, 1, 0, 0, 0, 0,
                    new Particle.Trail(centre.clone().add(0, 0.6, 0), i % 2 == 0 ? GOLD : VIOLET, 16), true);
        }
    }

    private void spawnDust(Location location, Particle.DustOptions dust) {
        world.spawnParticle(Particle.DUST, location, 1, 0, 0, 0, 0, dust, true);
    }

    private Location onCircle(double angle, double radius, double offset) {
        return Ground.above(world, centre.getX() + Math.cos(angle) * radius, centre.getY(),
                centre.getZ() + Math.sin(angle) * radius, offset);
    }

    private static Transformation beamShape(float width, float height) {
        return new Transformation(new Vector3f(-width / 2, 0, -width / 2), new Quaternionf(),
                new Vector3f(width, height, width), new Quaternionf());
    }
}
