package net.tgc.powersmp.moments;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.api.item.CustomItemRegistry;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * The small effects that make an achievement feel special.
 * <p>
 * A player only ever gets one at a time. When several things happen at once, such as a finished
 * quest that also gives a level, the most important one plays. Afterwards it stays quiet for a
 * moment, and only something more important may interrupt. Nearly all effects are private.
 */
public class Moments {
    /** From small to big. */
    private enum Weight { GLINT, STEP, FIND, QUEST, LEVEL, MILESTONE }

    private record Request(Weight weight, Runnable effect) {}

    private record Played(Weight weight, long time) {}

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final long QUIET_MILLIS = 2_500;
    private static final long GLINT_PAUSE_MILLIS = 180_000;
    private static final int[] COIN_MILESTONES = {1_000, 10_000, 100_000, 1_000_000, 10_000_000};
    private static final Color GOLD = Color.fromRGB(0xFFC83D);

    private final Main plugin;
    private final boolean enabled;
    private final Map<UUID, Request> waiting = new HashMap<>();
    private final Map<UUID, Played> lastPlayed = new HashMap<>();
    private final Map<UUID, Long> lastGlint = new HashMap<>();

    public Moments(Main plugin) {
        this.plugin = plugin;
        this.enabled = plugin.getConfig().getBoolean("moments", true);
    }

    // ── Levels and skills ────────────────────────────────────────────────────

    /** A golden ring rises. Every 5th level brings a heart, every 10th is also seen by others. */
    public void levelUp(Player player, int level) {
        boolean heart = level % 5 == 0;
        boolean shared = level % 10 == 0;
        play(player, shared ? Weight.MILESTONE : Weight.LEVEL, () -> {
            MomentEffects.risingRing(plugin, player, GOLD, shared);
            if (!heart) {
                sound(player, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1f);
                return;
            }
            // Two heartbeats, then the reward.
            sound(player, Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1f);
            later(player, 12, () -> sound(player, Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1.2f));
            later(player, 22, () -> {
                player.spawnParticle(Particle.HEART, player.getLocation().add(0, 2.1, 0), 5, 0.4, 0.2, 0.4, 0);
                if (shared) {
                    player.getWorld().playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
                } else {
                    sound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1f);
                }
            });
        });
    }

    /** Every skill sounds and looks like the work behind it. */
    public void skillUp(Player player, String skill) {
        play(player, Weight.QUEST, () -> {
            Location body = player.getLocation().add(0, 1.2, 0);
            switch (skill) {
                case "mining_skill" -> {
                    MomentEffects.notes(plugin, player, Sound.BLOCK_ANVIL_LAND, 0.25f, 5, 1.4f, 1.8f);
                    player.spawnParticle(Particle.ELECTRIC_SPARK, body, 18, 0.5, 0.6, 0.5, 0.2);
                }
                case "lumber_skill" -> {
                    sound(player, Sound.BLOCK_CHERRY_LEAVES_BREAK, 1f, 0.8f);
                    player.spawnParticle(Particle.TINTED_LEAVES, player.getLocation().add(0, 2.6, 0),
                            16, 0.8, 0.2, 0.8, 0, Color.fromRGB(0x6FBF4A));
                }
                case "hunting_skill" -> {
                    sound(player, Sound.ITEM_TRIDENT_RETURN, 0.8f, 0.8f);
                    player.spawnParticle(Particle.CRIT, body, 20, 0.4, 0.6, 0.4, 0.3);
                }
                default -> player.spawnParticle(Particle.HAPPY_VILLAGER, body, 15, 0.5, 0.7, 0.5, 0);
            }
            later(player, 8, () -> sound(player, Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.3f));
        });
    }

    /** @param name MiniMessage name of the item */
    public void gearLevelUp(Player player, String name, int level) {
        play(player, Weight.LEVEL, () -> {
            subtitle(player, MM.deserialize(name + " <gray>is now level <white>" + level));
            sound(player, Sound.BLOCK_SMITHING_TABLE_USE, 0.8f, 0.9f);
            sound(player, Sound.ITEM_FIRECHARGE_USE, 0.5f, 1.3f);
            player.spawnParticle(Particle.FLAME, player.getLocation().add(0, 1, 0), 25, 0.4, 0.5, 0.4, 0.03);
        });
    }

    // ── Quests and objectives ────────────────────────────────────────────────

    /** One quiet note at half of a longer task. */
    public void halfway(Player player, int before, int now, int goal) {
        if (goal < 8 || before * 2 >= goal || now * 2 < goal) return;
        play(player, Weight.GLINT, () -> sound(player, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.5f, 1f));
    }

    public void objectiveDone(Player player) {
        play(player, Weight.STEP, () -> MomentEffects.notes(plugin, player, Sound.BLOCK_NOTE_BLOCK_BELL, 0.5f, 3, 1f, 1.5f));
    }

    public void questDone(Player player) {
        play(player, Weight.QUEST, () -> {
            MomentEffects.notes(plugin, player, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 3, 0.9f, 1.2f, 1.8f);
            sound(player, Sound.ITEM_BOOK_PAGE_TURN, 1f, 0.9f);
            player.spawnParticle(Particle.WAX_ON, player.getLocation().add(0, 1.2, 0), 12, 0.5, 0.6, 0.5, 2);
        });
    }

    /** @param name MiniMessage name of the finished quest line */
    public void questLineDone(Player player, String name) {
        play(player, Weight.MILESTONE, () -> {
            subtitle(player, MM.deserialize(name + " <reset><gray>complete"));
            sound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.1f);
            player.spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1.2, 0), 30, 0.3, 0.5, 0.3, 0.3);
        });
    }

    // ── Resources ────────────────────────────────────────────────────────────

    /**
     * The first find of each custom material floats up and turns in front of the player.
     * Later finds only glint now and then.
     */
    public void found(Player player, ItemStack item, Location where) {
        String id = customId(item);
        if (id == null) return;
        String flag = "found." + id;
        ItemStack shown = item.asOne(); // the original changes once it is put into the inventory
        if (isNew(player, flag)) {
            play(player, Weight.FIND, () -> {
                remember(player, flag);
                MomentEffects.showItem(plugin, player, shown, where);
                MomentEffects.notes(plugin, player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 4, 0.8f, 1.2f, 1.6f);
                subtitle(player, MM.deserialize("<gray>First find: ").append(shown.effectiveName()));
            });
        } else {
            glint(player, where);
        }
    }

    /** A short sparkle on a valuable find, at most every few minutes. */
    public void glint(Player player, Location where) {
        long now = System.currentTimeMillis();
        if (now - lastGlint.getOrDefault(player.getUniqueId(), 0L) < GLINT_PAUSE_MILLIS) return;
        play(player, Weight.GLINT, () -> {
            lastGlint.put(player.getUniqueId(), now);
            player.spawnParticle(Particle.WAX_OFF, where, 8, 0.3, 0.3, 0.3, 1);
            player.playSound(where, Sound.BLOCK_AMETHYST_CLUSTER_HIT, 1f, 1.3f);
        });
    }

    // ── Crafting ─────────────────────────────────────────────────────────────

    /** No particles here, the crafting screen would hide them. */
    public void crafted(Player player, ItemStack item) {
        String id = customId(item);
        if (id == null || !isNew(player, "crafted." + id)) return;
        Component name = item.effectiveName();
        play(player, Weight.FIND, () -> {
            remember(player, "crafted." + id);
            sound(player, Sound.BLOCK_SMITHING_TABLE_USE, 0.8f, 0.9f);
            later(player, 8, () -> sound(player, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.2f));
            player.sendMessage(MM.deserialize("<gray>⚒ Your first ").append(name)
                    .append(MM.deserialize("<gray>. It carries your mark.")));
        });
    }

    public void gemApplied(Player player) {
        play(player, Weight.FIND, () -> {
            sound(player, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.9f, 1.3f);
            later(player, 10, () -> sound(player, Sound.BLOCK_AMETHYST_CLUSTER_PLACE, 1f, 0.7f));
        });
    }

    // ── Coins and orders ─────────────────────────────────────────────────────

    /** The first time a player owns 1,000, 10,000, 100,000 ... coins. */
    public void coins(Player player, double balance) {
        int reached = 0;
        for (int milestone : COIN_MILESTONES) {
            if (balance >= milestone) reached = milestone;
        }
        String path = path(player) + "coins";
        if (reached <= plugin.getPlayerData().getInt(path)) return;

        int milestone = reached;
        play(player, Weight.QUEST, () -> {
            plugin.getPlayerData().set(path, milestone);
            plugin.savePlayerData();
            MomentEffects.notes(plugin, player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 2, 0.8f, 1f, 1.2f, 1.4f, 1.7f);
            player.spawnParticle(Particle.ITEM, player.getLocation().add(0, 2, 0), 20, 0.3, 0.1, 0.3, 0.12,
                    new ItemStack(Material.GOLD_NUGGET));
            player.sendMessage(MM.deserialize("<gold>⛃ <gray>You own more than <gold>"
                    + String.format(Locale.ENGLISH, "%,d", milestone) + " coins <gray>for the first time!"));
        });
    }

    /** Tells the buyer that all ordered items have arrived. */
    public void orderFilled(UUID buyer, Component itemName, int amount) {
        Player player = Bukkit.getPlayer(buyer);
        if (player == null) return;
        player.sendMessage(MM.deserialize("<gold>✉ <white>Your order is complete: <green>" + amount + "x ")
                .append(itemName).append(MM.deserialize("<gray>. Claim it in the order menu.")));
        play(player, Weight.STEP, () -> {
            sound(player, Sound.BLOCK_BARREL_CLOSE, 0.8f, 1f);
            later(player, 6, () -> sound(player, Sound.BLOCK_NOTE_BLOCK_BELL, 0.6f, 1.5f));
        });
    }

    // ── Civilizations ────────────────────────────────────────────────────────

    public void civilizationLevelUp(Player member, int level) {
        play(member, Weight.MILESTONE, () -> {
            subtitle(member, MM.deserialize("<yellow>Your civilization <gray>is now level <green>" + level));
            MomentEffects.notes(plugin, member, Sound.BLOCK_BELL_USE, 0.8f, 10, 0.8f, 1f);
        });
    }

    /** Founding one is rare and expensive, so everyone close by may see it. */
    public void civilizationFounded(Player founder) {
        play(founder, Weight.MILESTONE, () -> {
            MomentEffects.risingRing(plugin, founder, GOLD, true);
            founder.getWorld().playSound(founder.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_0, 0.8f, 1f);
        });
    }

    /** The chest was placed somewhere else. */
    public void civilizationSettled(Player owner) {
        play(owner, Weight.LEVEL, () -> {
            MomentEffects.risingRing(plugin, owner, GOLD, true);
            sound(owner, Sound.BLOCK_BEACON_ACTIVATE, 0.9f, 1.2f);
        });
    }

    public void warDeclared(Player member) {
        play(member, Weight.MILESTONE, () -> {
            sound(member, Sound.ITEM_GOAT_HORN_SOUND_2, 1f, 0.8f);
            subtitle(member, MM.deserialize("<red>⚔ To arms! ⚔"));
        });
    }

    public void siegeRepelled(Player member) {
        play(member, Weight.MILESTONE, () -> {
            subtitle(member, MM.deserialize("<green>The siege is broken"));
            MomentEffects.notes(plugin, member, Sound.BLOCK_BELL_USE, 0.8f, 6, 1f, 1.25f, 1.5f);
        });
    }

    public void civilizationConquered(Player winner) {
        play(winner, Weight.MILESTONE, () -> {
            subtitle(winner, MM.deserialize("<gold><bold>Victory!"));
            MomentEffects.risingRing(plugin, winner, GOLD, true);
            sound(winner, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
        });
    }

    public void civilizationFallen(Player loser, String name) {
        play(loser, Weight.MILESTONE, () -> {
            subtitle(loser, MM.deserialize("<dark_red>" + name + " has fallen"));
            MomentEffects.notes(plugin, loser, Sound.BLOCK_BELL_USE, 1f, 16, 0.6f, 0.5f);
        });
    }

    public void civilizationJoined(Player member) {
        play(member, Weight.QUEST, () -> {
            sound(member, Sound.BLOCK_BELL_USE, 0.8f, 1.2f);
            member.spawnParticle(Particle.WAX_ON, member.getLocation().add(0, 1.2, 0), 12, 0.5, 0.6, 0.5, 2);
        });
    }

    // ── Other ────────────────────────────────────────────────────────────────

    public void heartTaken(Player killer) {
        play(killer, Weight.FIND, () -> {
            sound(killer, Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1.3f);
            killer.spawnParticle(Particle.HEART, killer.getLocation().add(0, 2.1, 0), 1);
        });
    }

    /** The Nether has to be earned, so the first visit is greeted. */
    public void enteredNether(Player player) {
        if (!isNew(player, "nether")) return;
        // Waits until the new world is visible.
        later(player, 40, () -> play(player, Weight.MILESTONE, () -> {
            remember(player, "nether");
            player.showTitle(Title.title(MM.deserialize("<gradient:#ff9310:#a11d28>The Nether"),
                    MM.deserialize("<gray>You earned your way in")));
            sound(player, Sound.ENTITY_GHAST_AMBIENT, 0.5f, 0.5f);
            player.spawnParticle(Particle.ASH, player.getEyeLocation(), 80, 3, 1.5, 3, 0);
        }));
    }

    void forget(Player player) {
        waiting.remove(player.getUniqueId());
        lastPlayed.remove(player.getUniqueId());
        lastGlint.remove(player.getUniqueId());
    }

    // ── Playing ──────────────────────────────────────────────────────────────

    /** Waits for the end of the tick, so the most important moment of several wins. */
    private void play(Player player, Weight weight, Runnable effect) {
        if (!enabled || !player.isOnline()) return;
        UUID id = player.getUniqueId();

        Played last = lastPlayed.get(id);
        if (last != null && System.currentTimeMillis() - last.time() < QUIET_MILLIS
                && weight.compareTo(last.weight()) <= 0) return;

        Request other = waiting.get(id);
        if (other != null && weight.compareTo(other.weight()) <= 0) return;
        waiting.put(id, new Request(weight, effect));
        if (other != null) return; // the task for this tick is already running

        Bukkit.getScheduler().runTask(plugin, () -> {
            Request request = waiting.remove(id);
            if (request == null || !player.isOnline()) return;
            lastPlayed.put(id, new Played(request.weight(), System.currentTimeMillis()));
            request.effect().run();
        });
    }

    private void later(Player player, long ticks, Runnable action) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) action.run();
        }, ticks);
    }

    private static void sound(Player player, Sound sound, float volume, float pitch) {
        player.playSound(player.getLocation(), sound, volume, pitch);
    }

    private static void subtitle(Player player, Component text) {
        player.showTitle(Title.title(Component.empty(), text, Title.Times.times(
                Duration.ofMillis(250), Duration.ofMillis(1800), Duration.ofMillis(600))));
    }

    private static String customId(ItemStack item) {
        return CustomItemRegistry.getInstance().fromItemStack(item)
                .map(custom -> custom.getKey().getKey()).orElse(null);
    }

    private boolean isNew(Player player, String flag) {
        return !plugin.getPlayerData().getBoolean(path(player) + flag);
    }

    private void remember(Player player, String flag) {
        plugin.getPlayerData().set(path(player) + flag, true);
        plugin.savePlayerData();
    }

    private static String path(Player player) {
        return "players." + player.getUniqueId() + ".moments.";
    }
}
