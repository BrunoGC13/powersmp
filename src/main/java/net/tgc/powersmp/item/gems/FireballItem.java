package net.tgc.powersmp.item.gems;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.ability.FireballAbility;
import net.tgc.powersmp.api.ability.AbilityLoreHelper;
import net.tgc.powersmp.api.item.CustomItem;
import net.tgc.powersmp.item.growth.GearGrowth;
import net.tgc.powersmp.item.growth.GrowingItem;
import net.tgc.powersmp.other.FontIcon;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class FireballItem extends CustomItem implements GrowingItem {
    public FireballItem(Main plugin) {
        super(new NamespacedKey(plugin, "fire_sword"), List.of(new FireballAbility()));
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = new ItemStack(Material.FIRE_CHARGE);
        ItemMeta meta = stack.getItemMeta();

        meta.displayName(Component.text("Fire Sword", NamedTextColor.RED)
                .decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.BOLD, true));

        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("A burning charge of infernal energy.", NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.empty());

        for (var ability : getAbilities()) {
            lore.addAll(AbilityLoreHelper.build(ability));
            lore.add(Component.empty());
        }

        lore.add(Component.text(FontIcon.UNCOMMON.get(), NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false));

        meta.lore(lore);
        meta.setMaxStackSize(1); // every one has its own level
        stack.setItemMeta(meta);
        return Main.getInstance().getGearGrowth().prepare(stack, this);
    }

    @Override public String growthId() { return "fire_sword"; }
    @Override public String growthName() { return "<red>Fire Sword"; }

    @Override
    public List<String> bonuses(int level) {
        if (level <= 1) return List.of();
        return List.of("Fireball: <white>+" + GearGrowth.number(damage(level)) + " <gray>damage, <white>-" + GearGrowth.number(power(level))
                + " <gray>power, <white>-" + GearGrowth.number(cooldown(level)) + "s <gray>cooldown");
    }

    public double damage(int level) {
        return Main.getInstance().getGearGrowth().bonus(this, "damage", 0.5, level);
    }

    /** Less power per shot. */
    public double power(int level) {
        return Main.getInstance().getGearGrowth().bonus(this, "power", 1, level);
    }

    /** Seconds less. */
    public double cooldown(int level) {
        return Main.getInstance().getGearGrowth().bonus(this, "cooldown", 0.1, level);
    }
}
