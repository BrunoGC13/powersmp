package net.tgc.powersmp.civilization;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.api.item.CustomItem;
import net.tgc.powersmp.api.item.CustomItemRegistry;
import net.tgc.powersmp.other.FontIcon;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/** Shared look of siege cannons and towers. The models are in the resource pack under civ/. */
@SuppressWarnings("UnstableApiUsage")
public abstract class CivilizationItem extends CustomItem {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final String model;
    private final String name;
    private final List<String> description;

    protected CivilizationItem(Plugin plugin, String id, String name, List<String> description) {
        super(new NamespacedKey(plugin, id), List.of());
        this.model = id;
        this.name = name;
        this.description = description;
    }

    @Override
    public ItemStack buildItem() {
        // An item without a use of its own.
        ItemStack stack = new ItemStack(Material.POPPED_CHORUS_FRUIT);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(MM.deserialize("<!i><bold>" + name));
        List<Component> lore = new ArrayList<>();
        description.forEach(line -> lore.add(MM.deserialize("<!i><gray>" + line)));
        lore.add(Component.empty());
        lore.add(MM.deserialize("<!i><white>" + FontIcon.EPIC.get()));
        meta.lore(lore);
        stack.setItemMeta(meta);
        stack.setData(DataComponentTypes.ITEM_MODEL, Key.key("powersmp", "civ/" + model));
        stack.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        return stack;
    }

    /** The custom item behind a stack if it is of this kind, or null. */
    public static <T extends CivilizationItem> T from(ItemStack stack, Class<T> kind) {
        return stack == null ? null : CustomItemRegistry.getInstance().fromItemStack(stack)
                .filter(kind::isInstance).map(kind::cast).orElse(null);
    }
}
