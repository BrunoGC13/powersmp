package net.tgc.powersmp.civilization;

import net.tgc.powersmp.Main;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Members earn XP for their civilization. Levels bring coins, more land and more tower slots. */
public class CivilizationLevelManager {
    private final Main plugin;
    private final CivilizationManager manager;

    CivilizationLevelManager(Main plugin, CivilizationManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    /** Does nothing for players without a civilization, or while the owner carries the chest. */
    public void addXp(Player member, int xp) {
        Civilization civ = manager.of(member);
        if (civ == null || !civ.isPlaced()) return;

        int needed = manager.getSettings().xpPerLevel;
        civ.setXp(civ.getXp() + xp);
        while (civ.getXp() >= needed) {
            civ.setXp(civ.getXp() - needed);
            levelUp(civ);
        }
        manager.changed(civ);
    }

    private void levelUp(Civilization civ) {
        CivilizationSettings settings = manager.getSettings();
        int level = civ.getLevel() + 1;
        int oldRadius = civ.getRadius();
        civ.setLevel(level);
        boolean grown = manager.grow(civ);

        int coins = settings.coinsPerLevel * level;
        for (UUID id : civ.getMembers()) {
            OfflinePlayer member = Bukkit.getOfflinePlayer(id);
            plugin.getCoinsEconomy().depositPlayer(member, coins); // offline members get their coins too
            if (member.getPlayer() != null) plugin.getMoments().civilizationLevelUp(member.getPlayer(), level);
        }
        CivilizationManager.tellAll(civ, "Your civilization reached level <green>" + level
                + "<white>! Everyone gets <yellow>" + coins + " coins<white>.");
        if (civ.getRadius() > oldRadius) {
            CivilizationManager.tellAll(civ, "<gray>Your land now reaches <white>" + civ.getRadius() + " blocks <gray>from the chest.");
        } else if (!grown) {
            CivilizationManager.tellAll(civ, "<gray>Your land could not grow, because other land is in the way.");
        }
        if (settings.towerSlotsAt(level) > settings.towerSlotsAt(level - 1)) {
            CivilizationManager.tellAll(civ, "<gray>You can now place <white>" + settings.towerSlotsAt(level) + " towers<gray>.");
        }
    }
}
