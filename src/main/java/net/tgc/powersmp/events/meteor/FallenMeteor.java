package net.tgc.powersmp.events.meteor;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A landed meteor. It consists only of display entities that are never saved, so it cannot
 * damage builds or stay behind after a crash.
 */
final class FallenMeteor {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final Location location;
    private final boolean giant;
    private final int maxHealth;
    private final long expiresAt;
    private final Interaction hitbox;
    private final TextDisplay label;
    private final List<Entity> entities = new ArrayList<>();
    private final Map<UUID, Integer> hits = new HashMap<>();
    private int health;

    FallenMeteor(Location location, boolean giant, int health, int lifetimeSeconds) {
        this.location = location.clone();
        this.giant = giant;
        this.maxHealth = health;
        this.health = health;
        this.expiresAt = System.currentTimeMillis() + lifetimeSeconds * 1000L;

        float size = giant ? 2.6f : 1.4f;
        World world = location.getWorld();

        addRock(giant ? Material.CRYING_OBSIDIAN : Material.MAGMA_BLOCK, size, 0, size * 0.35, 0, true);
        for (int i = 0; i < 5; i++) {
            double angle = Math.PI * 2 * i / 5;
            addRock(i % 2 == 0 ? Material.BLACKSTONE : Material.BASALT, size * 0.5f,
                    Math.cos(angle) * size * 0.6, size * 0.15, Math.sin(angle) * size * 0.6, false);
        }

        hitbox = world.spawn(location, Interaction.class, entity -> {
            entity.setPersistent(false);
            entity.setInteractionWidth(size * 1.5f);
            entity.setInteractionHeight(size * 1.2f);
            entity.setResponsive(true);
        });
        label = world.spawn(location.clone().add(0, size * 1.2 + 0.5, 0), TextDisplay.class, entity -> {
            entity.setPersistent(false);
            entity.setBillboard(Display.Billboard.CENTER);
            entity.setShadowed(true);
        });
        entities.add(hitbox);
        entities.add(label);
        updateLabel();
    }

    private void addRock(Material material, float size, double x, double y, double z, boolean glowing) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Quaternionf rotation = new Quaternionf().rotationXYZ(
                random.nextFloat(3), random.nextFloat(3), random.nextFloat(3));
        // Keeps the rotated block centred on its position.
        Vector3f centre = rotation.transform(new Vector3f(size / 2, size / 2, size / 2)).negate();

        entities.add(location.getWorld().spawn(location.clone().add(x, y, z), BlockDisplay.class, display -> {
            display.setPersistent(false);
            display.setBlock(material.createBlockData());
            display.setTransformation(new Transformation(
                    centre, rotation, new Vector3f(size, size, size), new Quaternionf()));
            if (glowing) {
                display.setBrightness(new Display.Brightness(15, 15));
                display.setGlowing(true);
                display.setGlowColorOverride(giant ? Color.PURPLE : Color.ORANGE);
            }
        }));
    }

    UUID hitboxId() {
        return hitbox.getUniqueId();
    }

    Location location() {
        return location.clone();
    }

    boolean isGiant() {
        return giant;
    }

    Map<UUID, Integer> hits() {
        return hits;
    }

    /** False once it has expired or its chunk was unloaded. */
    boolean isAlive() {
        return hitbox.isValid() && System.currentTimeMillis() < expiresAt;
    }

    /** Returns true if this hit broke the meteor. */
    boolean hit(Player player) {
        hits.merge(player.getUniqueId(), 1, Integer::sum);
        health--;
        updateLabel();

        World world = location.getWorld();
        Location centre = location.clone().add(0, 0.8, 0);
        float progress = 1f - health / (float) maxHealth;
        world.spawnParticle(Particle.BLOCK, centre, 20, 0.5, 0.5, 0.5, Material.MAGMA_BLOCK.createBlockData());
        world.spawnParticle(Particle.CRIT, centre, 8, 0.4, 0.4, 0.4, 0.2);
        world.playSound(centre, Sound.BLOCK_NETHER_BRICKS_BREAK, 1f, 0.6f + progress * 0.8f);
        return health <= 0;
    }

    void smoulder() {
        Location centre = location.clone().add(0, 0.8, 0);
        World world = location.getWorld();
        world.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, centre, 1, 0.1, 0.1, 0.1, 0.03, null, true);
        world.spawnParticle(Particle.FLAME, centre, 6, 0.5, 0.4, 0.5, 0.01);
        if (ThreadLocalRandom.current().nextInt(3) == 0) {
            world.playSound(centre, Sound.BLOCK_FIRE_AMBIENT, 1f, 0.6f);
        }
    }

    void remove() {
        entities.forEach(Entity::remove);
    }

    private void updateLabel() {
        Component name = MM.deserialize(giant
                ? "<light_purple><bold>☄ Giant Meteor</bold>"
                : "<gold><bold>☄ Meteor</bold>");
        int filled = Math.max(0, Math.round(health * 10f / maxHealth));
        label.text(name.append(MM.deserialize("<newline><red>" + "■".repeat(filled)
                + "<dark_gray>" + "■".repeat(10 - filled) + "<newline><gray>Break it with a pickaxe")));
    }
}
