package net.tgc.powersmp.skills;

import net.tgc.powersmp.Main;
import net.tgc.powersmp.civilization.Civilization;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import net.tgc.powersmp.menus.dialog.SkillsDialog;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public class SkillsManager {
    private Main plugin;
    public SkillsManager(Main plugin) {
        this.plugin = plugin;
    }

    public void levelUp(Skill skill, Player player) {
        int currentLevel = plugin.getPlayerData().getInt("players." + player.getUniqueId() + ".skills." + skill.getName() + ".level");
        int newLevel = currentLevel + 1;

        plugin.getPlayerData().set("players." + player.getUniqueId() + ".skills." + skill.getName() + ".level", newLevel);
        plugin.getLevelManager().addXp(player, calcXp(newLevel));

        int currentTarget = plugin.getPlayerData().getInt("players." + player.getUniqueId() + ".skills." + skill.getName() + ".target");
        plugin.getPlayerData().set("players." + player.getUniqueId() + ".skills." + skill.getName() + ".target", calcNewTarget(currentTarget));
        plugin.getPlayerData().set("players." + player.getUniqueId() + ".skills." + skill.getName() + ".progress", 0);

        plugin.savePlayerData();
        celebrateLevelUp(player, skill, newLevel);

        if (!(plugin.getPlayerData().isSet("players." + player.getUniqueId() + ".civilization"))) return;
        Civilization civ = plugin.getCivilizationRegistry().getCivilization(plugin.getPlayerData().getString("players." + player.getUniqueId() + ".civilization"));
        plugin.getCivilizationLevelManager().addXP(civ, 1);
    }
    private void celebrateLevelUp(Player player, Skill skill, int level) {
        player.showTitle(Title.title(
                Component.empty(),
                MiniMessage.miniMessage().deserialize("<gold>✦ <white>" + SkillsDialog.Entry.titleOf(skill.getName())
                        + " <gray>is now level <gold><bold>" + level)));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
        player.spawnParticle(Particle.HAPPY_VILLAGER, player.getLocation().add(0, 1, 0), 25, 0.5, 0.7, 0.5, 0);
    }

    /** A chime at 25%, 50% and 75% that rises in pitch, so players hear a level getting close. */
    private void playProgressChime(Player player, int before, int now, int target) {
        int quarter = target <= 0 ? 0 : now * 4 / target;
        if (quarter < 1 || quarter > 3 || quarter == before * 4 / target) return;
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 0.6f + quarter * 0.3f);
    }

    public int calcXp(int level) {
        return (int) (level * plugin.getConfig().getDouble("xp-rewards.skills-levelup", 1.5));
    }

    public int calcNewTarget(int level) {
        return (int) (level * plugin.getConfig().getDouble("target-multiplier"));
    }

    public void addProgress(int amount, Player player, Skill skill) {
        int currentProgress = plugin.getPlayerData().getInt("players." + player.getUniqueId() + ".skills." + skill.getName() + ".progress");
        int newProgress = currentProgress + amount;
        if (newProgress > plugin.getPlayerData().getInt("players." + player.getUniqueId() + ".skills." + skill.getName() + ".target")) {
            levelUp(skill, player);
            return;
        }
        plugin.getPlayerData().set("players." + player.getUniqueId() + ".skills." + skill.getName() + ".progress", newProgress);
        plugin.savePlayerData();
        playProgressChime(player, currentProgress, newProgress, getTarget(player, skill));
    }

    public int getLevel(Player player, Skill skill) {
        return plugin.getPlayerData().getInt("players." + player.getUniqueId() + ".skills." + skill.getName() + ".level");
    }

    public int getProgress(Player player, Skill skill) {
        return plugin.getPlayerData().getInt("players." + player.getUniqueId() + ".skills." + skill.getName() + ".progress");
    }

    public int getTarget(Player player, Skill skill) {
        return plugin.getPlayerData().getInt("players." + player.getUniqueId() + ".skills." + skill.getName() + ".target");
    }

    public void initPlayer(Player player, Skill skill) {
        String base = "players." + player.getUniqueId() + ".skills." + skill.getName() + ".";
        if (plugin.getPlayerData().contains(base + "level")) return;
        plugin.getPlayerData().set(base + "level", 1);
        plugin.getPlayerData().set(base + "progress", 0);
        plugin.getPlayerData().set(base + "target", skill.getTarget());
        plugin.savePlayerData();
    }
}
