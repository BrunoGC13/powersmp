package net.tgc.powersmp.civilization.defense;

import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

/** Fast single arrows. */
class ArcherTower extends TowerType {
    /** Marks an arrow with the civilization that shot it. */
    static final NamespacedKey ARROW = new NamespacedKey("powersmp", "tower_arrow");
    private static final float SPEED = 2.6f;

    ArcherTower() {
        super("archer", "<#c9d1d9>Archer Tower", "Fast arrows with a long range");
    }

    @Override
    public void shoot(Shot shot) {
        Vector way = shot.target().getEyeLocation().subtract(0, 0.4, 0).subtract(shot.from()).toVector();
        // Aims a little higher the further away the target is, because arrows fall.
        double flight = way.length() / SPEED;
        way.setY(way.getY() + 0.025 * flight * flight);

        Arrow arrow = shot.from().getWorld().spawnArrow(shot.from(), way, SPEED, 1f);
        arrow.setPersistent(false);
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        arrow.setDamage(shot.damage() / SPEED); // arrows multiply their damage with their speed
        arrow.getPersistentDataContainer().set(ARROW, PersistentDataType.STRING, shot.civ().getKey());
        shot.plugin().getServer().getScheduler().runTaskLater(shot.plugin(), arrow::remove, 80L);
        shot.from().getWorld().playSound(shot.from(), Sound.ITEM_CROSSBOW_SHOOT, 1.2f, 0.9f);
    }
}
