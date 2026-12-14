package net.tgc.powersmp.civilization.core;

import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationManager;
import net.tgc.powersmp.civilization.CivilizationSystem;
import net.tgc.powersmp.menus.dialog.CivilizationDialog;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Opening, moving and protecting the chest. */
public class CoreListener implements Listener {
    private final CivilizationSystem civilizations;
    private final CivilizationManager manager;

    public CoreListener(CivilizationSystem civilizations) {
        this.civilizations = civilizations;
        this.manager = civilizations.manager();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onOpen(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock().getType() != CoreService.BLOCK) return;
        Civilization civ = manager.byCore(event.getClickedBlock());
        Player player = event.getPlayer();
        // Sneaking with an item still places blocks against the chest.
        if (civ == null || player.isSneaking() && event.getItem() != null) return;

        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) new CivilizationDialog(civilizations, civ, player).displayDialogTo(player);
    }

    /** Runs first, so nothing else treats the chest as an ordinary block. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent event) {
        if (event.getBlock().getType() != CoreService.BLOCK) return;
        Civilization civ = manager.byCore(event.getBlock());
        if (civ == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!civ.isOwner(player)) {
            CivilizationManager.tell(player, "<red>Only the owner can move this chest.");
        } else if (civilizations.isLocked(civ)) {
            CivilizationManager.tell(player, "<red>You cannot move the chest during a war or siege.");
        } else if (player.getInventory().firstEmpty() < 0) {
            CivilizationManager.tell(player, "<red>Make some room in your inventory first.");
        } else {
            civilizations.core().pickUp(civ, player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        String name = CoreItem.civilization(event.getItemInHand());
        if (name == null) return;

        Player player = event.getPlayer();
        Civilization civ = manager.get(name);
        String problem;
        if (civ == null || civ.isPlaced() || !CoreItem.isCurrent(event.getItemInHand(), civ)) {
            problem = "This chest has lost its power.";
        } else if (!civ.isOwner(player)) {
            problem = "Only the owner of " + civ.getName() + " can place this chest.";
        } else {
            problem = civilizations.core().place(civ, event.getBlock(), player);
        }
        if (problem == null) return;
        event.setCancelled(true);
        CivilizationManager.tell(player, "<red>" + problem);
    }

    // Only the siege cannon can destroy the chest.

    @EventHandler
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isCore);
    }

    @EventHandler
    public void onExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isCore);
    }

    @EventHandler
    public void onChange(EntityChangeBlockEvent event) {
        if (isCore(event.getBlock())) event.setCancelled(true);
    }

    private boolean isCore(Block block) {
        return block.getType() == CoreService.BLOCK && manager.byCore(block) != null;
    }
}
