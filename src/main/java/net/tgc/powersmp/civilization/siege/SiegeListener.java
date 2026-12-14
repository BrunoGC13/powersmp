package net.tgc.powersmp.civilization.siege;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.Component;
import net.tgc.powersmp.civilization.CivilizationItem;
import net.tgc.powersmp.civilization.CivilizationManager;
import net.tgc.powersmp.civilization.CivilizationSystem;
import net.tgc.powersmp.civilization.HitPause;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Placing and breaking siege cannons. Works on protected land on purpose. */
public class SiegeListener implements Listener {
    private final SiegeManager sieges;
    private final HitPause pause = new HitPause();

    public SiegeListener(CivilizationSystem civilizations) {
        this.sieges = civilizations.sieges();
    }

    @EventHandler
    public void onPlace(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() == null
                || CivilizationItem.from(event.getItem(), SiegeCannonItem.class) == null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) return;
        if (event.getBlockFace() != BlockFace.UP || event.getInteractionPoint() == null
                || !event.getClickedBlock().getRelative(BlockFace.UP).isPassable()) {
            player.sendActionBar(Component.text("The cannon needs a free spot on the floor"));
            return;
        }
        Location spot = event.getClickedBlock().getLocation().add(0.5, 0, 0.5);
        spot.setY(event.getInteractionPoint().getY());
        String problem = sieges.start(player, spot);
        if (problem != null) {
            CivilizationManager.tell(player, "<red>" + problem);
        } else if (player.getGameMode() != GameMode.CREATIVE) {
            event.getItem().subtract();
        }
    }

    @EventHandler
    public void onClick(PlayerInteractEntityEvent event) {
        if (sieges.siegeAt(event.getRightClicked()) != null) event.setCancelled(true);
    }

    @EventHandler
    public void onHit(PrePlayerAttackEntityEvent event) {
        Siege siege = sieges.siegeAt(event.getAttacked());
        if (siege == null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        // Anyone may help the defenders, except the one who placed it.
        if (player.getUniqueId().equals(siege.attacker) || player.getGameMode() == GameMode.SPECTATOR || !pause.mayHit(player)) return;
        sieges.hit(siege, player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pause.forget(event.getPlayer());
    }
}
