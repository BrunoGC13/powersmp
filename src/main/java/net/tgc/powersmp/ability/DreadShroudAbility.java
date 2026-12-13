package net.tgc.powersmp.ability;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.tgc.powersmp.api.ability.Ability;
import net.tgc.powersmp.api.ability.AbilityContext;
import net.tgc.powersmp.api.ability.AbilityTrigger;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;

public class DreadShroudAbility implements Ability {
    private static final int DURATION_TICKS = 120;

    @Override public String getId() { return "dread_shroud"; }
    @Override public String getDisplayName() { return "Dread Shroud"; }
    @Override public Set<AbilityTrigger> getTriggers() { return Set.of(AbilityTrigger.RIGHT_CLICK); }
    @Override public double getPowerCost() { return 40; }
    @Override public long getCooldownTicks() { return 900; }

    @Override
    public void execute(AbilityContext context) {
        Player player = context.getPlayer();
        if (context.getEvent() instanceof PlayerInteractEvent event) event.setCancelled(true);

        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, DURATION_TICKS, 0, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, DURATION_TICKS, 1, false, false));
        player.getWorld().spawnParticle(Particle.LARGE_SMOKE, player.getLocation().add(0, 1, 0),
                60, 0.4, 0.8, 0.4, 0.03);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1f, 0.5f);
        player.sendActionBar(Component.text("☠ Dread Shroud!", NamedTextColor.DARK_RED));
    }
}
