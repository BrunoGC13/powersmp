package net.tgc.powersmp.trophy;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import net.tgc.powersmp.Main;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

/** Hands over a new trophy: it rises above the player, turns and bursts into sparks. */
final class TrophyCeremony extends BukkitRunnable {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int TICKS = 70;

    private final Player player;
    private final ItemDisplay display;
    private int tick;

    private TrophyCeremony(Player player, ItemStack item) {
        this.player = player;
        this.display = player.getWorld().spawn(position(), ItemDisplay.class, entity -> {
            entity.setPersistent(false);
            entity.setItemStack(item);
            entity.setBrightness(new Display.Brightness(15, 15));
            entity.setTeleportDuration(2);
        });
    }

    static void play(Main plugin, Player player, TrophyItem trophy) {
        ItemStack item = trophy.engraved(player);
        // Given first, so nothing is lost if the player leaves during the animation.
        player.getInventory().addItem(item).values().forEach(left ->
                player.getWorld().dropItem(player.getLocation(), left, drop -> drop.setOwner(player.getUniqueId())));

        Component name = MM.deserialize("<bold>" + trophy.trophy().name());
        player.showTitle(Title.title(name, MM.deserialize("<gray>New trophy earned")));
        Bukkit.broadcast(MM.deserialize("<gold>🏆 <white><bold>" + player.getName() + "</bold> <gray>has earned ")
                .append(name.hoverEvent(item.asHoverEvent())));
        player.getWorld().playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BELL_RESONATE, 1f, 0.8f);

        new TrophyCeremony(player, item).runTaskTimer(plugin, 1L, 1L);
    }

    @Override
    public void run() {
        tick++;
        if (!player.isOnline() || player.isDead() || !display.isValid()
                || !display.getWorld().equals(player.getWorld())) {
            display.remove();
            cancel();
            return;
        }

        World world = display.getWorld();
        Location spot = position();
        display.teleport(spot);
        double angle = tick * 0.4;
        for (int side = -1; side <= 1; side += 2) {
            world.spawnParticle(Particle.END_ROD, spot.clone().add(Math.cos(angle) * side, tick % 20 * 0.07 - 0.6,
                    Math.sin(angle) * side), 1, 0, 0, 0, 0);
        }
        if (tick >= TICKS) {
            world.spawnParticle(Particle.TOTEM_OF_UNDYING, spot, 60, 0.3, 0.4, 0.3, 0.4);
            world.playSound(spot, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1f, 1f);
            display.remove();
            cancel();
        }
    }

    private Location position() {
        double rise = Math.min(1, tick / 20.0);
        Location spot = player.getLocation().add(0, 1.6 + rise * 1.3, 0);
        spot.setYaw(tick * 8);
        spot.setPitch(0);
        return spot;
    }
}
