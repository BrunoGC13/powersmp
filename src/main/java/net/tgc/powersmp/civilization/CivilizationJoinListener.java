package net.tgc.powersmp.civilization;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** Tells members what they missed while they were offline. */
class CivilizationJoinListener implements Listener {
    private final CivilizationManager manager;

    CivilizationJoinListener(CivilizationManager manager) {
        this.manager = manager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Civilization civ = manager.of(player);
        if (civ == null) return;

        Civilization enemy = manager.get(civ.getEnemy());
        if (enemy != null) CivilizationManager.tell(player, "<red>You are at war with <yellow>" + enemy.getName() + "<red>!");
        if (civ.isOwner(player)) {
            if (!civ.getRequests().isEmpty()) {
                CivilizationManager.tell(player, "<green>" + civ.getRequests().size()
                        + " <white>waiting to join. See <yellow>/civ info<white>.");
            }
            if (!civ.isPlaced()) {
                CivilizationManager.tell(player, "Your civilization has no land. Place its chest, or get a new one with <yellow>/civ chest<white>.");
            }
        }
    }
}
