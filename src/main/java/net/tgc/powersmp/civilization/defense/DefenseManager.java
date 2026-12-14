package net.tgc.powersmp.civilization.defense;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.api.item.CustomItemRegistry;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationManager;
import net.tgc.powersmp.civilization.CivilizationSettings;
import net.tgc.powersmp.civilization.StandingModel;
import net.tgc.powersmp.civilization.core.CoreService;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Runs the towers. It starts from the online players and only touches civilizations close to
 * one of them. All others cost nothing, no matter how many exist.
 */
public class DefenseManager {
    private static final long TICKS = 10;
    private static final float SCALE = 2.5f;
    private static final double TOP = 4.4;
    private static final int HEIGHT = 4;
    private static final int SPACING = 4;

    record Placed(Civilization civ, Tower tower) {}

    private final Main plugin;
    private final CivilizationManager manager;
    private Map<Civilization, List<Player>> active = new HashMap<>();
    private final Map<UUID, Placed> byHitbox = new HashMap<>();
    /** Civilization key → player → until when they are a target. */
    private final Map<String, Map<UUID, Long>> hostile = new HashMap<>();
    /** The land a player is on, to greet them when it changes. */
    private final Map<UUID, Civilization> standingOn = new HashMap<>();

    public DefenseManager(Main plugin, CivilizationManager manager) {
        this.plugin = plugin;
        this.manager = manager;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, TICKS, TICKS);
    }

    private void tick() {
        Map<Civilization, List<Player>> now = new HashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            greet(player);
            for (Civilization civ : manager.near(player.getLocation())) {
                now.computeIfAbsent(civ, ignored -> new ArrayList<>()).add(player);
            }
        }
        for (Civilization civ : active.keySet()) {
            if (!now.containsKey(civ)) civ.getTowers().forEach(this::hide);
        }
        active = now;
        long time = System.currentTimeMillis();
        active.forEach((civ, players) -> run(civ, players, time));
    }

    /** Shows whose land a player enters. */
    private void greet(Player player) {
        Civilization land = manager.at(player.getLocation());
        Civilization before = land == null ? standingOn.remove(player.getUniqueId()) : standingOn.put(player.getUniqueId(), land);
        if (land == before) return;
        Civilization own = manager.of(player);
        String text;
        if (land == null) {
            text = "<gray>Leaving " + before.getName();
        } else if (land == own) {
            text = "<green>Welcome home to " + land.getName();
        } else if (own != null && land.getKey().equals(own.getEnemy())) {
            text = "<red>⚔ Enemy land: " + land.getName();
        } else {
            text = "<yellow>Entering " + land.getName() + (land.isGuarded() ? " <red>- guarded!" : "");
        }
        player.sendActionBar(MiniMessage.miniMessage().deserialize(text));
    }

    private void run(Civilization civ, List<Player> players, long time) {
        Location core = civ.getCore();
        if (core == null) return;
        // Puts the chest back if something like a rollback removed it.
        if (core.isChunkLoaded() && core.getBlock().getType() != CoreService.BLOCK) core.getBlock().setType(CoreService.BLOCK);
        if (civ.getTowers().isEmpty()) return;

        List<Player> enemies = players.stream().filter(player -> isEnemy(civ, player, time)).toList();
        for (Tower tower : civ.getTowers()) {
            TowerType type = TowerTypes.get(tower.type);
            if (type == null || !core.getWorld().isChunkLoaded(tower.x >> 4, tower.z >> 4)) continue;
            show(civ, tower, type, core.getWorld());
            if (tower.isBroken()) {
                if (time >= tower.repairedAt) repair(civ, tower, core.getWorld());
                else smoke(tower, core.getWorld());
            } else if (!enemies.isEmpty() && time >= tower.nextShot) {
                shoot(civ, tower, type, core.getWorld(), enemies, time);
            }
        }
    }

    private void shoot(Civilization civ, Tower tower, TowerType type, World world, List<Player> enemies, long time) {
        CivilizationSettings settings = manager.getSettings();
        Location top = floor(tower, world).add(0, TOP, 0);
        double range = settings.tower(type.id(), "range", 20);
        Player target = null;
        double nearest = range * range;
        for (Player enemy : enemies) {
            double distance = enemy.getLocation().distanceSquared(top);
            if (distance <= nearest && canSee(top, enemy)) {
                target = enemy;
                nearest = distance;
            }
        }
        if (target == null) return;
        tower.nextShot = time + (long) (Math.max(0.5, settings.tower(type.id(), "cooldown", 3)) * 1000);
        type.shoot(new TowerType.Shot(plugin, civ, top, target, enemies, settings.tower(type.id(), "damage", 3)));
    }

    private static boolean canSee(Location from, Player player) {
        Vector way = player.getEyeLocation().toVector().subtract(from.toVector());
        double distance = way.length();
        return distance < 0.1 || from.getWorld().rayTraceBlocks(from, way, distance, FluidCollisionMode.NEVER, true) == null;
    }

    // ── Who is an enemy ──────────────────────────────────────────────────────

    private boolean isEnemy(Civilization civ, Player player, long time) {
        if (civ.isMember(player) || !canBeHit(plugin, player)) return false;
        if (civ.isGuarded() && civ.contains(player.getLocation())) return true;
        Civilization own = manager.of(player);
        if (own != null && own.getKey().equals(civ.getEnemy())) return true;
        Long until = hostile.getOrDefault(civ.getKey(), Map.of()).get(player.getUniqueId());
        return until != null && until > time;
    }

    static boolean canBeHit(Main plugin, Player player) {
        return player.isOnline() && !player.isDead()
                && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)
                && !plugin.getAfkManager().checkPlayer(player);
    }

    /** Towers of this civilization shoot at the player for a while. */
    public void markHostile(Civilization civ, Player player) {
        Map<UUID, Long> players = hostile.computeIfAbsent(civ.getKey(), ignored -> new HashMap<>());
        players.values().removeIf(until -> until < System.currentTimeMillis());
        players.put(player.getUniqueId(), System.currentTimeMillis() + manager.getSettings().hostileMillis);
    }

    public void forget(Civilization civ) {
        hostile.remove(civ.getKey());
    }

    void forget(Player player) {
        standingOn.remove(player.getUniqueId());
    }

    // ── Placing and taking ───────────────────────────────────────────────────

    /** Returns the problem, or null if the tower was placed. The spot is the middle of a block's top. */
    String place(Civilization civ, TowerType type, Location spot, float yaw) {
        if (!civ.contains(spot)) return "Towers must stand on your own land.";
        int slots = manager.getSettings().towerSlotsAt(civ.getLevel());
        if (civ.getTowers().size() >= slots) return "Your level allows only " + slots + " towers.";
        for (Tower other : civ.getTowers()) {
            if (Math.max(Math.abs(other.x - spot.getBlockX()), Math.abs(other.z - spot.getBlockZ())) < SPACING) {
                return "This is too close to another tower.";
            }
        }
        if (Math.max(Math.abs(civ.getX() - spot.getBlockX()), Math.abs(civ.getZ() - spot.getBlockZ())) < SPACING) {
            return "Leave some room around the chest.";
        }
        Block base = spot.getBlock();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                for (int y = 0; y < HEIGHT; y++) {
                    if (!base.getRelative(x, y, z).isPassable()) return "A tower needs 3x3 blocks of free space, 4 blocks high.";
                }
            }
        }
        Tower tower = new Tower(type.id(), spot.getBlockX(), spot.getY(), spot.getBlockZ(), Math.round(yaw / 90f) * 90f);
        civ.getTowers().add(tower);
        manager.changed(civ);
        show(civ, tower, type, spot.getWorld());
        spot.getWorld().playSound(spot, Sound.BLOCK_ANVIL_LAND, 0.7f, 0.7f);
        spot.getWorld().spawnParticle(Particle.BLOCK, spot.clone().add(0, 0.3, 0), 60, 1.2, 0.2, 1.2,
                Material.STONE_BRICKS.createBlockData());
        return null;
    }

    void take(Placed placed, Player owner) {
        if (!placed.civ().getTowers().remove(placed.tower())) return;
        hide(placed.tower());
        manager.changed(placed.civ());
        give(placed.tower().type, owner);
        owner.playSound(owner.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1f, 0.7f);
    }

    public void give(String type, Player player) {
        var item = CustomItemRegistry.getInstance().createItemStack(TowerTypes.get(type).itemKey(plugin));
        player.getInventory().addItem(item).values().forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
    }

    /** Puts all standing towers into the storage. */
    public void storeAll(Civilization civ) {
        for (Tower tower : civ.getTowers()) {
            hide(tower);
            civ.storeTower(tower.type, 1);
        }
        civ.getTowers().clear();
        manager.changed(civ);
    }

    // ── Damage ───────────────────────────────────────────────────────────────

    /** One hit by an attacker. */
    void hit(Placed placed, Player attacker) {
        Tower tower = placed.tower();
        if (tower.isBroken()) return;
        markHostile(placed.civ(), attacker);
        World world = attacker.getWorld();
        Location middle = floor(tower, world).add(0, 1.5, 0);
        int health = Math.max(1, (int) manager.getSettings().tower(tower.type, "health", 15));
        tower.damage++;
        manager.changed(placed.civ());
        world.spawnParticle(Particle.BLOCK, middle, 15, 0.8, 0.8, 0.8, Material.STONE_BRICKS.createBlockData());

        if (tower.damage < health) {
            world.playSound(middle, Sound.BLOCK_STONE_HIT, 1f, 0.6f);
            attacker.sendActionBar(MiniMessage.miniMessage().deserialize("<red>" + (health - tower.damage) + "<gray>/" + health));
            return;
        }
        tower.repairedAt = System.currentTimeMillis() + manager.getSettings().repairMillis;
        tower.model.setHeight(0.35f);
        world.playSound(middle, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.8f);
        world.spawnParticle(Particle.EXPLOSION, middle, 3, 0.8, 0.8, 0.8);
        CivilizationManager.tellAll(placed.civ(), "<red>" + attacker.getName() + " broke one of your towers! <gray>It will repair itself.");
    }

    private void repair(Civilization civ, Tower tower, World world) {
        tower.damage = 0;
        tower.repairedAt = 0;
        tower.model.setHeight(1);
        manager.changed(civ);
        world.playSound(floor(tower, world), Sound.BLOCK_ANVIL_USE, 0.7f, 0.8f);
    }

    private static void smoke(Tower tower, World world) {
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, floor(tower, world).add(0, 1.4, 0), 1, 0.6, 0.1, 0.6, 0.01);
    }

    // ── Models ───────────────────────────────────────────────────────────────

    private void show(Civilization civ, Tower tower, TowerType type, World world) {
        if (tower.model != null && tower.model.isValid()) return;
        hide(tower);
        Location floor = floor(tower, world);
        floor.setYaw(tower.yaw);
        tower.model = new StandingModel(floor, CustomItemRegistry.getInstance().createItemStack(type.itemKey(plugin)), SCALE, 2.6f, 4.2f);
        if (tower.isBroken()) tower.model.setHeight(0.35f);
        byHitbox.put(tower.model.hitbox().getUniqueId(), new Placed(civ, tower));
    }

    private void hide(Tower tower) {
        if (tower.model == null) return;
        byHitbox.remove(tower.model.hitbox().getUniqueId());
        tower.model.remove();
        tower.model = null;
    }

    private static Location floor(Tower tower, World world) {
        return new Location(world, tower.x + 0.5, tower.y, tower.z + 0.5);
    }

    Placed towerAt(Entity hitbox) {
        return byHitbox.get(hitbox.getUniqueId());
    }

    public void shutdown() {
        Set<Placed> standing = new HashSet<>(byHitbox.values());
        standing.forEach(placed -> hide(placed.tower()));
    }
}
