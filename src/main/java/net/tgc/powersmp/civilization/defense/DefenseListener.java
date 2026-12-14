package net.tgc.powersmp.civilization.defense;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.Component;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationItem;
import net.tgc.powersmp.civilization.CivilizationManager;
import net.tgc.powersmp.civilization.CivilizationSystem;
import net.tgc.powersmp.civilization.HitPause;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

/** Placing, taking and attacking towers, and noticing who attacks members. */
public class DefenseListener implements Listener {
    private final CivilizationSystem civilizations;
    private final CivilizationManager manager;
    private final DefenseManager defense;
    private final HitPause pause = new HitPause();

    public DefenseListener(CivilizationSystem civilizations) {
        this.civilizations = civilizations;
        this.manager = civilizations.manager();
        this.defense = civilizations.defense();
    }

    @EventHandler
    public void onPlace(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() == null) return;
        TowerItem item = CivilizationItem.from(event.getItem(), TowerItem.class);
        Player player = event.getPlayer();
        Block clicked = event.getClickedBlock();
        if (item == null || clicked.getType().isInteractable() && !player.isSneaking()) return;
        event.setCancelled(true);

        Location spot = clicked.getLocation().add(0.5, 0, 0.5);
        Civilization civ = manager.of(player);
        String problem;
        if (civ == null) {
            problem = "Towers belong on the land of a civilization. Join or found one first.";
        } else if (event.getBlockFace() != BlockFace.UP || event.getInteractionPoint() == null) {
            problem = "Towers need a floor to stand on.";
        } else {
            spot.setY(event.getInteractionPoint().getY());
            problem = defense.place(civ, item.type(), spot, player.getYaw());
        }
        if (problem != null) {
            player.sendActionBar(Component.text(problem));
        } else {
            if (player.getGameMode() != GameMode.CREATIVE) event.getItem().subtract();
            player.sendActionBar(Component.text("The owner can take it back with sneak + right-click"));
        }
    }

    @EventHandler
    public void onTake(PlayerInteractEntityEvent event) {
        DefenseManager.Placed placed = defense.towerAt(event.getRightClicked());
        if (placed == null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !player.isSneaking() || !placed.civ().isOwner(player)) return;
        if (civilizations.isLocked(placed.civ())) {
            player.sendActionBar(Component.text("Not during a war or siege"));
        } else if (placed.tower().isBroken()) {
            player.sendActionBar(Component.text("Wait until it is repaired"));
        } else {
            defense.take(placed, player);
        }
    }

    @EventHandler
    public void onHit(PrePlayerAttackEntityEvent event) {
        DefenseManager.Placed placed = defense.towerAt(event.getAttacked());
        if (placed == null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (placed.civ().isMember(player) || player.getGameMode() == GameMode.SPECTATOR || !pause.mayHit(player)) return;
        defense.hit(placed, player);
    }

    /** Tower arrows only hurt players who do not belong to the civilization. */
    @EventHandler(ignoreCancelled = true)
    public void onArrow(EntityDamageByEntityEvent event) {
        String key = event.getDamager().getPersistentDataContainer().get(ArcherTower.ARROW, PersistentDataType.STRING);
        if (key == null) return;
        Civilization civ = manager.get(key);
        if (!(event.getEntity() instanceof Player victim) || civ == null || civ.isMember(victim)) event.setCancelled(true);
    }

    /** Attacking a member on their own land makes the towers angry. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)
                || !(event.getDamageSource().getCausingEntity() instanceof Player attacker)) return;
        Civilization civ = manager.of(victim);
        if (civ != null && !civ.isMember(attacker) && civ.contains(victim.getLocation())) defense.markHostile(civ, attacker);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        defense.forget(event.getPlayer());
        pause.forget(event.getPlayer());
    }
}
