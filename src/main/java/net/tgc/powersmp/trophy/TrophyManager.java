package net.tgc.powersmp.trophy;

import net.tgc.powersmp.Main;
import net.tgc.powersmp.api.PowerSMPAPI;
import net.tgc.powersmp.other.FontIcon;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Counts kills, hands out the trophies and works out the bonuses.
 * Every kill gives a bit of strength, but less than the one before, up to a fixed limit.
 */
public class TrophyManager {
    public static final String PLAYERS = "kills";
    private static final FontIcon[] RARITIES = {FontIcon.UNCOMMON, FontIcon.RARE, FontIcon.EPIC, FontIcon.LEGENDARY};

    private final Main plugin;
    private final NamespacedKey damageKey;
    private final boolean enabled;
    private final double maxDamageBonus;
    private final double damageHalfWay;
    private final double maxProtection;
    private final double protectionHalfWay;
    private final double creditRadius;
    private final long sameVictimMillis;

    /** Track → its trophies, lowest first. */
    private final Map<String, List<TrophyItem>> tracks = new LinkedHashMap<>();
    private final Map<EntityType, String> vanillaBosses = new HashMap<>();
    private final Map<String, String> mythicBosses = new HashMap<>();

    public TrophyManager(Main plugin) {
        this.plugin = plugin;
        this.damageKey = new NamespacedKey(plugin, "trophy_damage");

        File file = new File(plugin.getDataFolder(), "trophies.yml");
        if (!file.exists()) plugin.saveResource("trophies.yml", false);
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

        enabled = config.getBoolean("enabled", true);
        maxDamageBonus = Math.max(0, config.getDouble("players.max-bonus", 0.10));
        damageHalfWay = Math.max(1, config.getDouble("players.half-way", 40));
        sameVictimMillis = Math.max(0, config.getLong("players.same-victim-hours", 24)) * 3_600_000L;
        maxProtection = Math.clamp(config.getDouble("bosses.max-bonus", 0.15), 0, 0.9);
        protectionHalfWay = Math.max(1, config.getDouble("bosses.half-way", 15));
        creditRadius = Math.max(1, config.getDouble("bosses.credit-radius", 64));

        loadPlayerTrophies(config.getConfigurationSection("players.tiers"));
        loadBosses(config.getConfigurationSection("bosses.list"), config.getIntegerList("bosses.tiers"));

        // Registered even when turned off, so trophies players already own keep working.
        tracks.values().forEach(trophies -> trophies.forEach(PowerSMPAPI::registerItem));
        Bukkit.getPluginManager().registerEvents(new TrophyDisplayListener(), plugin);
        if (!enabled) return;

        TrophyKillListener kills = new TrophyKillListener(plugin, this);
        Bukkit.getPluginManager().registerEvents(kills, plugin);
        if (Bukkit.getPluginManager().isPluginEnabled("MythicMobs")) {
            Bukkit.getPluginManager().registerEvents(new MythicTrophyListener(this, kills), plugin);
        }
    }

    private void loadPlayerTrophies(ConfigurationSection section) {
        List<TrophyItem> trophies = new ArrayList<>();
        for (int tier = 1; tier <= RARITIES.length; tier++) {
            ConfigurationSection entry = section == null ? null : section.getConfigurationSection(String.valueOf(tier));
            if (entry == null) continue;
            trophies.add(new TrophyItem(plugin, new Trophy(PLAYERS, tier, entry.getInt("kills"),
                    entry.getString("name", "Trophy"), entry.getString("text", ""), RARITIES[tier - 1])));
        }
        tracks.put(PLAYERS, trophies);
    }

    private void loadBosses(ConfigurationSection section, List<Integer> needed) {
        if (section == null) return;
        String[] ranks = {"", " II", " III"};

        for (String id : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(id);
            if (entry == null) continue;

            List<TrophyItem> trophies = new ArrayList<>();
            for (int tier = 1; tier <= Math.min(ranks.length, needed.size()); tier++) {
                trophies.add(new TrophyItem(plugin, new Trophy(id, tier, needed.get(tier - 1),
                        entry.getString("name", id) + ranks[tier - 1], entry.getString("text", ""), RARITIES[tier])));
            }

            String mythicMob = entry.getString("mythic-mob", "");
            String entity = entry.getString("entity", "");
            tracks.put(id, trophies);
            if (!mythicMob.isBlank()) {
                mythicBosses.put(mythicMob, id);
            } else if (!entity.isBlank()) {
                try {
                    vanillaBosses.put(EntityType.valueOf(entity.toUpperCase(Locale.ROOT)), id);
                } catch (IllegalArgumentException exception) {
                    plugin.getLogger().warning("[Trophies] '" + entity + "' is not a mob, so '" + id + "' is turned off.");
                }
            }
        }
    }

    // ── Counting ─────────────────────────────────────────────────────────────

    /** Counts a killed player, unless the same victim was killed a short time ago. */
    void recordPlayerKill(Player killer, Player victim) {
        String path = path(killer) + "victims";
        long now = System.currentTimeMillis();

        // Only recent victims are kept, so the list stays short.
        Map<String, Long> recent = new HashMap<>();
        ConfigurationSection saved = plugin.getPlayerData().getConfigurationSection(path);
        if (saved != null) {
            for (String id : saved.getKeys(false)) {
                if (now - saved.getLong(id) < sameVictimMillis) recent.put(id, saved.getLong(id));
            }
        }
        if (recent.putIfAbsent(victim.getUniqueId().toString(), now) != null) {
            killer.sendRichMessage("<gray>🏆 You already defeated <white>" + victim.getName()
                    + "<gray> recently, so it does not count for your trophies.");
            return;
        }
        plugin.getPlayerData().set(path, null);
        plugin.getPlayerData().createSection(path, recent);
        record(killer, PLAYERS);
    }

    void recordBossKill(Collection<Player> fighters, String boss) {
        fighters.forEach(player -> record(player, boss));
    }

    private void record(Player player, String track) {
        int kills = getKills(player, track) + 1;
        plugin.getPlayerData().set(path(player) + "count." + track, kills);
        plugin.savePlayerData();
        applyBonus(player);

        TrophyItem earned = null;
        for (TrophyItem item : tracks.get(track)) {
            if (item.trophy().kills() == kills) earned = item;
        }
        if (earned != null) {
            TrophyCeremony.play(plugin, player, earned);
            return;
        }
        Trophy next = next(player, track);
        if (next != null) {
            player.sendRichMessage("<gray>🏆 <white>" + kills + "/" + next.kills() + " <gray>kills for " + next.name());
        }
    }

    // ── Bonuses ──────────────────────────────────────────────────────────────

    void applyBonus(Player player) {
        AttributeInstance damage = player.getAttribute(Attribute.ATTACK_DAMAGE);
        if (damage == null) return;
        damage.removeModifier(damageKey);
        double bonus = getDamageBonus(player);
        if (bonus > 0) {
            damage.addTransientModifier(new AttributeModifier(damageKey, bonus, AttributeModifier.Operation.ADD_SCALAR));
        }
    }

    /** Extra weapon damage, 0.05 = 5%. */
    public double getDamageBonus(Player player) {
        return curve(getKills(player, PLAYERS), maxDamageBonus, damageHalfWay);
    }

    /** Damage from monsters that is taken away, 0.05 = 5%. */
    public double getProtection(Player player) {
        int kills = 0;
        for (String track : tracks.keySet()) {
            if (!track.equals(PLAYERS)) kills += getKills(player, track);
        }
        return curve(kills, maxProtection, protectionHalfWay);
    }

    /** Rises quickly at first, then slower and slower, and never goes above the limit. */
    private static double curve(int kills, double limit, double halfWay) {
        return limit * kills / (kills + halfWay);
    }

    // ── Reading ──────────────────────────────────────────────────────────────

    public boolean isEnabled() {
        return enabled;
    }

    public int getKills(Player player, String track) {
        return plugin.getPlayerData().getInt(path(player) + "count." + track);
    }

    /** Player kills and every boss that can be fought right now. */
    public List<String> getActiveTracks() {
        return tracks.keySet().stream().filter(track -> track.equals(PLAYERS)
                || vanillaBosses.containsValue(track) || mythicBosses.containsValue(track)).toList();
    }

    public List<TrophyItem> getTrophies(String track) {
        return tracks.get(track);
    }

    /** The next trophy to earn, or null once all are earned. */
    public Trophy next(Player player, String track) {
        int kills = getKills(player, track);
        return tracks.get(track).stream().map(TrophyItem::trophy)
                .filter(trophy -> trophy.kills() > kills).findFirst().orElse(null);
    }

    String vanillaBoss(EntityType type) {
        return vanillaBosses.get(type);
    }

    String mythicBoss(String mobName) {
        return mythicBosses.get(mobName);
    }

    double creditRadius() {
        return creditRadius;
    }

    private static String path(Player player) {
        return "players." + player.getUniqueId() + ".trophies.";
    }
}
