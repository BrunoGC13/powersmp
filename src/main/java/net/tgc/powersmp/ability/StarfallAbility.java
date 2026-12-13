package net.tgc.powersmp.ability;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.api.ability.Ability;
import net.tgc.powersmp.api.ability.AbilityContext;
import net.tgc.powersmp.api.ability.AbilityTrigger;
import net.tgc.powersmp.events.meteor.MeteorFlight;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.util.RayTraceResult;

import java.util.Set;

public class StarfallAbility implements Ability {
    private static final double RANGE = 40;
    private static final double RADIUS = 4;
    private static final double DAMAGE = 12;

    @Override public String getId() { return "starfall"; }
    @Override public String getDisplayName() { return "Starfall"; }
    @Override public Set<AbilityTrigger> getTriggers() { return Set.of(AbilityTrigger.RIGHT_CLICK); }
    @Override public double getPowerCost() { return 60; }
    @Override public long getCooldownTicks() { return 600; }

    @Override
    public void execute(AbilityContext context) {
        Player player = context.getPlayer();
        if (context.getEvent() instanceof PlayerInteractEvent event) event.setCancelled(true);

        Location target = findTarget(player);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.6f, 1.6f);
        player.sendActionBar(Component.text("☄ Starfall!", NamedTextColor.GOLD));

        MeteorFlight.launch(Main.getInstance(), target, 1f, 25, 30, () -> {
            if (!player.isOnline()) return;
            for (LivingEntity entity : target.getNearbyLivingEntities(RADIUS)) {
                // Normal player damage, so safe zones and AFK protection still apply.
                if (!entity.equals(player) && (entity instanceof Enemy || entity instanceof Player)) {
                    entity.damage(DAMAGE, player);
                }
            }
        });
    }

    private static Location findTarget(Player player) {
        RayTraceResult hit = player.getWorld().rayTraceBlocks(
                player.getEyeLocation(), player.getEyeLocation().getDirection(), RANGE, FluidCollisionMode.NEVER, true);
        if (hit != null) return hit.getHitPosition().toLocation(player.getWorld());

        // Looking at the sky: drop it on the ground in front of the player.
        Location ahead = player.getLocation().add(player.getLocation().getDirection().setY(0).multiply(15));
        ahead.setY(player.getWorld().getHighestBlockYAt(ahead) + 1);
        return ahead;
    }
}
