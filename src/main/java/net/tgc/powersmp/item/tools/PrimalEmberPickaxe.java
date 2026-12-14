package net.tgc.powersmp.item.tools;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.api.item.CustomItem;
import net.tgc.powersmp.item.growth.GearGrowth;
import net.tgc.powersmp.item.growth.GrowingItem;
import net.tgc.powersmp.other.FontIcon;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("UnstableApiUsage")
public class PrimalEmberPickaxe extends CustomItem implements GrowingItem {
    private static final int UNBREAKING = 2;
    private static final int FORTUNE = 3;

    private final Main plugin;
    MiniMessage mm = MiniMessage.miniMessage();

    public PrimalEmberPickaxe(Main plugin) {
        super(new NamespacedKey(plugin, "primal_ember_pickaxe"), List.of());
        this.plugin = plugin;
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = new ItemStack(Material.DIAMOND_PICKAXE);

        stack.addEnchantment(Enchantment.EFFICIENCY, 5);
        stack.addEnchantment(Enchantment.UNBREAKING, UNBREAKING);
        stack.addEnchantment(Enchantment.FORTUNE, FORTUNE);

        ItemMeta meta = stack.getItemMeta();
        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty());
        lore.add(Component.text(FontIcon.RARE.get(), NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false));

        meta.lore(lore);

        stack.setItemMeta(meta);

        stack.setData(
                DataComponentTypes.ITEM_NAME,
                mm.deserialize("<black><bold>Primal Ember Pickaxe")
        );

        return plugin.getGearGrowth().prepare(stack, this);
    }

    @Override public String growthId() { return "primal_ember_pickaxe"; }
    @Override public String growthName() { return "<#ff9310>Primal Ember Pickaxe"; }

    @Override
    public void applyLevel(ItemStack stack, ItemMeta meta, int level) {
        GearGrowth.setAttribute(stack, meta, Attribute.MINING_EFFICIENCY, plugin.getGearGrowth().bonus(this, "speed", 1.25, level));
        raise(meta, Enchantment.UNBREAKING, UNBREAKING + plugin.getGearGrowth().reached(this, "unbreaking-levels", level));
        raise(meta, Enchantment.FORTUNE, FORTUNE + plugin.getGearGrowth().reached(this, "fortune-levels", level));
    }

    /** Never lowers an enchantment, because players can improve the pickaxe on an anvil too. */
    private static void raise(ItemMeta meta, Enchantment enchantment, int level) {
        // Silk Touch and Fortune exclude each other.
        if (enchantment.equals(Enchantment.FORTUNE) && meta.hasEnchant(Enchantment.SILK_TOUCH)) return;
        if (meta.getEnchantLevel(enchantment) < level) meta.addEnchant(enchantment, level, true);
    }

    @Override
    public List<String> bonuses(int level) {
        List<String> lines = new ArrayList<>();
        if (level > 1) {
            lines.add("<white>+" + GearGrowth.number(plugin.getGearGrowth().bonus(this, "speed", 1.25, level)) + " <gray>mining speed");
        }
        int unbreaking = plugin.getGearGrowth().reached(this, "unbreaking-levels", level);
        int fortune = plugin.getGearGrowth().reached(this, "fortune-levels", level);
        if (unbreaking > 0) lines.add("<white>+" + unbreaking + " <gray>Unbreaking");
        if (fortune > 0) lines.add("<white>+" + fortune + " <gray>Fortune");
        return lines;
    }
}
