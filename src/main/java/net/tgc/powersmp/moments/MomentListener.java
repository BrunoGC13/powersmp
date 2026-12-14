package net.tgc.powersmp.moments;

import net.tgc.powersmp.Main;
import net.tgc.powersmp.api.item.CustomItem;
import net.tgc.powersmp.api.item.CustomItemRegistry;
import net.tgc.powersmp.item.armor.ArmorSet;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.Set;

/** Moments that come straight from the game instead of one of our own systems. */
public class MomentListener implements Listener {
    private static final Set<Material> VALUABLE = Set.of(Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE,
            Material.EMERALD_ORE, Material.DEEPSLATE_EMERALD_ORE, Material.ANCIENT_DEBRIS);

    private final Main plugin;

    public MomentListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (VALUABLE.contains(event.getBlock().getType())) {
            plugin.getMoments().glint(event.getPlayer(), event.getBlock().getLocation().toCenterLocation());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(InventoryClickEvent event) {
        // Swords with gems have no real recipe, so there is no CraftItemEvent for them.
        if (event.getSlotType() != InventoryType.SlotType.RESULT
                || !(event.getInventory() instanceof CraftingInventory crafting)) return;
        if (!(event.getWhoClicked() instanceof Player player) || event.getAction() == InventoryAction.NOTHING) return;
        if (event.isShiftClick() && player.getInventory().firstEmpty() == -1) return;

        ItemStack result = event.getCurrentItem();
        if (result == null || result.isEmpty()) return;
        if (usesGem(crafting.getMatrix(), result)) {
            plugin.getMoments().gemApplied(player);
        } else if (ArmorSet.of(result) == null) { // those have their own ceremony
            plugin.getMoments().crafted(player, result);
        }
    }

    /** True if an item with abilities passes them on to a sword. */
    private static boolean usesGem(ItemStack[] matrix, ItemStack result) {
        CustomItemRegistry registry = CustomItemRegistry.getInstance();
        if (!result.getType().name().endsWith("_SWORD") || registry.getAbilityIds(result).isEmpty()) return false;

        boolean gem = false;
        boolean sword = false;
        for (ItemStack item : matrix) {
            if (item == null || item.isEmpty()) continue;
            Optional<CustomItem> custom = registry.fromItemStack(item);
            if (custom.isPresent() && !custom.get().getAbilities().isEmpty()) {
                gem = true;
            } else if (item.getType() == result.getType()) {
                sword = true;
            }
        }
        return gem && sword;
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        if (event.getPlayer().getWorld().getName().equals(plugin.getConfig().getString("worlds.nether"))) {
            plugin.getMoments().enteredNether(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getMoments().forget(event.getPlayer());
    }
}
