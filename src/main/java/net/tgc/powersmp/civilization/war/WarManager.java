package net.tgc.powersmp.civilization.war;

import net.tgc.powersmp.Main;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationManager;
import org.bukkit.Bukkit;

import java.util.List;

/**
 * Wars between two civilizations. While one runs, the towers of both sides shoot the other side
 * on sight and nothing of value can be moved. It ends when a chest falls, with peace, or over time.
 */
public class WarManager {
    private static final long CHECK_TICKS = 20 * 30;

    private final Main plugin;
    private final CivilizationManager manager;

    public WarManager(Main plugin, CivilizationManager manager) {
        this.plugin = plugin;
        this.manager = manager;
        Bukkit.getScheduler().runTaskTimer(plugin, this::endExpired, CHECK_TICKS, CHECK_TICKS);
    }

    /** Why these two cannot start a war now, or null if they can. */
    public String problem(Civilization attacker, Civilization target) {
        long now = System.currentTimeMillis();
        if (attacker == target) return "You cannot fight yourself.";
        if (attacker.isAtWar()) return "You are already at war.";
        if (target.isAtWar()) return target.getName() + " is already at war.";
        if (attacker.getWarPauseUntil() > now) return "Your civilization needs a rest after its last war.";
        if (target.getWarPauseUntil() > now) return target.getName() + " is resting after its last war.";
        if (isProtected(attacker) || isProtected(target)) return "New civilizations are protected for a while.";
        return null;
    }

    public boolean isProtected(Civilization civ) {
        return getProtectedUntil(civ) > System.currentTimeMillis();
    }

    public long getProtectedUntil(Civilization civ) {
        return civ.getFounded() + manager.getSettings().protectionMillis;
    }

    public void start(Civilization attacker, Civilization target) {
        long ends = System.currentTimeMillis() + manager.getSettings().warMillis;
        attacker.setWar(target.getKey(), ends);
        target.setWar(attacker.getKey(), ends);
        manager.changed(attacker);
        manager.changed(target);
        announceStart(attacker, "Your civilization is at war with <yellow>" + target.getName() + "<white>!");
        announceStart(target, "<yellow>" + attacker.getName() + " <red>declared war on you!");
    }

    private void announceStart(Civilization civ, String message) {
        CivilizationManager.tellAll(civ, message);
        CivilizationManager.tellAll(civ, "<gray>Towers shoot enemies on sight. Destroy their chest with a siege cannon to win.");
        civ.getOnlineMembers().forEach(plugin.getMoments()::warDeclared);
    }

    /** Offers peace, or accepts the offer of the enemy. */
    public void offerPeace(Civilization civ) {
        Civilization enemy = manager.get(civ.getEnemy());
        if (enemy == null || civ.getPeaceOffers().contains(enemy.getKey())) {
            endWarOf(civ, "The war is over. Both sides agreed on <green>peace<white>.");
            return;
        }
        enemy.getPeaceOffers().add(civ.getKey());
        CivilizationManager.tellAll(civ, "You offered peace to <yellow>" + enemy.getName() + "<white>.");
        CivilizationManager.tellAll(enemy, "<yellow>" + civ.getName() + " <white>offers peace. The owner can accept with <green>/civ peace<white>.");
    }

    /** Ends the war for both sides. The message may be null. */
    public void endWarOf(Civilization civ, String message) {
        if (!civ.isAtWar()) return;
        Civilization enemy = manager.get(civ.getEnemy());
        for (Civilization side : enemy == null ? List.of(civ) : List.of(civ, enemy)) {
            side.setWar(null, 0);
            side.setWarPauseUntil(System.currentTimeMillis() + manager.getSettings().warCooldownMillis);
            manager.changed(side);
            if (message != null) CivilizationManager.tellAll(side, message);
        }
    }

    private void endExpired() {
        long now = System.currentTimeMillis();
        for (Civilization civ : manager.getAll()) {
            if (civ.isAtWar() && (civ.getWarEnds() <= now || manager.get(civ.getEnemy()) == null)) {
                endWarOf(civ, "The war is over. <gray>Nobody won.");
            }
        }
    }
}
