package net.tgc.powersmp.events.hunt;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.events.RegionProtection;
import net.tgc.powersmp.events.RewardTable;
import net.tgc.powersmp.events.SkyPreset;
import net.tgc.powersmp.events.WorldEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Puts a bounty on one player. Hunters see where the prey was last spotted and win loot
 * for the kill. If the prey survives, they earn Dread Shards, which have no other source.
 */
public final class HuntEvent extends WorldEvent {
    private enum Outcome { SURVIVED, SLAIN, DIED, FLED, NO_BOUNTY }

    private static final String[] ARROWS = {"⬆", "⬈", "➡", "⬊", "⬇", "⬋", "⬅", "⬉"};
    private static final int HEARTBEAT_RANGE = 48;

    /** Remembered so the same player is not picked twice in a row. */
    private static UUID previousTarget;

    private final int hideLimit;
    private final int revealInterval;

    private UUID targetId;
    private String targetName;
    private Location lastSeen;
    private int hiddenSeconds;
    private Outcome outcome;
    private Player killer;
    private String noBountyReason;

    public HuntEvent(Main plugin, ConfigurationSection config, World world) {
        super(plugin, config, world);
        this.hideLimit = Math.max(10, config.getInt("hide-limit-seconds", 60));
        this.revealInterval = Math.max(10, config.getInt("reveal-interval-seconds", 60));
    }

    @Override
    public Component title() {
        return MM.deserialize("<gradient:#ff4d4d:#8b0000><bold>☠ The Hunt</bold></gradient>");
    }

    @Override
    public SkyPreset sky() {
        return SkyPreset.BLOOD_DUSK;
    }

    @Override
    public BossBar.Color color() {
        return BossBar.Color.RED;
    }

    // ── Start ────────────────────────────────────────────────────────────────

    @Override
    public boolean prepare() {
        int minLevel = config.getInt("min-target-level", 3);
        List<Player> candidates = world.getPlayers().stream()
                .filter(player -> hidingReason(player) == null)
                .filter(player -> plugin.getLevelManager().getLevel(player) >= minLevel)
                .filter(this::hasHunters)
                .toList();
        if (candidates.size() > 1) {
            candidates = candidates.stream()
                    .filter(player -> !player.getUniqueId().equals(previousTarget))
                    .toList();
        }
        if (candidates.isEmpty()) return false;

        Player target = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
        targetId = target.getUniqueId();
        targetName = target.getName();
        previousTarget = targetId;
        return true;
    }

    private boolean hasHunters(Player target) {
        long hunters = Bukkit.getOnlinePlayers().stream()
                .filter(player -> isHunter(player, target) && bountyProblem(player, target) == null)
                .count();
        return hunters >= Math.max(1, config.getInt("min-hunters", 1));
    }

    @Override
    public void warmup(int seconds) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getUniqueId().equals(targetId)) {
                title(player, "<dark_red><bold>YOU ARE THE PREY", "<gray>You have <white>" + seconds
                        + "s <gray>to run. Survive to earn <red>Dread Shards");
                player.sendMessage(MM.deserialize(
                        "<dark_red>☠ <red>A bounty is about to be placed on you. <gray>Survive <white>"
                                + formatTime(durationSeconds())
                                + "<gray>. Logging out, AFK, safe zones and other worlds count as hiding: after <white>"
                                + hideLimit + "s <gray>in total you lose the reward."));
            } else {
                player.sendMessage(MM.deserialize(
                        "<dark_red>☠ <red>The sky bleeds. <gray>A hunt begins in <white>" + seconds + "s<gray>..."));
            }
            player.playSound(player.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, SoundCategory.MASTER, 1f, 0.6f);
        }
    }

    @Override
    public boolean start() {
        Player target = target();
        if (target == null || hidingReason(target) != null) {
            broadcast("<dark_red>☠ <gray>The prey slipped away before the hunt began.");
            return false;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.equals(target)) {
                title(player, "<dark_red><bold>THE HUNT BEGINS", "<gray>Hunt down <red>" + targetName);
            }
            player.playSound(player.getLocation(), Sound.EVENT_RAID_HORN, SoundCategory.MASTER, 64f, 0.8f);
        }
        broadcast("<dark_red>☠ <red>A bounty has been placed on <white><bold>" + targetName
                + "</bold><red>! <gray>Kill them within <white>" + formatTime(durationSeconds()) + "<gray>.");
        reveal(target);
        return true;
    }

    // ── Every second ─────────────────────────────────────────────────────────

    @Override
    public void tick(int elapsed, int remaining) {
        if (outcome != null) return;

        Player target = target();
        String hiding = target == null ? "offline" : hidingReason(target);
        if (hiding != null) {
            hiddenSeconds++;
            if (hiddenSeconds >= hideLimit) {
                conclude(Outcome.FLED);
                return;
            }
            if (target != null) {
                title(target, "", "<red>Hiding (" + hiding + "): <white>" + (hideLimit - hiddenSeconds) + "s <red>left");
            }
        }
        if (target == null) return;

        if (elapsed % revealInterval == 0 && hiding == null) reveal(target);
        heartbeat(target, elapsed);

        if (remaining == 60) {
            broadcast("<dark_red>☠ <gray>One minute left to catch <red>" + targetName + "<gray>!");
        } else if (remaining <= 5) {
            target.playSound(target.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.MASTER, 1f, 1.6f);
        }
    }

    /** The closer the nearest hunter, the louder the heartbeat and the redder the screen. */
    private void heartbeat(Player target, int elapsed) {
        double nearest = target.getWorld().getPlayers().stream()
                .filter(player -> isHunter(player, target) && target.canSee(player))
                .mapToDouble(player -> player.getLocation().distance(target.getLocation()))
                .min().orElse(Double.MAX_VALUE);
        double danger = Math.clamp(1 - nearest / HEARTBEAT_RANGE, 0, 1);

        plugin.getWorldEventManager().getSky().setTint(target, 0.15 + danger * 0.6);
        if (danger > 0 && (danger > 0.5 || elapsed % 2 == 0)) {
            target.playSound(target.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, SoundCategory.MASTER,
                    (float) (0.4 + danger), (float) (0.8 + danger * 0.4));
        }
    }

    private void reveal(Player target) {
        Location location = target.getLocation();
        lastSeen = location;
        target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0, false, false));
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, location.clone().add(0, 2.4, 0), 25, 0.2, 0.6, 0.2, 0.02);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.equals(target)) {
                player.sendMessage(MM.deserialize("<dark_red>☠ <red>Your position was revealed. <gray>Keep moving!"));
            } else {
                player.sendMessage(MM.deserialize("<dark_red>☠ <red>" + targetName + " <gray>was spotted near <white>"
                        + location.getBlockX() + ", " + location.getBlockZ()));
            }
            player.playSound(player.getLocation(), Sound.BLOCK_BELL_RESONATE, SoundCategory.MASTER, 0.7f, 0.7f);
        }
    }

    @Override
    public Component barTitle(Player viewer, int remaining) {
        String time = " <dark_gray>• <white>" + formatTime(remaining);
        if (viewer.getUniqueId().equals(targetId)) {
            return MM.deserialize("<dark_red><bold>☠ SURVIVE" + "</bold>" + time);
        }
        String trail = "";
        if (lastSeen != null && viewer.getWorld().equals(lastSeen.getWorld())) {
            trail = " <dark_gray>• <gray>last seen <white>" + (int) viewer.getLocation().distance(lastSeen)
                    + "m " + arrowTo(viewer.getLocation(), lastSeen);
        }
        return MM.deserialize("<dark_red><bold>☠ Hunt</bold> <red>" + targetName + trail + time);
    }

    private static String arrowTo(Location from, Location to) {
        double angle = Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ()));
        return ARROWS[Math.floorMod(Math.round((angle - from.getYaw()) / 45), ARROWS.length)];
    }

    // ── Game events ──────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        if (lastSeen == null || outcome != null || !victim.getUniqueId().equals(targetId)) return;

        killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) {
            conclude(Outcome.DIED);
            return;
        }
        noBountyReason = bountyProblem(killer, victim);
        conclude(noBountyReason == null ? Outcome.SLAIN : Outcome.NO_BOUNTY);
    }

    /** Teleporting is allowed, but it does not shake off the hunters. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (lastSeen == null || outcome != null || !player.getUniqueId().equals(targetId)) return;
        if (!event.getFrom().getWorld().equals(event.getTo().getWorld())
                || event.getFrom().distance(event.getTo()) < 100) return;

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (outcome == null && player.isOnline() && hidingReason(player) == null) reveal(player);
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (lastSeen != null && event.getPlayer().getUniqueId().equals(targetId)) {
            event.getPlayer().sendMessage(MM.deserialize(
                    "<dark_red>☠ <red>You are still being hunted! <gray>Hiding time left: <white>"
                            + (hideLimit - hiddenSeconds) + "s"));
        }
    }

    // ── End ──────────────────────────────────────────────────────────────────

    private void conclude(Outcome result) {
        outcome = result;
        finish();
    }

    @Override
    public void end(EndReason reason) {
        Player target = target();
        if (target != null) {
            plugin.getWorldEventManager().getSky().clearTint(target);
            target.removePotionEffect(PotionEffectType.GLOWING);
        }
        if (reason == EndReason.CANCELLED) {
            broadcast("<dark_red>☠ <gray>The hunt was called off.");
            return;
        }
        if (outcome == null) {
            outcome = target == null || target.isDead() ? Outcome.FLED : Outcome.SURVIVED;
        }

        switch (outcome) {
            case SURVIVED -> {
                RewardTable.Reward reward = reward("survivor-reward");
                reward.give(plugin, target);
                int count = addStat(targetId, "survived");
                title(target, "<gold><bold>YOU SURVIVED", "<gray>The hunters go home empty-handed");
                target.sendMessage(MM.deserialize("<gold>☠ <gray>You earned: ").append(reward.describe()));
                celebrate(target);
                broadcast("<gold>☠ <white><bold>" + targetName + "</bold> <gold>survived the hunt! <gray>(Hunts survived: <white>"
                        + count + "<gray>)");
            }
            case SLAIN -> {
                RewardTable.Reward reward = reward("hunter-reward");
                reward.give(plugin, killer);
                int count = addStat(killer.getUniqueId(), "won");
                title(killer, "<red><bold>BOUNTY CLAIMED", "<gray>You brought down <red>" + targetName);
                killer.sendMessage(MM.deserialize("<red>☠ <gray>You earned: ").append(reward.describe()));
                celebrate(killer);
                broadcast("<red>☠ <white><bold>" + killer.getName() + "</bold> <red>claimed the bounty on <white>"
                        + targetName + "<red>! <gray>(Bounties claimed: <white>" + count + "<gray>)");
            }
            case DIED -> broadcast("<dark_red>☠ <gray>The wilds claimed <red>" + targetName
                    + " <gray>before any hunter could. Nobody gets the bounty.");
            case FLED -> broadcast("<dark_red>☠ <red>" + targetName
                    + " <gray>hid from the hunt for too long. Nobody gets a reward.");
            case NO_BOUNTY -> broadcast("<dark_red>☠ <red>" + targetName + " <gray>was killed by <white>"
                    + killer.getName() + "<gray>, but there is no bounty " + noBountyReason + ".");
        }
    }

    private RewardTable.Reward reward(String path) {
        return new RewardTable(plugin, config.getConfigurationSection(path)).roll();
    }

    private int addStat(UUID playerId, String stat) {
        String path = "players." + playerId + ".hunts." + stat;
        int count = plugin.getPlayerData().getInt(path) + 1;
        plugin.getPlayerData().set(path, count);
        plugin.savePlayerData();
        return count;
    }

    private static void celebrate(Player player) {
        player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1, 0),
                80, 0.5, 0.8, 0.5, 0.4);
        player.getWorld().playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
    }

    // ── Rules ────────────────────────────────────────────────────────────────

    private Player target() {
        return Bukkit.getPlayer(targetId);
    }

    /** Why the player cannot be hunted right now, or null if they can. */
    private String hidingReason(Player player) {
        if (!player.getWorld().equals(world)) return "wrong world";
        if (player.getGameMode() != GameMode.SURVIVAL) return "game mode";
        if (plugin.getAfkManager().checkPlayer(player)) return "AFK";
        if (RegionProtection.isPvpDenied(player.getLocation())) return "safe zone";
        return null;
    }

    private boolean isHunter(Player player, Player target) {
        return !player.equals(target)
                && player.getGameMode() == GameMode.SURVIVAL
                && !plugin.getAfkManager().checkPlayer(player);
    }

    /** Stops friends and second accounts from farming the bounty. Null if the kill counts. */
    private String bountyProblem(Player hunter, Player target) {
        Civilization civilization = plugin.getCivilizations().manager().of(target);
        if (civilization != null && civilization.isMember(hunter)) {
            return "for members of the same civilization";
        }
        if (config.getBoolean("block-same-ip", true)
                && hunter.getAddress() != null && target.getAddress() != null
                && Objects.equals(hunter.getAddress().getAddress(), target.getAddress().getAddress())) {
            return "for players on the same connection";
        }
        return null;
    }

    private static void title(Player player, String title, String subtitle) {
        player.showTitle(Title.title(MM.deserialize(title), MM.deserialize(subtitle),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(500))));
    }
}
