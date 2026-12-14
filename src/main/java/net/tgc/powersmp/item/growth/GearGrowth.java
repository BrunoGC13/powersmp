package net.tgc.powersmp.item.growth;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.api.item.CustomItemRegistry;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Levels of items that grow with use. Level and XP are stored on the item itself, so they stay
 * with it when it is traded, stored or repaired.
 */
public class GearGrowth {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final NamespacedKey LEVEL = new NamespacedKey("powersmp", "gear_level");
    private static final NamespacedKey XP = new NamespacedKey("powersmp", "gear_xp");
    /** How many lore lines belong to the growth section. */
    private static final NamespacedKey LINES = new NamespacedKey("powersmp", "gear_lines");
    private static final NamespacedKey BONUS = new NamespacedKey("powersmp", "gear_bonus");
    private static final String HEADER = "⬆ Ember Level";
    private static final int BAR = 10;

    private final Main plugin;
    private final YamlConfiguration config;
    private final int maxLevel;

    public GearGrowth(Main plugin) {
        this.plugin = plugin;
        File file = new File(plugin.getDataFolder(), "nether_gear.yml");
        if (!file.exists()) plugin.saveResource("nether_gear.yml", false);
        config = YamlConfiguration.loadConfiguration(file);
        maxLevel = Math.max(1, config.getInt("max-level", 10));
    }

    // ── Values ───────────────────────────────────────────────────────────────

    /** A single value from nether_gear.yml. */
    public double value(GrowingItem item, String name, double fallback) {
        return config.getDouble(item.growthId() + "." + name, fallback);
    }

    /** A bonus that rises with every level above 1. */
    public double bonus(GrowingItem item, String name, double perLevel, int level) {
        return value(item, name, perLevel) * (level - 1);
    }

    /** How many of the listed levels have been reached. */
    public int reached(GrowingItem item, String name, int level) {
        return (int) config.getIntegerList(item.growthId() + "." + name).stream().filter(step -> step <= level).count();
    }

    private int needed(GrowingItem item, int level) {
        return Math.max(1, (int) value(item, "xp", 50) * level);
    }

    /** 1 for new and for ordinary items. */
    public int level(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 1;
        int level = stack.getPersistentDataContainer().getOrDefault(LEVEL, PersistentDataType.INTEGER, 1);
        return Math.clamp(level, 1, maxLevel);
    }

    /** The growing item behind a stack, or null. */
    public static GrowingItem of(ItemStack stack) {
        return CustomItemRegistry.getInstance().fromItemStack(stack).orElse(null) instanceof GrowingItem item ? item : null;
    }

    // ── Growing ──────────────────────────────────────────────────────────────

    /**
     * Gives XP to an item. The stack must be the real one from the inventory, not a copy.
     * Stacks of several items do not grow, otherwise one use would train all of them.
     */
    public void use(Player player, ItemStack stack, int amount) {
        GrowingItem item = of(stack);
        if (item == null || amount <= 0 || stack.getAmount() != 1 || player.getGameMode() == GameMode.CREATIVE) return;

        int before = level(stack);
        if (before >= maxLevel) return;
        int level = before;
        int oldXp = stack.getPersistentDataContainer().getOrDefault(XP, PersistentDataType.INTEGER, 0);
        int xp = oldXp + amount;
        while (level < maxLevel && xp >= needed(item, level)) {
            xp -= needed(item, level);
            level++;
        }
        if (level == maxLevel) xp = 0;

        int newLevel = level;
        int newXp = xp;
        stack.editPersistentDataContainer(data -> {
            data.set(LEVEL, PersistentDataType.INTEGER, newLevel);
            data.set(XP, PersistentDataType.INTEGER, newXp);
        });
        if (level > before) {
            refresh(stack, item);
            announce(player, item, level);
        } else if (filled(item, level, xp) > filled(item, level, oldXp)) {
            // The text only changes when the bar moves, not with every use.
            refresh(stack, item);
            player.sendActionBar(MM.deserialize(item.growthName() + " <gray>Lv. " + level + " " + bar(item, level, xp)));
        }
    }

    private void announce(Player player, GrowingItem item, int level) {
        plugin.getMoments().gearLevelUp(player, item.growthName(), level);
        player.sendMessage(MM.deserialize("<#ff9310>⬆ " + item.growthName() + " <gray>is now level <white>" + level
                + (level >= maxLevel ? " <gold>(highest level)" : "")));
        item.bonuses(level).forEach(line -> player.sendMessage(MM.deserialize("  <gray>" + line)));
    }

    // ── Writing the item ─────────────────────────────────────────────────────

    /** Adds the level section to a new item. */
    public ItemStack prepare(ItemStack stack, GrowingItem item) {
        refresh(stack, item);
        return stack;
    }

    /** Brings attributes, enchantments and text in line with the stored level. */
    public void refresh(ItemStack stack, GrowingItem item) {
        int level = level(stack);
        int xp = stack.getPersistentDataContainer().getOrDefault(XP, PersistentDataType.INTEGER, 0);
        ItemMeta meta = stack.getItemMeta();
        item.applyLevel(stack, meta, level);

        List<Component> section = new ArrayList<>();
        section.add(line("<#ff9310>" + HEADER + " <white>" + level + "/" + maxLevel
                + (level < maxLevel ? " " + bar(item, level, xp) : " <gold>★")));
        item.bonuses(level).forEach(bonus -> section.add(line("  <gray>" + bonus)));
        section.add(Component.empty());

        // Other features also write lore, so only the lines of this section are replaced.
        List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();
        int start = -1;
        for (int i = 0; i < lore.size(); i++) {
            if (PlainTextComponentSerializer.plainText().serialize(lore.get(i)).startsWith(HEADER)) start = i;
        }
        if (start >= 0) {
            int lines = meta.getPersistentDataContainer().getOrDefault(LINES, PersistentDataType.INTEGER, 1);
            lore.subList(start, Math.min(lore.size(), start + lines)).clear();
        } else {
            start = Math.max(0, lore.size() - 1); // above the rarity
        }
        lore.addAll(start, section);
        meta.lore(lore);
        meta.getPersistentDataContainer().set(LINES, PersistentDataType.INTEGER, section.size());
        stack.setItemMeta(meta);
    }

    /** Adds an attribute bonus. The normal values of the material are kept. */
    public static void setAttribute(ItemStack stack, ItemMeta meta, Attribute attribute, double amount) {
        // Own attributes replace the normal ones, so those are written too. They are read from the
        // material every time, because an item can be upgraded from diamond to netherite.
        meta.setAttributeModifiers(stack.getType().getDefaultAttributeModifiers(EquipmentSlot.HAND));
        if (amount > 0) {
            meta.addAttributeModifier(attribute, new AttributeModifier(BONUS, amount,
                    AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        }
    }

    private int filled(GrowingItem item, int level, int xp) {
        return Math.min(BAR, xp * BAR / needed(item, level));
    }

    private String bar(GrowingItem item, int level, int xp) {
        int filled = filled(item, level, xp);
        return "<gold>" + "|".repeat(filled) + "<dark_gray>" + "|".repeat(BAR - filled);
    }

    private static Component line(String text) {
        return MM.deserialize("<!i>" + text);
    }

    /** 1.0 becomes "1" and 0.25 stays "0.25". */
    public static String number(double value) {
        return String.format(Locale.ENGLISH, "%.2f", value).replaceAll("\\.?0+$", "");
    }
}
