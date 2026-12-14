package net.tgc.powersmp.civilization;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.civilization.CivilizationClaims.Result;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps all civilizations in memory and is the only place that adds, removes or moves them.
 * Lookups by name, member or place are direct, so they stay fast with many civilizations.
 */
public class CivilizationManager {
    private static final long SAVE_TICKS = 100;
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final Main plugin;
    private final CivilizationSettings settings;
    private final CivilizationStorage storage;
    private final CivilizationIndex index = new CivilizationIndex();
    private final Map<String, Civilization> byName = new LinkedHashMap<>();
    private final Map<UUID, Civilization> byMember = new HashMap<>();
    private final Set<Civilization> changed = new HashSet<>();

    public CivilizationManager(Main plugin) {
        this.plugin = plugin;
        this.settings = new CivilizationSettings(plugin);
        this.storage = new CivilizationStorage(plugin);

        for (Civilization civ : storage.load()) {
            byName.put(civ.getKey(), civ);
            civ.getMembers().forEach(member -> byMember.put(member, civ));
            index.add(civ);
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::saveChanged, SAVE_TICKS, SAVE_TICKS);
        // Once all plugins are ready: restores regions that were deleted by hand.
        Bukkit.getScheduler().runTask(plugin, () -> byName.values().forEach(this::restoreClaim));
    }

    private void restoreClaim(Civilization civ) {
        Location core = civ.getCore();
        if (core == null) return;
        Result result = CivilizationClaims.claim(civ, core.getWorld(), civ.getX(), civ.getZ(), civ.getRadius());
        if (result != Result.OK) {
            plugin.getLogger().warning("[Civilization] The land of " + civ.getName() + " is not protected: " + result);
        }
    }

    public static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    // ── Looking up ───────────────────────────────────────────────────────────

    public CivilizationSettings getSettings() {
        return settings;
    }

    public Collection<Civilization> getAll() {
        return Collections.unmodifiableCollection(byName.values());
    }

    public Civilization get(String name) {
        return name == null ? null : byName.get(key(name));
    }

    /** The best ones first, by level and then by XP. */
    public List<Civilization> strongest(int amount) {
        return byName.values().stream()
                .sorted(Comparator.comparingInt(Civilization::getLevel).thenComparingInt(Civilization::getXp).reversed())
                .limit(amount).toList();
    }

    public boolean isNameTaken(String name) {
        return get(name) != null || storage.hasFile(key(name));
    }

    public Civilization of(OfflinePlayer player) {
        return byMember.get(player.getUniqueId());
    }

    public Civilization of(UUID player) {
        return byMember.get(player);
    }

    /** The civilization that owns this land, or null. */
    public Civilization at(Location location) {
        for (Civilization civ : near(location)) {
            if (civ.contains(location)) return civ;
        }
        return null;
    }

    /** Civilizations whose land is here or close by. */
    public List<Civilization> near(Location location) {
        return index.near(location);
    }

    /** The civilization whose chest this is, or null. */
    public Civilization byCore(Block block) {
        for (Civilization civ : near(block.getLocation())) {
            if (civ.isCore(block)) return civ;
        }
        return null;
    }

    // ── Changing ─────────────────────────────────────────────────────────────

    /** Registers a new civilization. Its land must be settled already. */
    public void add(Civilization civ) {
        byName.put(civ.getKey(), civ);
        civ.getMembers().forEach(member -> byMember.put(member, civ));
        changed(civ);
    }

    public void remove(Civilization civ) {
        unsettle(civ);
        byName.remove(civ.getKey());
        civ.getMembers().forEach(byMember::remove);
        changed.remove(civ);
        storage.delete(civ.getKey());
    }

    public void addMember(Civilization civ, UUID player) {
        civ.getMembers().add(player);
        byMember.put(player, civ);
        // A player can only be in one, so the other requests are void.
        for (Civilization other : byName.values()) {
            if (other.getRequests().remove(player)) changed(other);
        }
        CivilizationClaims.syncMembers(civ);
        changed(civ);
    }

    public void removeMember(Civilization civ, UUID player) {
        civ.getMembers().remove(player);
        byMember.remove(player);
        CivilizationClaims.syncMembers(civ);
        changed(civ);
    }

    public void setOwner(Civilization civ, UUID player) {
        civ.setOwner(player);
        CivilizationClaims.syncMembers(civ);
        changed(civ);
    }

    /** Claims the land around a block and makes it the new centre. */
    public Result settle(Civilization civ, Block block) {
        int radius = settings.radiusAt(civ.getLevel());
        Result result = CivilizationClaims.claim(civ, block.getWorld(), block.getX(), block.getZ(), radius);
        if (result == Result.OK) {
            index.remove(civ);
            civ.setPlace(block.getWorld().getName(), block.getX(), block.getY(), block.getZ(), radius);
            index.add(civ);
            changed(civ);
        }
        return result;
    }

    /** Gives the land free. */
    public void unsettle(Civilization civ) {
        if (!civ.isPlaced()) return;
        CivilizationClaims.release(civ);
        index.remove(civ);
        civ.clearPlace();
        changed(civ);
    }

    /** Grows the land to the size of the current level. Returns false if something is in the way. */
    boolean grow(Civilization civ) {
        Location core = civ.getCore();
        return core != null && settle(civ, core.getBlock()) == Result.OK;
    }

    // ── Saving ───────────────────────────────────────────────────────────────

    /** Call this after changing a civilization. Changes in a short time are written together. */
    public void changed(Civilization civ) {
        changed.add(civ);
    }

    private void saveChanged() {
        for (Civilization civ : changed) {
            if (byName.get(civ.getKey()) == civ) storage.save(civ);
        }
        changed.clear();
    }

    /** Saves at once, for when the server stops. */
    public void shutdown() {
        saveChanged();
        storage.close();
    }

    // ── Messages ─────────────────────────────────────────────────────────────

    public static void tell(Audience audience, String message) {
        audience.sendMessage(MM.deserialize("<gray>[<yellow>Civilization<gray>] <white>" + message));
    }

    public static void tellAll(Civilization civ, String message) {
        for (Player member : civ.getOnlineMembers()) tell(member, message);
    }
}
