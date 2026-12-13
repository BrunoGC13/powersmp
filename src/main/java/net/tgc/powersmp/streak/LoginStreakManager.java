package net.tgc.powersmp.streak;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.events.RewardTable;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;

/**
 * Counts the days in a row a player joins. Reached milestones stay unclaimed until the
 * player collects them in the /streak dialog, so a full inventory or a reset loses nothing.
 */
public class LoginStreakManager implements Listener {
    public enum ClaimResult { CLAIMED, NOTHING_TO_CLAIM, INVENTORY_FULL }

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final Main plugin;
    private final TreeMap<Integer, RewardTable> milestones = new TreeMap<>();
    private final boolean enabled;
    private final int graceDays;
    private final int repeatEvery;
    private final RewardTable repeatReward;
    private final ZoneId zone;

    public LoginStreakManager(Main plugin) {
        this.plugin = plugin;

        File file = new File(plugin.getDataFolder(), "login_rewards.yml");
        if (!file.exists()) plugin.saveResource("login_rewards.yml", false);
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

        enabled = config.getBoolean("enabled", true);
        graceDays = Math.max(0, config.getInt("grace-days", 1));
        zone = readZone(config.getString("timezone", ""));
        repeatEvery = Math.max(1, config.getInt("repeat.every", 5));
        repeatReward = new RewardTable(plugin, config.getConfigurationSection("repeat.reward"));

        ConfigurationSection section = config.getConfigurationSection("milestones");
        if (section != null) {
            for (String day : section.getKeys(false)) {
                try {
                    milestones.put(Integer.parseInt(day), new RewardTable(plugin, section.getConfigurationSection(day)));
                } catch (NumberFormatException exception) {
                    plugin.getLogger().warning("[Streak] '" + day + "' is not a day number and was skipped.");
                }
            }
        }

        if (!enabled) return;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        // Also covers players who stay online past midnight or accept the rules late.
        Bukkit.getScheduler().runTaskTimer(plugin,
                () -> Bukkit.getOnlinePlayers().forEach(this::checkIn), 1200L, 1200L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) checkIn(event.getPlayer());
        }, 60L);
    }

    private void checkIn(Player player) {
        if (plugin.getConfig().getBoolean("enableRules")
                && !plugin.getPlayerData().getBoolean("players." + player.getUniqueId() + ".acceptedRules")) return;
        if (plugin.getAfkManager().checkPlayer(player)) return;

        String path = path(player);
        long today = LocalDate.now(zone).toEpochDay();
        long last = plugin.getPlayerData().getLong(path + "last-day", 0);
        if (last >= today) return;

        int previous = getStreak(player);
        boolean kept = last > 0 && today - last <= 1 + graceDays;
        int streak = kept ? previous + 1 : 1;

        plugin.getPlayerData().set(path + "last-day", today);
        plugin.getPlayerData().set(path + "current", streak);
        plugin.getPlayerData().set(path + "best", Math.max(streak, getBest(player)));

        boolean reached = rewardFor(streak) != null;
        if (reached) {
            List<Integer> unclaimed = new ArrayList<>(getUnclaimed(player));
            unclaimed.add(streak);
            plugin.getPlayerData().set(path + "unclaimed", unclaimed);
        }
        plugin.savePlayerData();

        greet(player, streak, !kept && previous > 1, reached);
    }

    private void greet(Player player, int streak, boolean restarted, boolean reached) {
        if (restarted) {
            player.sendMessage(MM.deserialize("<gold>🔥 <white>Welcome back! <gray>A new streak starts today."));
        } else {
            player.sendMessage(MM.deserialize("<gold>🔥 <white>Login streak: <gold><bold>" + streak
                    + (streak == 1 ? " day" : " days")));
        }

        if (reached) {
            player.sendMessage(MM.deserialize("<gold>🔥 <yellow>You reached a milestone! "
                    + "<click:run_command:'/streak'><hover:show_text:'<gray>Open your rewards'>"
                    + "<green><bold>[Claim reward]</bold></green></hover></click>"));
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
            player.spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.3);
        } else {
            int next = nextMilestone(streak);
            player.sendMessage(MM.deserialize("<gray>Next reward in <white>" + (next - streak)
                    + (next - streak == 1 ? " day" : " days") + "<gray>. See <white>/streak"));
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f,
                    Math.min(2f, 0.8f + streak * 0.08f));
        }
    }

    public ClaimResult claim(Player player) {
        List<Integer> unclaimed = new ArrayList<>(getUnclaimed(player));
        if (unclaimed.isEmpty()) return ClaimResult.NOTHING_TO_CLAIM;

        int day = unclaimed.getFirst();
        RewardTable table = rewardFor(day);
        RewardTable.Reward reward = table == null ? null : table.roll();
        if (reward != null && freeSlots(player) < reward.items().size()) return ClaimResult.INVENTORY_FULL;

        // Saved before handing out, so a reward can never be claimed twice.
        unclaimed.removeFirst();
        plugin.getPlayerData().set(path(player) + "unclaimed", unclaimed);
        plugin.savePlayerData();

        if (reward != null) {
            reward.give(plugin, player);
            player.sendMessage(MM.deserialize("<gold>🔥 <gray>Day <white>" + day + "<gray> reward: ").append(reward.describe()));
        }
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        return ClaimResult.CLAIMED;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int getStreak(Player player) {
        return plugin.getPlayerData().getInt(path(player) + "current");
    }

    public int getBest(Player player) {
        return plugin.getPlayerData().getInt(path(player) + "best");
    }

    public List<Integer> getUnclaimed(Player player) {
        return plugin.getPlayerData().getIntegerList(path(player) + "unclaimed");
    }

    public int getGraceDays() {
        return graceDays;
    }

    /** The first milestone after the given day. Once the list ends, one follows every few days. */
    public int nextMilestone(int day) {
        Integer next = milestones.higherKey(day);
        if (next != null) return next;
        int last = milestones.isEmpty() ? 0 : milestones.lastKey();
        return last + ((day - last) / repeatEvery + 1) * repeatEvery;
    }

    public Component preview(int day) {
        RewardTable reward = rewardFor(day);
        return reward == null ? Component.empty() : reward.preview();
    }

    private RewardTable rewardFor(int day) {
        RewardTable reward = milestones.get(day);
        if (reward != null) return reward;
        int last = milestones.isEmpty() ? 0 : milestones.lastKey();
        return day > last && (day - last) % repeatEvery == 0 ? repeatReward : null;
    }

    private static int freeSlots(Player player) {
        return (int) Arrays.stream(player.getInventory().getStorageContents())
                .filter(item -> item == null || item.isEmpty()).count();
    }

    private ZoneId readZone(String name) {
        if (name == null || name.isBlank()) return ZoneId.systemDefault();
        try {
            return ZoneId.of(name);
        } catch (DateTimeException exception) {
            plugin.getLogger().warning("[Streak] Unknown timezone '" + name + "', using the server's.");
            return ZoneId.systemDefault();
        }
    }

    private static String path(Player player) {
        return "players." + player.getUniqueId() + ".streak.";
    }
}
