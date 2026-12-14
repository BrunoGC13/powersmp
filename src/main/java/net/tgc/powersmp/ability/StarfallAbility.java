package net.tgc.powersmp.ability;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.ability.starfall.StarfallStrike;
import net.tgc.powersmp.api.ability.Ability;
import net.tgc.powersmp.api.ability.AbilityContext;
import net.tgc.powersmp.api.ability.AbilityTrigger;
import org.bukkit.FluidCollisionMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.util.RayTraceResult;

import java.util.Set;

public class StarfallAbility implements Ability {
    private static final double RANGE = 40;

    @Override public String getId() { return "starfall"; }
    @Override public String getDisplayName() { return "Starfall"; }
    @Override public Set<AbilityTrigger> getTriggers() { return Set.of(AbilityTrigger.RIGHT_CLICK); }
    @Override public double getPowerCost() { return 60; }
    @Override public long getCooldownTicks() { return 600; }

    @Override
    public void execute(AbilityContext context) {
        Player player = context.getPlayer();
        if (context.getEvent() instanceof PlayerInteractEvent event) event.setCancelled(true);

        player.sendActionBar(Component.text("☄ Starfall!", NamedTextColor.GOLD));
        StarfallStrike.launch(Main.getInstance(), player, findTarget(player));
    }

    private static Location findTarget(Player player) {
        World world = player.getWorld();
        RayTraceResult hit = world.rayTraceBlocks(
                player.getEyeLocation(), player.getEyeLocation().getDirection(), RANGE, FluidCollisionMode.NEVER, true);
        // The nether has a roof, so the highest block would be above it.
        if (world.getEnvironment() == World.Environment.NETHER) {
            return hit != null ? hit.getHitPosition().toLocation(world) : player.getLocation();
        }

        // Looking at the sky: drop it on the ground in front of the player.
        Location target = hit != null
                ? hit.getHitPosition().toLocation(world)
                : player.getLocation().add(player.getLocation().getDirection().setY(0).multiply(15));
        // It comes from the sky, so it hits the first thing in its way: roofs protect what is below.
        target.setY(world.getHighestBlockYAt(target, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1);
        return target;
    }
}
