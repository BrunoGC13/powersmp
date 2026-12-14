package net.tgc.powersmp.ability;

import net.tgc.powersmp.api.ability.Ability;
import net.tgc.powersmp.api.ability.AbilityContext;
import net.tgc.powersmp.api.ability.AbilityTrigger;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.item.gems.FireballItem;
import net.tgc.powersmp.item.growth.GearGrowth;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Fireball;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.Set;

public class FireballAbility implements Ability {
    /** Extra damage of a fireball. */
    public static final NamespacedKey BONUS = new NamespacedKey("powersmp", "fireball_bonus");
    /** Marks a fireball that came from the Fire Sword and has not hit anything yet. */
    public static final NamespacedKey TRAINS = new NamespacedKey("powersmp", "fireball_trains");

    @Override public String getId() { return "fireball"; }
    @Override public String getDisplayName() { return "Fireball"; }

    @Override public Set<AbilityTrigger> getTriggers() { return Set.of(AbilityTrigger.RIGHT_CLICK); }

    @Override public double getPowerCost()   { return 20; }
    @Override public long getCooldownTicks() { return 60; } // 3 seconds

    @Override
    public double getPowerCost(ItemStack item) {
        if (!(GearGrowth.of(item) instanceof FireballItem sword)) return getPowerCost();
        return Math.max(1, getPowerCost() - sword.power(Main.getInstance().getGearGrowth().level(item)));
    }

    @Override
    public long getCooldownTicks(ItemStack item) {
        if (!(GearGrowth.of(item) instanceof FireballItem sword)) return getCooldownTicks();
        return Math.max(10, Math.round(getCooldownTicks() - sword.cooldown(Main.getInstance().getGearGrowth().level(item)) * 20));
    }

    @Override
    public void execute(AbilityContext context) {
        Player p = context.getPlayer();
        if (context.getEvent() instanceof PlayerInteractEvent e) e.setCancelled(true);
        Fireball fb = p.launchProjectile(Fireball.class);
        fb.setShooter(p);
        if (GearGrowth.of(context.getItem()) instanceof FireballItem sword) {
            double bonus = sword.damage(Main.getInstance().getGearGrowth().level(context.getItem()));
            fb.getPersistentDataContainer().set(BONUS, PersistentDataType.DOUBLE, bonus);
            fb.getPersistentDataContainer().set(TRAINS, PersistentDataType.BOOLEAN, true);
        }
    }
}
