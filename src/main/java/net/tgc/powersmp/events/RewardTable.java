package net.tgc.powersmp.events;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.api.item.CustomItemRegistry;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Configurable rewards, used by events and login streaks:
 * <pre>
 * coins: {min: 100, max: 200}
 * guaranteed:
 *   - {item: "powersmp:dread_shard", min: 1, max: 2}
 * rolls: 2
 * loot:
 *   - {item: DIAMOND, min: 1, max: 3, weight: 10}
 * </pre>
 */
public final class RewardTable {
    private record Entry(String item, int min, int max, int weight) {
        int rollAmount() {
            return ThreadLocalRandom.current().nextInt(min, max + 1);
        }
    }

    /** A rolled reward that has not been handed out yet. */
    public record Reward(int coins, List<ItemStack> items) {
        public void give(Main plugin, Player player) {
            if (coins > 0) plugin.getCoinsEconomy().depositPlayer(player, coins);
            for (ItemStack item : items) {
                player.getInventory().addItem(item.clone()).values().forEach(leftover ->
                        player.getWorld().dropItem(player.getLocation(), leftover));
            }
        }

        public Component describe() {
            List<Component> parts = new ArrayList<>();
            if (coins > 0) parts.add(Component.text(coins + " Coins", NamedTextColor.GOLD));
            for (ItemStack item : items) {
                parts.add(Component.text(item.getAmount() + "x ", NamedTextColor.WHITE)
                        .append(item.effectiveName()));
            }
            return Component.join(JoinConfiguration.commas(true), parts);
        }
    }

    private final Main plugin;
    private final int minCoins;
    private final int maxCoins;
    private final int rolls;
    private final List<Entry> guaranteed;
    private final List<Entry> loot;

    public RewardTable(Main plugin, ConfigurationSection section) {
        this.plugin = plugin;
        if (section == null) {
            minCoins = maxCoins = rolls = 0;
            guaranteed = loot = List.of();
            return;
        }
        minCoins = Math.max(0, section.getInt("coins.min"));
        maxCoins = Math.max(minCoins, section.getInt("coins.max"));
        rolls = section.getInt("rolls", 1);
        guaranteed = readEntries(section, "guaranteed");
        loot = readEntries(section, "loot");
    }

    public Reward roll() {
        List<ItemStack> items = new ArrayList<>();
        guaranteed.forEach(entry -> addItems(items, entry));

        int totalWeight = loot.stream().mapToInt(Entry::weight).sum();
        for (int i = 0; i < rolls && totalWeight > 0; i++) {
            int roll = ThreadLocalRandom.current().nextInt(totalWeight);
            for (Entry entry : loot) {
                roll -= entry.weight();
                if (roll < 0) {
                    addItems(items, entry);
                    break;
                }
            }
        }
        return new Reward(ThreadLocalRandom.current().nextInt(minCoins, maxCoins + 1), items);
    }

    /** What a player is sure to get, for showing upcoming rewards. */
    public Component preview() {
        List<Component> parts = new ArrayList<>();
        if (maxCoins > 0) parts.add(Component.text(range(minCoins, maxCoins) + " Coins", NamedTextColor.GOLD));
        for (Entry entry : guaranteed) {
            ItemStack item = createItem(entry.item());
            if (item == null) continue;
            parts.add(Component.text(range(entry.min(), entry.max()) + "x ", NamedTextColor.WHITE)
                    .append(item.effectiveName()));
        }
        if (rolls > 0 && !loot.isEmpty()) {
            parts.add(Component.text("+" + rolls + " surprise", NamedTextColor.LIGHT_PURPLE));
        }
        return Component.join(JoinConfiguration.commas(true), parts);
    }

    private void addItems(List<ItemStack> items, Entry entry) {
        ItemStack item = createItem(entry.item());
        if (item == null) return;

        int amount = entry.rollAmount();
        for (ItemStack existing : items) {
            if (!existing.isSimilar(item)) continue;
            int added = Math.min(amount, existing.getMaxStackSize() - existing.getAmount());
            existing.add(added);
            amount -= added;
        }
        while (amount > 0) {
            int size = Math.min(amount, item.getMaxStackSize());
            items.add(item.asQuantity(size));
            amount -= size;
        }
    }

    private ItemStack createItem(String id) {
        ItemStack item = null;
        if (id.startsWith("powersmp:")) {
            NamespacedKey key = NamespacedKey.fromString(id);
            if (key != null) item = CustomItemRegistry.getInstance().createItemStack(key);
        } else {
            Material material = Material.matchMaterial(id);
            if (material != null && material.isItem() && !material.isAir()) item = new ItemStack(material);
        }
        if (item == null) plugin.getLogger().warning("[Rewards] Unknown item '" + id + "' was skipped.");
        return item;
    }

    private static List<Entry> readEntries(ConfigurationSection section, String path) {
        List<Entry> entries = new ArrayList<>();
        for (Map<?, ?> map : section.getMapList(path)) {
            int min = Math.max(1, number(map, "min", 1));
            entries.add(new Entry(
                    String.valueOf(map.get("item")),
                    min,
                    Math.max(min, number(map, "max", min)),
                    Math.max(0, number(map, "weight", 1))
            ));
        }
        return entries;
    }

    private static int number(Map<?, ?> map, String key, int fallback) {
        return map.get(key) instanceof Number number ? number.intValue() : fallback;
    }

    private static String range(int min, int max) {
        return min == max ? String.valueOf(min) : min + "-" + max;
    }
}
