package net.tgc.powersmp.events.meteor;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.events.RegionProtection;
import net.tgc.powersmp.events.SkyPreset;
import net.tgc.powersmp.events.WorldEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Meteors crash near players in the overworld and can be broken open for rare materials. */
public final class MeteorShowerEvent extends WorldEvent {
    private static final String[] DIRECTIONS = {
            "south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
    private static final int FLIGHT_TICKS = 60;
    private static final int FLIGHT_HEIGHT = 70;

    private int secondsUntilNext = 3;
    private boolean running;

    public MeteorShowerEvent(Main plugin, ConfigurationSection config, World world) {
        super(plugin, config, world);
    }

    @Override
    public Component title() {
        return MM.deserialize("<gradient:#ffb347:#b06bff><bold>☄ Meteor Shower</bold></gradient>");
    }

    @Override
    public SkyPreset sky() {
        return SkyPreset.STARFALL_NIGHT;
    }

    @Override
    public BossBar.Color color() {
        return BossBar.Color.PURPLE;
    }

    @Override
    public boolean prepare() {
        return !activePlayers().isEmpty();
    }

    @Override
    public void warmup(int seconds) {
        broadcast("<light_purple>☄ <gray>The stars are moving. <white>Something is coming in " + seconds + "s<gray>...");
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_AMBIENT, SoundCategory.MASTER, 1f, 0.5f);
        }
    }

    @Override
    public boolean start() {
        running = true;
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showTitle(Title.title(title(), MM.deserialize("<gray>Grab a pickaxe and follow the smoke")));
            player.playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.MASTER, 1f, 0.6f);
        }
        return true;
    }

    @Override
    public void tick(int elapsed, int remaining) {
        if (--secondsUntilNext > 0) return;

        int min = Math.max(1, config.getInt("seconds-between.min", 8));
        int max = Math.max(min, config.getInt("seconds-between.max", 20));
        secondsUntilNext = ThreadLocalRandom.current().nextInt(min, max + 1);

        if (plugin.getWorldEventManager().getMeteors().count() >= config.getInt("max-active", 12)) return;
        List<Player> players = activePlayers();
        if (!players.isEmpty()) dropNear(players.get(ThreadLocalRandom.current().nextInt(players.size())));
    }

    @Override
    public void end(EndReason reason) {
        // Meteors that are still in the air may land, unless an admin stopped the event.
        running = reason != EndReason.CANCELLED;
        broadcast("<light_purple>☄ <gray>The sky grows quiet. Fallen meteors will keep burning for a little while.");
    }

    private List<Player> activePlayers() {
        return world.getPlayers().stream()
                .filter(player -> player.getGameMode() == GameMode.SURVIVAL)
                .filter(player -> !plugin.getAfkManager().checkPlayer(player))
                .toList();
    }

    private void dropNear(Player player) {
        Location target = findImpact(player.getLocation());
        if (target == null) return;

        boolean giant = ThreadLocalRandom.current().nextDouble() < config.getDouble("giant-chance", 0.1);
        MeteorFlight.launch(plugin, target, giant ? 3f : 1.6f, FLIGHT_TICKS, FLIGHT_HEIGHT, () -> {
            pushBack(target, giant ? 7 : 4);
            // Skip the landing if the event was cancelled while it was still falling.
            if (running) plugin.getWorldEventManager().getMeteors().land(target, giant, config);
        });

        for (Player nearby : world.getPlayers()) {
            double distance = nearby.getLocation().distance(target);
            if (distance > 160) continue;
            nearby.sendMessage(MM.deserialize((giant ? "<light_purple>☄ <white><bold>A giant meteor</bold>" : "<gold>☄ <white>A meteor")
                    + " <gray>is falling <white>" + (int) distance + "m <gray>to the <white>"
                    + directionTo(nearby.getLocation(), target)));
        }
    }

    /** Looks for open ground in a loaded chunk, outside protected regions and water. */
    private Location findImpact(Location around) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int min = Math.max(0, config.getInt("distance.min", 20));
        int max = Math.max(min + 1, config.getInt("distance.max", 70));

        for (int attempt = 0; attempt < 15; attempt++) {
            double angle = random.nextDouble(Math.PI * 2);
            double distance = random.nextDouble(min, max);
            int x = (int) Math.floor(around.getX() + Math.cos(angle) * distance);
            int z = (int) Math.floor(around.getZ() + Math.sin(angle) * distance);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;

            Block ground = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (!ground.isSolid()) continue;

            Location target = ground.getLocation().add(0.5, 1, 0.5);
            if (!RegionProtection.isInRegion(target)) return target;
        }
        return null;
    }

    private void pushBack(Location centre, double radius) {
        for (Player player : world.getNearbyPlayers(centre, radius)) {
            if (player.getGameMode() != GameMode.SURVIVAL) continue;
            Vector push = player.getLocation().toVector().subtract(centre.toVector()).setY(0);
            if (push.lengthSquared() > 0.01) push.normalize();
            player.setVelocity(push.multiply(0.9).setY(0.45));
            player.spawnParticle(Particle.ASH, player.getEyeLocation(), 60, 1, 1, 1, 0);
        }
    }

    private static String directionTo(Location from, Location to) {
        double angle = Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ()));
        return DIRECTIONS[Math.floorMod(Math.round(angle / 45), DIRECTIONS.length)];
    }
}
