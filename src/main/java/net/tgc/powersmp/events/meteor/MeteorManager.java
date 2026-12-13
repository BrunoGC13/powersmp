package net.tgc.powersmp.events.meteor;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.events.RewardTable;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Keeps track of landed meteors. Separate from the event, because meteors stay around for
 * a while after the shower has ended.
 */
public final class MeteorManager implements Listener {
    private record Site(FallenMeteor meteor, RewardTable rewards) {}

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final long HIT_DELAY_MILLIS = 350;

    private final Main plugin;
    private final Map<UUID, Site> sites = new HashMap<>();
    private final Map<UUID, Long> lastHit = new HashMap<>();

    public MeteorManager(Main plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public int count() {
        return sites.size();
    }

    void land(Location location, boolean giant, ConfigurationSection config) {
        int health = Math.max(1, config.getInt(giant ? "giant-hits" : "hits", giant ? 40 : 12));
        FallenMeteor meteor = new FallenMeteor(location, giant, health,
                Math.max(10, config.getInt("lifetime-seconds", 240)));
        RewardTable rewards = new RewardTable(plugin,
                config.getConfigurationSection(giant ? "giant-reward" : "reward"));
        sites.put(meteor.hitboxId(), new Site(meteor, rewards));
    }

    public void removeAll() {
        sites.values().forEach(site -> site.meteor().remove());
        sites.clear();
    }

    private void tick() {
        sites.values().removeIf(site -> {
            FallenMeteor meteor = site.meteor();
            if (meteor.isAlive()) {
                meteor.smoulder();
                return false;
            }
            Location centre = meteor.location();
            if (centre.isChunkLoaded()) {
                centre.getWorld().spawnParticle(Particle.LARGE_SMOKE, centre, 40, 0.6, 0.6, 0.6, 0.02);
                centre.getWorld().playSound(centre, Sound.BLOCK_FIRE_EXTINGUISH, 1f, 0.6f);
            }
            meteor.remove();
            return true;
        });
    }

    @EventHandler
    public void onAttack(PrePlayerAttackEntityEvent event) {
        Site site = sites.get(event.getAttacked().getUniqueId());
        if (site == null) return;
        event.setCancelled(true);

        Player player = event.getPlayer();
        if (!Tag.ITEMS_PICKAXES.isTagged(player.getInventory().getItemInMainHand().getType())) {
            player.sendActionBar(MM.deserialize("<red>You need a pickaxe to break a meteor"));
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastHit.getOrDefault(player.getUniqueId(), 0L) < HIT_DELAY_MILLIS) return;
        lastHit.put(player.getUniqueId(), now);

        player.damageItemStack(EquipmentSlot.HAND, 1);
        if (site.meteor().hit(player)) shatter(site);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastHit.remove(event.getPlayer().getUniqueId());
    }

    private void shatter(Site site) {
        FallenMeteor meteor = site.meteor();
        sites.remove(meteor.hitboxId());
        meteor.remove();

        Location centre = meteor.location().add(0, 0.8, 0);
        centre.getWorld().spawnParticle(Particle.END_ROD, centre, 60, 0.3, 0.3, 0.3, 0.2);
        centre.getWorld().spawnParticle(Particle.EXPLOSION, centre, 4, 0.5, 0.5, 0.5, 0);
        centre.getWorld().playSound(centre, Sound.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.BLOCKS, 2f, 0.6f);
        centre.getWorld().playSound(centre, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 2f, 1f);

        // Everyone who really helped gets their own loot, so players can work together.
        int needed = meteor.isGiant() ? 4 : 2;
        int most = meteor.hits().values().stream().mapToInt(Integer::intValue).max().orElse(0);
        meteor.hits().forEach((id, hits) -> {
            Player player = Bukkit.getPlayer(id);
            if (player == null || hits < Math.min(needed, most)) return;

            RewardTable.Reward reward = site.rewards().roll();
            reward.give(plugin, player);
            player.sendMessage(MM.deserialize("<gold>☄ <gray>You recovered: ").append(reward.describe()));
        });
    }
}
