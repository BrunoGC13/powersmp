package net.tgc.powersmp.listener;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.item.armor.ArmorSet;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The forging ceremony for a completed armor set, and the bonus and aura for wearing one. */
public class ArmorSetListener implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final long PULSE_DELAY_MILLIS = 60_000;
    private static final int COMPLETION_XP = 25;

    private final Main plugin;
    private final Map<UUID, ArmorSet> wearing = new HashMap<>();
    private final Map<UUID, Long> lastPulse = new HashMap<>();

    public ArmorSetListener(Main plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::showAuras, 20L, 8L);
    }

    // ── Forging ──────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getAction() == InventoryAction.NOTHING) return;
        if (event.isShiftClick() && player.getInventory().firstEmpty() == -1) return;

        ItemStack result = event.getRecipe().getResult();
        ArmorSet set = ArmorSet.of(result);
        if (set != null) recordPiece(player, set, set.pieceOf(result));
    }

    private void recordPiece(Player player, ArmorSet set, String piece) {
        String path = "players." + player.getUniqueId() + ".forged." + set.id();
        if (plugin.getPlayerData().getBoolean(path + ".complete")) return;

        Set<String> pieces = new HashSet<>(plugin.getPlayerData().getStringList(path + ".pieces"));
        pieces.add(piece);
        // Counts pieces that were crafted before this feature existed.
        for (ItemStack item : player.getInventory().getContents()) {
            String owned = set.pieceOf(item);
            if (owned != null) pieces.add(owned);
        }
        plugin.getPlayerData().set(path + ".pieces", pieces.stream().sorted().toList());

        boolean complete = pieces.containsAll(ArmorSet.PIECES);
        if (complete) plugin.getPlayerData().set(path + ".complete", true);
        plugin.savePlayerData();

        if (complete) {
            playCeremony(player, set);
        } else {
            player.sendMessage(MM.deserialize("<gray>⚒ " + set.colorTag() + set.displayName() + " Set <gray>forged: <white>"
                    + pieces.size() + "/" + ArmorSet.PIECES.size()));
            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6f, 0.8f + pieces.size() * 0.15f);
        }
    }

    /** Three rising hammer blows, then the reveal. */
    private void playCeremony(Player player, ArmorSet set) {
        new BukkitRunnable() {
            private int blow;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    return;
                }
                if (blow < 3) {
                    player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.8f, 0.7f + blow * 0.25f);
                    player.getWorld().spawnParticle(Particle.LAVA, player.getLocation().add(0, 1, 0),
                            8 + blow * 6, 0.4, 0.3, 0.4);
                    blow++;
                    return;
                }
                cancel();
                reveal(player, set);
            }
        }.runTaskTimer(plugin, 2L, 12L);
    }

    private void reveal(Player player, ArmorSet set) {
        // The title would be hidden behind the crafting screen.
        player.closeInventory();
        player.showTitle(Title.title(
                MM.deserialize(set.colorTag() + "<bold>" + set.displayName().toUpperCase() + " SET"),
                MM.deserialize("<gray>Every piece, forged by your own hands")));
        player.getWorld().playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.2f);
        player.sendMessage(MM.deserialize("<gray>⚒ Wear all four pieces for: " + set.colorTag() + set.bonusText()));
        spiral(player, set);
        announce(player, set);
        plugin.getLevelManager().addXp(player, COMPLETION_XP);
    }

    private void announce(Player player, ArmorSet set) {
        String path = "world-firsts.armor-set." + set.id();
        boolean first = !plugin.getPlayerData().isSet(path);
        if (first) {
            plugin.getPlayerData().set(path, player.getName());
            plugin.savePlayerData();
            for (Player online : Bukkit.getOnlinePlayers()) {
                online.playSound(online.getLocation(), Sound.BLOCK_BELL_USE, 1f, 0.6f);
            }
        }
        Bukkit.broadcast(MM.deserialize("<gray>⚒ <white><bold>" + player.getName() + "</bold> <gray>"
                + (first ? "is the <gold><bold>first player ever</bold> <gray>to forge" : "has forged")
                + " the full " + set.colorTag() + set.displayName() + " Set<gray>!"));
    }

    private void spiral(Player player, ArmorSet set) {
        Particle.DustOptions dust = new Particle.DustOptions(set.color(), 1.4f);
        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (tick >= 40 || !player.isOnline()) {
                    cancel();
                    return;
                }
                for (int arm = 0; arm < 3; arm++) {
                    double angle = tick * 0.35 + arm * Math.PI * 2 / 3;
                    Location point = player.getLocation().add(Math.cos(angle), tick * 0.06, Math.sin(angle));
                    player.getWorld().spawnParticle(Particle.DUST, point, 2, 0, 0, 0, 0, dust);
                    player.getWorld().spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ── Wearing ──────────────────────────────────────────────────────────────

    @EventHandler
    public void onArmorChange(PlayerArmorChangeEvent event) {
        refreshNextTick(event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        refreshNextTick(event.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        // A respawned player has lost the bonus, so it must be applied again.
        wearing.remove(event.getPlayer().getUniqueId());
        refreshNextTick(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        wearing.remove(event.getPlayer().getUniqueId());
        lastPulse.remove(event.getPlayer().getUniqueId());
    }

    private void refreshNextTick(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) refresh(player);
        });
    }

    private void refresh(Player player) {
        ArmorSet now = ArmorSet.wornBy(player);
        ArmorSet before = now == null
                ? wearing.remove(player.getUniqueId())
                : wearing.put(player.getUniqueId(), now);
        if (now == before) return;

        if (before != null) before.removeBonus(player);
        if (now != null) {
            now.applyBonus(player);
            pulse(player, now);
        }
    }

    private void pulse(Player player, ArmorSet set) {
        long time = System.currentTimeMillis();
        if (time - lastPulse.getOrDefault(player.getUniqueId(), 0L) < PULSE_DELAY_MILLIS) return;
        lastPulse.put(player.getUniqueId(), time);

        player.sendMessage(MM.deserialize("<gray>✦ " + set.colorTag() + set.displayName()
                + " Set <gray>active: <white>" + set.bonusText()));
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.8f, 1.4f);

        Particle.DustOptions dust = new Particle.DustOptions(set.color(), 1.2f);
        new BukkitRunnable() {
            private double radius = 0.4;

            @Override
            public void run() {
                if (radius > 3 || !player.isOnline()) {
                    cancel();
                    return;
                }
                for (int i = 0; i < 24; i++) {
                    double angle = Math.PI * 2 * i / 24;
                    player.getWorld().spawnParticle(Particle.DUST,
                            player.getLocation().add(Math.cos(angle) * radius, 0.2, Math.sin(angle) * radius),
                            1, 0, 0, 0, 0, dust);
                }
                radius += 0.35;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void showAuras() {
        wearing.forEach((id, set) -> {
            Player player = Bukkit.getPlayer(id);
            // Sneaking or being invisible hides the aura, so it never gives anyone away.
            if (player == null || player.isSneaking() || player.isInvisible()
                    || player.getGameMode() == GameMode.SPECTATOR) return;
            player.getWorld().spawnParticle(Particle.DUST, player.getLocation().add(0, 0.9, 0),
                    2, 0.35, 0.5, 0.35, 0, new Particle.DustOptions(set.color(), 0.7f));
        });
    }
}
