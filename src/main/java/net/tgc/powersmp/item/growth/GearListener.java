package net.tgc.powersmp.item.growth;

import net.tgc.powersmp.ability.FireballAbility;
import net.tgc.powersmp.item.gems.FireballItem;
import net.tgc.powersmp.item.weapons.EmberBlade;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Notices when growing weapons are used. The pickaxe reports its own swings. */
public class GearListener implements Listener {
    private final GearGrowth gear;

    public GearListener(GearGrowth gear) {
        this.gear = gear;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (event.getCause() != DamageCause.ENTITY_ATTACK || event.getFinalDamage() <= 0
                || !(event.getDamager() instanceof Player player) || !isOpponent(player, event.getEntity())) return;
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (GearGrowth.of(hand) instanceof EmberBlade) gear.use(player, hand, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || !isOpponent(killer, event.getEntity())) return;
        ItemStack hand = killer.getInventory().getItemInMainHand();
        if (GearGrowth.of(hand) instanceof EmberBlade blade) gear.use(killer, hand, (int) gear.value(blade, "kill-xp", 3));
    }

    /** Adds the damage a fireball got from its item. */
    @EventHandler(ignoreCancelled = true)
    public void onFireball(EntityDamageByEntityEvent event) {
        if (event.getCause() != DamageCause.PROJECTILE || !(event.getDamager() instanceof Fireball ball)) return;
        Double bonus = ball.getPersistentDataContainer().get(FireballAbility.BONUS, PersistentDataType.DOUBLE);
        if (bonus != null) event.setDamage(event.getDamage() + bonus);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFireballHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Fireball ball) || !(ball.getShooter() instanceof Player player)
                || !isOpponent(player, event.getEntity())
                || !ball.getPersistentDataContainer().has(FireballAbility.TRAINS)) return;
        // One fireball counts once, even if its explosion hits a whole group.
        ball.getPersistentDataContainer().remove(FireballAbility.TRAINS);
        for (ItemStack hand : new ItemStack[]{player.getInventory().getItemInMainHand(), player.getInventory().getItemInOffHand()}) {
            if (GearGrowth.of(hand) instanceof FireballItem) {
                gear.use(player, hand, 1);
                return;
            }
        }
    }

    /** A netherite upgrade keeps the level, but the normal values of the new material must be written. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onUpgrade(PrepareSmithingEvent event) {
        GrowingItem item = GearGrowth.of(event.getResult());
        if (item == null) return;
        ItemStack result = event.getResult().clone();
        gear.refresh(result, item);
        event.setResult(result);
    }

    /** Harmless animals and armor stands do not train a weapon. */
    private static boolean isOpponent(Player player, Entity victim) {
        return victim instanceof Enemy || victim instanceof Player && victim != player;
    }
}
