package net.tgc.powersmp.trophy;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.api.item.CustomItem;
import net.tgc.powersmp.api.item.CustomItemRegistry;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The item form of a trophy. Its model comes from the server resource pack. */
@SuppressWarnings("UnstableApiUsage")
public class TrophyItem extends CustomItem {
    static final String ID_PREFIX = "trophy_";
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
    private static final NamespacedKey EARNED_BY = new NamespacedKey("powersmp", "trophy_earned_by");

    private final Trophy trophy;

    TrophyItem(Plugin plugin, Trophy trophy) {
        super(new NamespacedKey(plugin, ID_PREFIX + trophy.id()), List.of());
        this.trophy = trophy;
    }

    public Trophy trophy() {
        return trophy;
    }

    @Override
    public ItemStack buildItem() {
        // An item without a use of its own.
        ItemStack stack = new ItemStack(Material.POPPED_CHORUS_FRUIT);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(MM.deserialize("<!i><bold>" + trophy.name()));
        meta.lore(List.of(
                MM.deserialize("<!i><gray><i>" + trophy.text()),
                Component.empty(),
                MM.deserialize("<!i><yellow>Right-click <gray>a floor to display it"),
                Component.empty(),
                MM.deserialize("<!i><white>" + trophy.rarity().get())));
        stack.setItemMeta(meta);
        stack.setData(DataComponentTypes.ITEM_MODEL, Key.key("powersmp", "trophy/" + trophy.id()));
        stack.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        return stack;
    }

    /** A copy with the name of the player who earned it. */
    ItemStack engraved(Player player) {
        ItemStack stack = CustomItemRegistry.getInstance().createItemStack(getKey());
        ItemMeta meta = stack.getItemMeta();
        List<Component> lore = new ArrayList<>(meta.lore());
        lore.add(1, MM.deserialize("<!i><gray>Earned by <white>" + player.getName()
                + "<gray> on " + LocalDate.now().format(DATE)));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(EARNED_BY, PersistentDataType.STRING, player.getName());
        stack.setItemMeta(meta);
        return stack;
    }

    static String earnedBy(ItemStack stack) {
        return stack.getPersistentDataContainer().get(EARNED_BY, PersistentDataType.STRING);
    }
}
