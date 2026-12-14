package net.tgc.powersmp.civilization.core;

import net.tgc.powersmp.Main;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationClaims;
import net.tgc.powersmp.civilization.CivilizationManager;
import net.tgc.powersmp.civilization.CivilizationSettings;
import net.tgc.powersmp.civilization.defense.DefenseManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * The chest in the middle of a civilization. It is an ender chest, because those never
 * connect to a neighbour, cannot be pushed and work without an inventory of their own.
 */
public class CoreService {
    public static final Material BLOCK = Material.ENDER_CHEST;

    private final Main plugin;
    private final CivilizationManager manager;
    private final DefenseManager defense;

    public CoreService(Main plugin, CivilizationManager manager, DefenseManager defense) {
        this.plugin = plugin;
        this.manager = manager;
        this.defense = defense;
    }

    /** A free block next to the player, the one they look at first. */
    public Block findSpot(Player player) {
        Block feet = player.getLocation().getBlock();
        BlockFace facing = player.getFacing();
        for (BlockFace face : new BlockFace[]{facing, BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}) {
            Block block = feet.getRelative(face);
            if (block.isReplaceable() && !block.isLiquid() && block.getRelative(BlockFace.DOWN).isSolid()) return block;
        }
        return null;
    }

    /** Why a civilization cannot stand here, or null if it can. */
    public String placeProblem(Block block) {
        CivilizationSettings settings = manager.getSettings();
        if (!settings.worlds.contains(block.getWorld().getName())) return "Civilizations cannot stand in this world.";
        Location spawn = block.getWorld().getSpawnLocation();
        double distance = Math.hypot(block.getX() - spawn.getX(), block.getZ() - spawn.getZ());
        if (distance < settings.distanceFromSpawn) {
            return "Go at least " + settings.distanceFromSpawn + " blocks away from spawn.";
        }
        return null;
    }

    public static String explain(CivilizationClaims.Result result) {
        return switch (result) {
            case OK -> null;
            case OVERLAP -> "This is too close to other protected land.";
            case UNAVAILABLE -> "Land cannot be protected in this world.";
        };
    }

    public void showChest(Block block) {
        block.setType(BLOCK);
        Location middle = block.getLocation().add(0.5, 0.6, 0.5);
        block.getWorld().playSound(middle, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.2f);
        block.getWorld().spawnParticle(Particle.END_ROD, middle, 30, 0.3, 0.4, 0.3, 0.06);
    }

    /** Turns the chest into an item. Towers go into the storage and the land becomes free. */
    void pickUp(Civilization civ, Player owner) {
        Location spot = civ.getCore();
        defense.storeAll(civ);
        manager.unsettle(civ);
        spot.getBlock().setType(Material.AIR);
        spot.getWorld().playSound(spot, Sound.BLOCK_BEACON_DEACTIVATE, 1f, 1.2f);
        spot.getWorld().spawnParticle(Particle.REVERSE_PORTAL, spot, 40, 0.3, 0.3, 0.3, 0.08);
        giveItem(civ, owner);
        CivilizationManager.tellAll(civ, owner.getName()
                + " picked up the chest. The land is <red>unprotected <white>until it is placed again.");
    }

    /** Hands out the chest item. Every earlier copy stops working. */
    public void giveItem(Civilization civ, Player owner) {
        civ.setCoreToken(UUID.randomUUID().toString());
        manager.changed(civ);
        ItemStack item = CoreItem.create(civ);
        owner.getInventory().addItem(item).values().forEach(left -> owner.getWorld().dropItem(owner.getLocation(), left));
    }

    /** Settles where the owner has just placed the chest. Returns the problem, or null if it worked. */
    String place(Civilization civ, Block block, Player owner) {
        String problem = placeProblem(block);
        if (problem != null) return problem;
        CivilizationClaims.Result result = manager.settle(civ, block);
        if (result != CivilizationClaims.Result.OK) return explain(result);

        civ.setCoreToken("");
        plugin.getMoments().civilizationSettled(owner);
        CivilizationManager.tellAll(civ, "The chest has a new home at <yellow>" + block.getX() + " " + block.getY() + " "
                + block.getZ() + "<white>." + (civ.getStoredTowers().isEmpty() ? "" : " <gray>Your towers are in /civ towers."));
        return null;
    }
}
