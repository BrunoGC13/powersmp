package net.tgc.powersmp.civilization.defense;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A slow ball that flies to where the target stood, so moving players can dodge it. */
class CannonTower extends TowerType {
    private static final double SPLASH = 3;
    private static final double SPEED = 1.1;

    CannonTower() {
        super("cannon", "<#e08a5b>Cannon Tower", "Heavy splash damage, can be dodged");
    }

    @Override
    public void shoot(Shot shot) {
        World world = shot.from().getWorld();
        Location aim = shot.target().getLocation();
        Vector way = aim.toVector().subtract(shot.from().toVector());
        int flight = Math.max(6, (int) (way.length() / SPEED));
        double arc = way.length() * 0.12;

        world.playSound(shot.from(), Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1.5f);
        world.spawnParticle(Particle.LARGE_SMOKE, shot.from(), 12, 0.2, 0.2, 0.2, 0.04);
        ItemDisplay ball = world.spawn(shot.from(), ItemDisplay.class, entity -> {
            entity.setPersistent(false);
            entity.setItemStack(new ItemStack(Material.MAGMA_BLOCK));
            entity.setTransformation(scaled(0.55f));
            entity.setTeleportDuration(1);
        });
        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                double part = (double) ++tick / flight;
                Location spot = shot.from().clone().add(way.clone().multiply(part)).add(0, Math.sin(part * Math.PI) * arc, 0);
                if (part < 1 && ball.isValid()) {
                    ball.teleport(spot);
                    world.spawnParticle(Particle.SMOKE, spot, 2, 0.05, 0.05, 0.05, 0.01);
                    return;
                }
                cancel();
                ball.remove();
                hit(shot, aim);
            }
        }.runTaskTimer(shot.plugin(), 1L, 1L);
    }

    private static void hit(Shot shot, Location aim) {
        aim.getWorld().spawnParticle(Particle.EXPLOSION, aim.clone().add(0, 0.5, 0), 3, 0.8, 0.3, 0.8);
        aim.getWorld().playSound(aim, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.1f);
        for (Player enemy : shot.enemies()) {
            if (!DefenseManager.canBeHit(shot.plugin(), enemy) || enemy.getWorld() != aim.getWorld()) continue;
            double distance = enemy.getLocation().distance(aim);
            if (distance > SPLASH) continue;
            enemy.damage(shot.damage() * (1 - distance / SPLASH / 2));
            Vector push = enemy.getLocation().subtract(aim).toVector().setY(0);
            if (push.lengthSquared() > 0.01) push.normalize().multiply(0.5);
            enemy.setVelocity(push.setY(0.35));
        }
    }

    private static Transformation scaled(float size) {
        return new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(size, size, size), new Quaternionf());
    }
}
