package net.tgc.powersmp.item.growth;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/**
 * A custom item that gets stronger while it is used. Implement this on a CustomItem, call
 * {@link GearGrowth#prepare} at the end of buildItem and give it XP with {@link GearGrowth#use}.
 */
public interface GrowingItem {
    /** Name of its section in nether_gear.yml. */
    String growthId();

    /** Name for messages, in MiniMessage. */
    String growthName();

    /** Writes attributes and enchantments of this level. Called again for every level. */
    default void applyLevel(ItemStack stack, ItemMeta meta, int level) {}

    /** What the item has gained so far, one line each. Empty at level 1. */
    List<String> bonuses(int level);
}
