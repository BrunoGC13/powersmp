package net.tgc.powersmp.civilization.core;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.civilization.Civilization;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/**
 * The chest of a civilization while its owner carries it. The item only holds a key to the
 * civilization, all progress stays in the manager, so losing the item never loses progress.
 */
final class CoreItem {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final NamespacedKey NAME = new NamespacedKey("powersmp", "civ_core_name");
    private static final NamespacedKey TOKEN = new NamespacedKey("powersmp", "civ_core_token");

    private CoreItem() {}

    static ItemStack create(Civilization civ) {
        ItemStack stack = new ItemStack(Material.ENDER_CHEST);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(MM.deserialize("<!i><gradient:#fff0a0:#f0b52c><bold>Heart of " + civ.getName()));
        meta.lore(List.of(
                MM.deserialize("<!i><gray>Holds all progress of your civilization."),
                MM.deserialize("<!i><yellow>Place it <gray>where your new land should be.")));
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        meta.getPersistentDataContainer().set(NAME, PersistentDataType.STRING, civ.getKey());
        meta.getPersistentDataContainer().set(TOKEN, PersistentDataType.STRING, civ.getCoreToken());
        stack.setItemMeta(meta);
        return stack;
    }

    /** The key of the civilization, or null if it is an ordinary item. */
    static String civilization(ItemStack stack) {
        return stack == null ? null : stack.getPersistentDataContainer().get(NAME, PersistentDataType.STRING);
    }

    static boolean isCurrent(ItemStack stack, Civilization civ) {
        String token = stack.getPersistentDataContainer().get(TOKEN, PersistentDataType.STRING);
        return token != null && !token.isEmpty() && token.equals(civ.getCoreToken());
    }
}
