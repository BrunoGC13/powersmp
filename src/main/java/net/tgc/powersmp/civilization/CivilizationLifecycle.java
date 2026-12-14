package net.tgc.powersmp.civilization;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.api.item.CustomItemRegistry;
import net.tgc.powersmp.civilization.CivilizationClaims.Result;
import net.tgc.powersmp.civilization.core.CoreService;
import net.tgc.powersmp.civilization.defense.DefenseManager;
import net.tgc.powersmp.civilization.defense.TowerTypes;
import net.tgc.powersmp.civilization.war.WarManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/** The beginning and the end of a civilization. */
public class CivilizationLifecycle {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{3,20}");

    private final Main plugin;
    private final CivilizationManager manager;
    private final CoreService core;
    private final DefenseManager defense;
    private final WarManager wars;

    CivilizationLifecycle(Main plugin, CivilizationManager manager, CoreService core, DefenseManager defense, WarManager wars) {
        this.plugin = plugin;
        this.manager = manager;
        this.core = core;
        this.defense = defense;
        this.wars = wars;
    }

    /** Founds a civilization in front of the player. Returns the problem, or null if it worked. */
    public String found(Player founder, String name) {
        if (!NAME.matcher(name).matches()) return "A name has 3 to 20 letters, numbers, - or _.";
        if (manager.isNameTaken(name)) return "This name is already taken.";
        if (manager.of(founder) != null) return "You are already in a civilization.";

        int cost = manager.getSettings().foundingCost;
        if (!plugin.getCoinsEconomy().has(founder, cost)) return "You need " + cost + " coins to found a civilization.";

        Block block = core.findSpot(founder);
        if (block == null) return "There is no room for the chest here. Stand on open, flat ground.";
        String problem = core.placeProblem(block);
        if (problem != null) return problem;

        Civilization civ = new Civilization(name, founder.getUniqueId(), System.currentTimeMillis());
        Result result = manager.settle(civ, block);
        if (result != Result.OK) return CoreService.explain(result);
        // Coins are only taken once nothing else can go wrong.
        if (!plugin.getCoinsEconomy().withdrawPlayer(founder, cost).transactionSuccess()) {
            manager.unsettle(civ);
            return "The payment failed.";
        }
        manager.add(civ);
        core.showChest(block);
        plugin.getMoments().civilizationFounded(founder);
        Bukkit.broadcast(MM.deserialize(
                "<gray>[<yellow>Civilization<gray>] <green>" + founder.getName() + " <white>founded <yellow>" + civ.getName() + "<white>!"));
        return null;
    }

    /** Ends a civilization in peace. Its owner keeps the towers and the treasury. */
    public void disband(Civilization civ) {
        CivilizationManager.tellAll(civ, "<yellow>" + civ.getName() + " <white>was disbanded.");
        Location spot = civ.getCore();
        Loot loot = end(civ);
        giveToPlayer(civ.getOwner(), loot, spot);
    }

    /** The chest was destroyed. The attacker's civilization gets everything, or the attacker alone. */
    public void fall(Civilization civ, UUID attacker) {
        Location spot = civ.getCore();
        List<Player> losers = civ.getOnlineMembers();
        Loot loot = end(civ);

        Civilization winner = manager.of(attacker);
        String winnerName;
        if (winner != null) {
            winnerName = winner.getName();
            loot.towers().forEach(winner::storeTower);
            winner.setTreasury(winner.getTreasury() + loot.coins());
            manager.changed(winner);
            winner.getOnlineMembers().forEach(plugin.getMoments()::civilizationConquered);
            CivilizationManager.tellAll(winner, "You conquered <yellow>" + civ.getName() + "<white>! <yellow>"
                    + (long) loot.coins() + " coins <white>went into your treasury and <yellow>" + loot.amount()
                    + " towers <white>into your storage <gray>(/civ towers)<white>.");
        } else {
            winnerName = nameOf(attacker);
            giveToPlayer(attacker, loot, spot);
            Player player = Bukkit.getPlayer(attacker);
            if (player != null) {
                plugin.getMoments().civilizationConquered(player);
                CivilizationManager.tell(player, "You conquered <yellow>" + civ.getName() + "<white> and took <yellow>"
                        + (long) loot.coins() + " coins <white>and <yellow>" + loot.amount() + " towers<white>.");
            }
        }
        losers.forEach(loser -> plugin.getMoments().civilizationFallen(loser, civ.getName()));
        Bukkit.broadcast(MM.deserialize(
                "<gray>[<yellow>Civilization<gray>] <red>" + civ.getName() + " has fallen! <white>Conquered by <yellow>" + winnerName + "<white>."));
    }

    private record Loot(double coins, Map<String, Integer> towers) {
        int amount() {
            return towers.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    private Loot end(Civilization civ) {
        wars.endWarOf(civ, null);
        Location spot = civ.getCore();
        defense.storeAll(civ);
        defense.forget(civ);
        Loot loot = new Loot(civ.getTreasury(), Map.copyOf(civ.getStoredTowers()));
        manager.remove(civ);
        if (spot != null) spot.getBlock().setType(Material.AIR);
        return loot;
    }

    /** Towers become items. If the player is offline or has no room, they lie on the ground. */
    private void giveToPlayer(UUID id, Loot loot, Location spot) {
        OfflinePlayer offline = Bukkit.getOfflinePlayer(id);
        if (loot.coins() > 0) plugin.getCoinsEconomy().depositPlayer(offline, loot.coins());
        Player player = offline.getPlayer();
        Location ground = spot != null ? spot : player != null ? player.getLocation() : null;
        loot.towers().forEach((type, amount) -> {
            for (int i = 0; i < amount && TowerTypes.get(type) != null; i++) {
                ItemStack item = CustomItemRegistry.getInstance().createItemStack(TowerTypes.get(type).itemKey(plugin));
                if (player != null) {
                    player.getInventory().addItem(item).values().forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
                } else if (ground != null) {
                    ground.getWorld().dropItem(ground, item);
                }
            }
        });
    }

    public static String nameOf(UUID id) {
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name == null ? "Unknown" : name;
    }
}
