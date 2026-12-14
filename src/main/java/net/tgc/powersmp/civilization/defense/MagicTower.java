package net.tgc.powersmp.civilization.defense;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** A beam that always hits and slows the target down. */
class MagicTower extends TowerType {
    private static final int SLOW_TICKS = 60;

    MagicTower() {
        super("magic", "<#c77dff>Magic Tower", "A beam that slows, short range");
    }

    @Override
    public void shoot(Shot shot) {
        Location end = shot.target().getLocation().add(0, 1, 0);
        Vector way = end.toVector().subtract(shot.from().toVector());
        int points = (int) (way.length() * 2);
        for (int i = 0; i <= points; i++) {
            Location spot = shot.from().clone().add(way.clone().multiply((double) i / Math.max(1, points)));
            spot.getWorld().spawnParticle(Particle.WITCH, spot, 1, 0.02, 0.02, 0.02, 0);
        }
        end.getWorld().playSound(shot.from(), Sound.ENTITY_EVOKER_CAST_SPELL, 1.2f, 1.4f);
        shot.target().damage(shot.damage());
        shot.target().addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, SLOW_TICKS, 1));
    }
}
