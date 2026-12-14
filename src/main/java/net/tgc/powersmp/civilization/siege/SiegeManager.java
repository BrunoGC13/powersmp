package net.tgc.powersmp.civilization.siege;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.ability.starfall.Shockwave;
import net.tgc.powersmp.api.item.CustomItemRegistry;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationLifecycle;
import net.tgc.powersmp.civilization.CivilizationManager;
import net.tgc.powersmp.civilization.CivilizationSettings;
import net.tgc.powersmp.civilization.StandingModel;
import net.tgc.powersmp.civilization.defense.DefenseManager;
import net.tgc.powersmp.civilization.war.WarManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Siege cannons: placing one starts a countdown, and the defenders must break it in time. */
public class SiegeManager {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final float SCALE = 1.8f;
    private static final double SEEN_FROM = 80;

    private final Main plugin;
    private final CivilizationManager manager;
    private final WarManager wars;
    private final DefenseManager defense;
    private final CivilizationLifecycle lifecycle;
    private final Map<String, Siege> sieges = new HashMap<>();

    public SiegeManager(Main plugin, CivilizationManager manager, WarManager wars, DefenseManager defense,
                        CivilizationLifecycle lifecycle) {
        this.plugin = plugin;
        this.manager = manager;
        this.wars = wars;
        this.defense = defense;
        this.lifecycle = lifecycle;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public boolean isBesieged(Civilization civ) {
        return sieges.containsKey(civ.getKey());
    }

    /** Returns the problem, or null if the siege has started. */
    String start(Player attacker, Location spot) {
        CivilizationSettings settings = manager.getSettings();
        Civilization target = manager.at(spot);
        if (target == null) return "Place it on the land of a civilization, close to its chest.";
        if (target.isMember(attacker)) return "This is your own civilization.";
        Location core = target.getCore();
        // Height does not count. Otherwise a thick wall around the chest would make it untouchable.
        double distance = Math.hypot(core.getX() - spot.getX(), core.getZ() - spot.getZ());
        if (distance > settings.siegeRadius) {
            return "The chest is too far away. Get within " + (int) settings.siegeRadius + " blocks, above or below counts too.";
        }
        if (isBesieged(target)) return "This civilization is already under siege.";
        if (wars.isProtected(target)) {
            long hours = (wars.getProtectedUntil(target) - System.currentTimeMillis()) / 3_600_000L + 1;
            return "This civilization is new and protected for " + hours + " more hours.";
        }
        if (settings.defenderOnline && target.getOnlineMembers().isEmpty()) return "Nobody is there to defend it. Come back when a member is online.";

        Civilization own = manager.of(attacker);
        // A siege by another civilization is an act of war.
        if (own != null && wars.problem(own, target) == null) wars.start(own, target);
        defense.markHostile(target, attacker);

        Location floor = spot.clone();
        // Item displays show their model turned around, so this points the barrel at the chest.
        floor.setDirection(spot.toVector().subtract(core.toVector()).setY(0));
        floor.setPitch(0);
        StandingModel model = new StandingModel(floor, cannon(), SCALE, 1.8f, 1.9f);
        BossBar bar = BossBar.bossBar(Component.empty(), 1, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
        Siege siege = new Siege(target, attacker.getUniqueId(), floor, model, bar, settings.fuseSeconds, settings.cannonHealth);
        sieges.put(target.getKey(), siege);
        updateBar(siege);

        spot.getWorld().playSound(spot, Sound.ITEM_GOAT_HORN_SOUND_2, 3f, 0.8f);
        CivilizationManager.tellAll(target, "<red><bold>Your chest is under siege!</bold> <white>" + attacker.getName()
                + " placed a siege cannon at <yellow>" + floor.getBlockX() + " " + floor.getBlockY() + " " + floor.getBlockZ()
                + "<white>. Break it within " + settings.fuseSeconds + " seconds!");
        target.getOnlineMembers().forEach(plugin.getMoments()::warDeclared);
        return null;
    }

    private void tick() {
        for (Siege siege : new ArrayList<>(sieges.values())) {
            siege.secondsLeft--;
            if (siege.secondsLeft <= 0) {
                fire(siege);
                continue;
            }
            updateBar(siege);
            // The ticking gets higher the closer it is to firing.
            float part = 1 - (float) siege.secondsLeft / manager.getSettings().fuseSeconds;
            siege.spot.getWorld().playSound(siege.spot, Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 2f, 0.6f + part);
            siege.spot.getWorld().spawnParticle(Particle.WITCH, siege.spot.clone().add(0, 1.8, 0), 4 + (int) (part * 20), 0.3, 0.3, 0.3, 0);
        }
    }

    private void updateBar(Siege siege) {
        CivilizationSettings settings = manager.getSettings();
        siege.bar.progress(Math.clamp((float) siege.secondsLeft / settings.fuseSeconds, 0f, 1f));
        siege.bar.name(MM.deserialize("<red>⚔ Siege of <yellow>" + siege.target.getName() + " <gray>| <white>" + siege.secondsLeft
                + "s <gray>| <white>Cannon " + siege.health + "/" + settings.cannonHealth));
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean near = player.getWorld() == siege.spot.getWorld() && player.getLocation().distance(siege.spot) < SEEN_FROM;
            if (near || siege.target.isMember(player)) player.showBossBar(siege.bar);
            else player.hideBossBar(siege.bar);
        }
    }

    private void fire(Siege siege) {
        Location core = siege.target.getCore();
        end(siege);
        if (core == null) return;
        Location from = siege.spot.clone().add(0, 1, 0);
        for (int i = 0; i <= 20; i++) {
            Location spot = from.clone().add(core.toVector().subtract(from.toVector()).multiply(i / 20.0));
            spot.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, spot, 3, 0.1, 0.1, 0.1, 0.02, null, true);
        }
        core.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, core, 3, 1.5, 1, 1.5, 0, null, true);
        core.getWorld().playSound(core, Sound.ENTITY_GENERIC_EXPLODE, 5f, 0.6f);
        core.getWorld().playSound(core, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 5f, 0.7f);
        Shockwave.start(plugin, null, core);
        lifecycle.fall(siege.target, siege.attacker);
    }

    /** One hit by a defender. */
    void hit(Siege siege, Player player) {
        siege.health--;
        siege.spot.getWorld().playSound(siege.spot, Sound.BLOCK_NETHERITE_BLOCK_HIT, 1f, 0.8f);
        siege.spot.getWorld().spawnParticle(Particle.CRIT, siege.spot.clone().add(0, 1, 0), 12, 0.5, 0.5, 0.5, 0.1);
        if (siege.health > 0) {
            updateBar(siege);
            return;
        }
        end(siege);
        siege.spot.getWorld().playSound(siege.spot, Sound.ENTITY_ITEM_BREAK, 2f, 0.6f);
        siege.spot.getWorld().spawnParticle(Particle.EXPLOSION, siege.spot.clone().add(0, 1, 0), 2, 0.3, 0.3, 0.3);
        CivilizationManager.tellAll(siege.target, "<green>" + player.getName() + " broke the siege cannon! Your chest is safe.");
        siege.target.getOnlineMembers().forEach(plugin.getMoments()::siegeRepelled);
        Player attacker = Bukkit.getPlayer(siege.attacker);
        if (attacker != null) CivilizationManager.tell(attacker, "<red>Your siege cannon was destroyed.");
    }

    Siege siegeAt(Entity hitbox) {
        for (Siege siege : sieges.values()) {
            if (siege.model.hitbox().getUniqueId().equals(hitbox.getUniqueId())) return siege;
        }
        return null;
    }

    private void end(Siege siege) {
        sieges.remove(siege.target.getKey());
        siege.model.remove();
        Bukkit.getOnlinePlayers().forEach(player -> player.hideBossBar(siege.bar));
    }

    private ItemStack cannon() {
        return CustomItemRegistry.getInstance().createItemStack(new NamespacedKey(plugin, "siege_cannon"));
    }

    /** A restart cancels running sieges. The cannon is not lost. */
    public void shutdown() {
        for (Siege siege : List.copyOf(sieges.values())) {
            end(siege);
            Player attacker = Bukkit.getPlayer(siege.attacker);
            if (attacker != null && attacker.getInventory().firstEmpty() >= 0) attacker.getInventory().addItem(cannon());
            else siege.spot.getWorld().dropItem(siege.spot, cannon());
        }
    }
}
