package net.tgc.powersmp.trophy;

import net.tgc.powersmp.Main;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Notices kills and applies the bonuses. */
class TrophyKillListener implements Listener {
    private static final long FIGHT_MILLIS = 60_000;

    private final Main plugin;
    private final TrophyManager trophies;
    /** When each player last hit something that is not a player. */
    private final Map<UUID, Long> lastFight = new HashMap<>();

    TrophyKillListener(Main plugin, TrophyManager trophies) {
        this.plugin = plugin;
        this.trophies = trophies;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getPlayer();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim) || sameConnection(killer, victim)) return;
        trophies.recordPlayerKill(killer, victim);
    }

    /** Second accounts of the same household do not count. */
    private static boolean sameConnection(Player first, Player second) {
        return first.getAddress() != null && second.getAddress() != null
                && Objects.equals(first.getAddress().getAddress(), second.getAddress().getAddress());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMobDeath(EntityDeathEvent event) {
        String boss = trophies.vanillaBoss(event.getEntityType());
        if (boss == null || isMythicMob(event.getEntity())) return;
        trophies.recordBossKill(fightersNear(event.getEntity().getLocation()), boss);
    }

    private static boolean isMythicMob(Entity entity) {
        return Bukkit.getPluginManager().isPluginEnabled("MythicMobs") && MythicTrophyListener.isMythicMob(entity);
    }

    /** Everyone close by who has been fighting, so a whole group gets the kill but spectators do not. */
    List<Player> fightersNear(Location location) {
        long now = System.currentTimeMillis();
        List<Player> fighters = new ArrayList<>();
        for (Player player : location.getNearbyPlayers(trophies.creditRadius())) {
            boolean fought = now - lastFight.getOrDefault(player.getUniqueId(), 0L) < FIGHT_MILLIS;
            boolean playing = player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE;
            if (fought && playing && !player.isDead() && !plugin.getAfkManager().checkPlayer(player)) fighters.add(player);
        }
        return fighters;
    }

    // Also listens to cancelled hits: bosses with custom models may handle the damage themselves.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamageSource().getCausingEntity() instanceof Player player && !(event.getEntity() instanceof Player)) {
            lastFight.put(player.getUniqueId(), System.currentTimeMillis());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHurt(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Entity attacker = event.getDamageSource().getCausingEntity();
        if (!(attacker instanceof LivingEntity) || attacker instanceof Player) return;
        double protection = trophies.getProtection(player);
        if (protection > 0) event.setDamage(event.getDamage() * (1 - protection));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        trophies.applyBonus(event.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (event.getPlayer().isOnline()) trophies.applyBonus(event.getPlayer());
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastFight.remove(event.getPlayer().getUniqueId());
    }
}
