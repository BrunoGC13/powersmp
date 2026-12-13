package net.tgc.powersmp.item.armor;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Color;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Armor sets that reward wearing all four pieces. Add a constant here to give a new set a bonus. */
@SuppressWarnings("UnstableApiUsage")
public enum ArmorSet {
    KINETIC("Kinetic", "<green>", Color.fromRGB(0x55FF7A), "+10% movement speed",
            new Bonus(Attribute.MOVEMENT_SPEED, 0.10, AttributeModifier.Operation.ADD_SCALAR)),
    ENFORCED_DIAMOND("Enforced Diamond", "<gold>", Color.fromRGB(0xFFC83D), "+30% knockback resistance, +2 armor toughness",
            new Bonus(Attribute.KNOCKBACK_RESISTANCE, 0.3, AttributeModifier.Operation.ADD_NUMBER),
            new Bonus(Attribute.ARMOR_TOUGHNESS, 2, AttributeModifier.Operation.ADD_NUMBER));

    private record Bonus(Attribute attribute, double amount, AttributeModifier.Operation operation) {}

    public static final List<String> PIECES = List.of("Helmet", "Chestplate", "Leggings", "Boots");

    private final String displayName;
    private final String colorTag;
    private final Color color;
    private final String bonusText;
    private final List<Bonus> bonuses;

    ArmorSet(String displayName, String colorTag, Color color, String bonusText, Bonus... bonuses) {
        this.displayName = displayName;
        this.colorTag = colorTag;
        this.color = color;
        this.bonusText = bonusText;
        this.bonuses = List.of(bonuses);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String displayName() {
        return displayName;
    }

    public String colorTag() {
        return colorTag;
    }

    public Color color() {
        return color;
    }

    public String bonusText() {
        return bonusText;
    }

    /**
     * Returns the piece name ("Helmet", ...) if the item belongs to this set, otherwise null.
     * The item name is used because existing armor has no other marker. Players cannot
     * change it: an anvil only sets the separate custom name.
     */
    public String pieceOf(ItemStack item) {
        if (item == null || item.isEmpty()) return null;
        Component name = item.getData(DataComponentTypes.ITEM_NAME);
        if (name == null) return null;

        String plain = PlainTextComponentSerializer.plainText().serialize(name);
        return PIECES.stream().filter(piece -> plain.equals(displayName + " " + piece)).findFirst().orElse(null);
    }

    public static ArmorSet of(ItemStack item) {
        return Arrays.stream(values()).filter(set -> set.pieceOf(item) != null).findFirst().orElse(null);
    }

    /** The set a player wears completely, or null. */
    public static ArmorSet wornBy(Player player) {
        PlayerInventory inventory = player.getInventory();
        ArmorSet set = of(inventory.getHelmet());
        if (set == null
                || set.pieceOf(inventory.getChestplate()) == null
                || set.pieceOf(inventory.getLeggings()) == null
                || set.pieceOf(inventory.getBoots()) == null) {
            return null;
        }
        return set;
    }

    public void applyBonus(Player player) {
        removeBonus(player);
        for (Bonus bonus : bonuses) {
            AttributeInstance attribute = player.getAttribute(bonus.attribute());
            if (attribute != null) {
                attribute.addTransientModifier(new AttributeModifier(key(), bonus.amount(), bonus.operation()));
            }
        }
    }

    public void removeBonus(Player player) {
        for (Bonus bonus : bonuses) {
            AttributeInstance attribute = player.getAttribute(bonus.attribute());
            if (attribute != null) attribute.removeModifier(key());
        }
    }

    private NamespacedKey key() {
        return new NamespacedKey("powersmp", "set_bonus_" + id());
    }
}
