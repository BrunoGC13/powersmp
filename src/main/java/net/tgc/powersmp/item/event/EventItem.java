package net.tgc.powersmp.item.event;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.api.ability.Ability;
import net.tgc.powersmp.api.ability.AbilityLoreHelper;
import net.tgc.powersmp.api.item.CustomItem;
import net.tgc.powersmp.other.FontIcon;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/** Shared look of items that come from world events. Uses vanilla models, so no resource pack change is needed. */
@SuppressWarnings("UnstableApiUsage")
abstract class EventItem extends CustomItem {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final Material material;
    private final String vanillaModel;
    private final String name;
    private final List<String> description;
    private final FontIcon rarity;

    EventItem(Plugin plugin, String id, List<Ability> abilities, Material material, String vanillaModel,
              String name, List<String> description, FontIcon rarity) {
        super(new NamespacedKey(plugin, id), abilities);
        this.material = material;
        this.vanillaModel = vanillaModel;
        this.name = name;
        this.description = description;
        this.rarity = rarity;
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(MM.deserialize("<!i><bold>" + name));
        meta.setEnchantmentGlintOverride(true);

        List<Component> lore = new ArrayList<>();
        description.forEach(line -> lore.add(MM.deserialize("<!i><gray>" + line)));
        for (Ability ability : getAbilities()) {
            lore.add(Component.empty());
            lore.addAll(AbilityLoreHelper.build(ability));
        }
        lore.add(Component.empty());
        lore.add(MM.deserialize("<!i><white>" + rarity.get()));
        meta.lore(lore);
        stack.setItemMeta(meta);

        stack.setData(DataComponentTypes.ITEM_MODEL, Key.key(vanillaModel));
        if (!getAbilities().isEmpty()) stack.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        return stack;
    }
}
