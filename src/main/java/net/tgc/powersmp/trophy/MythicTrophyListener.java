package net.tgc.powersmp.trophy;

import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.bukkit.events.MythicMobDeathEvent;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/** Boss kills from MythicMobs. Only loaded when that plugin is installed. */
class MythicTrophyListener implements Listener {
    private final TrophyManager trophies;
    private final TrophyKillListener kills;

    MythicTrophyListener(TrophyManager trophies, TrophyKillListener kills) {
        this.trophies = trophies;
        this.kills = kills;
    }

    static boolean isMythicMob(Entity entity) {
        return MythicBukkit.inst().getMobManager().isMythicMob(entity);
    }

    @EventHandler
    public void onMythicDeath(MythicMobDeathEvent event) {
        String boss = trophies.mythicBoss(event.getMobType().getInternalName());
        if (boss != null) trophies.recordBossKill(kills.fightersNear(event.getEntity().getLocation()), boss);
    }
}
