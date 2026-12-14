package net.tgc.powersmp.civilization;

import net.tgc.powersmp.civilization.defense.Tower;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The state of one civilization. It holds no game logic. Whoever changes something here
 * calls {@link CivilizationManager#changed} afterwards, so it is saved.
 */
public class Civilization {
    private final String name;
    private final long founded;
    private final Set<UUID> members = new LinkedHashSet<>();
    private final Set<UUID> requests = new LinkedHashSet<>();
    private final List<Tower> towers = new ArrayList<>();
    /** Towers that are not standing, type → amount. */
    private final Map<String, Integer> storedTowers = new HashMap<>();
    /** Civilizations that offered peace to this one. */
    private final Set<String> peaceOffers = new LinkedHashSet<>();

    private UUID owner;
    private int level = 1;
    private int xp;
    private double treasury;
    private boolean guarded;

    // Where the chest stands. While the owner carries it, "placed" is false.
    private boolean placed;
    private String world;
    private int x;
    private int y;
    private int z;
    private int radius;
    /** Changes every time a chest item is handed out, so older copies stop working. */
    private String coreToken = "";

    private String enemy;
    private long warEnds;
    private long warPauseUntil;

    public Civilization(String name, UUID owner, long founded) {
        this.name = name;
        this.owner = owner;
        this.founded = founded;
        members.add(owner);
    }

    public String getName() { return name; }
    public String getKey() { return CivilizationManager.key(name); }
    public long getFounded() { return founded; }

    // ── Members ──────────────────────────────────────────────────────────────

    public UUID getOwner() { return owner; }
    void setOwner(UUID owner) { this.owner = owner; }
    /** Change members only through the manager, it keeps the lookup up to date. */
    public Set<UUID> getMembers() { return members; }
    public Set<UUID> getRequests() { return requests; }
    public boolean isOwner(Player player) { return player.getUniqueId().equals(owner); }
    public boolean isMember(Player player) { return members.contains(player.getUniqueId()); }

    public List<Player> getOnlineMembers() {
        return members.stream().map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
    }

    // ── Progress ─────────────────────────────────────────────────────────────

    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public int getXp() { return xp; }
    public void setXp(int xp) { this.xp = xp; }
    public double getTreasury() { return treasury; }
    public void setTreasury(double treasury) { this.treasury = treasury; }

    // ── Land ─────────────────────────────────────────────────────────────────

    public boolean isPlaced() { return placed; }
    public String getWorldName() { return world; }
    public int getRadius() { return radius; }
    public String getCoreToken() { return coreToken; }
    public void setCoreToken(String coreToken) { this.coreToken = coreToken; }

    /** Use {@link CivilizationManager#settle} and {@link CivilizationManager#unsettle} instead. */
    void setPlace(String world, int x, int y, int z, int radius) {
        this.placed = true;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.radius = radius;
    }

    void clearPlace() {
        placed = false;
    }

    /** The middle of the chest, or null while it is carried or its world is not loaded. */
    public Location getCore() {
        World loaded = placed ? Bukkit.getWorld(world) : null;
        return loaded == null ? null : new Location(loaded, x + 0.5, y + 0.5, z + 0.5);
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getZ() { return z; }

    public boolean isCore(Block block) {
        return placed && block.getX() == x && block.getY() == y && block.getZ() == z
                && block.getWorld().getName().equals(world);
    }

    public boolean contains(Location location) {
        return placed && location.getWorld().getName().equals(world)
                && Math.abs(location.getBlockX() - x) <= radius && Math.abs(location.getBlockZ() - z) <= radius;
    }

    // ── Defense ──────────────────────────────────────────────────────────────

    public List<Tower> getTowers() { return towers; }
    public Map<String, Integer> getStoredTowers() { return storedTowers; }
    public void storeTower(String type, int amount) { storedTowers.merge(type, amount, Integer::sum); }
    /** True if towers shoot at every stranger on the land, not only at enemies. */
    public boolean isGuarded() { return guarded; }
    public void setGuarded(boolean guarded) { this.guarded = guarded; }

    // ── War ──────────────────────────────────────────────────────────────────

    /** Key of the civilization it is at war with, or null. */
    public String getEnemy() { return enemy; }
    public boolean isAtWar() { return enemy != null; }
    public long getWarEnds() { return warEnds; }
    public long getWarPauseUntil() { return warPauseUntil; }
    public void setWarPauseUntil(long time) { this.warPauseUntil = time; }
    public Set<String> getPeaceOffers() { return peaceOffers; }

    public void setWar(String enemy, long ends) {
        this.enemy = enemy;
        this.warEnds = ends;
        peaceOffers.clear();
    }
}
