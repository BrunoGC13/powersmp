package net.tgc.powersmp.trophy;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.Component;
import net.tgc.powersmp.api.item.CustomItemRegistry;
import net.tgc.powersmp.events.RegionProtection;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * Trophies standing in the world. Each one is a saved item display with a hitbox,
 * which remembers the display and the player who put it there.
 */
class TrophyDisplayListener implements Listener {
    private static final String ADMIN = "powersmp.trophies.admin";
    private static final NamespacedKey DISPLAY = new NamespacedKey("powersmp", "trophy_display");
    private static final NamespacedKey OWNER = new NamespacedKey("powersmp", "trophy_owner");

    @EventHandler
    public void onPlace(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() == null) return;
        ItemStack item = event.getItem();
        if (!isTrophy(item) || event.useInteractedBlock() == Event.Result.DENY) return;

        Player player = event.getPlayer();
        Block clicked = event.getClickedBlock();
        // Chests and doors still open, sneaking places the trophy on them.
        if (clicked.getType().isInteractable() && !player.isSneaking()) return;
        event.setCancelled(true);
        if (player.getGameMode() == GameMode.SPECTATOR) return;

        Location point = event.getInteractionPoint();
        if (event.getBlockFace() != BlockFace.UP || point == null) {
            player.sendActionBar(Component.text("Trophies need a floor to stand on"));
            return;
        }
        // Keeps the exact height, so it also stands properly on slabs.
        Location spot = clicked.getLocation().add(0.5, 0, 0.5);
        spot.setY(point.getY());
        if (!clicked.getRelative(BlockFace.UP).isPassable() || !spot.getNearbyEntitiesByType(Interaction.class, 0.4).isEmpty()) {
            player.sendActionBar(Component.text("There is not enough space here"));
            return;
        }
        if (!RegionProtection.canBuild(player, spot)) {
            player.sendActionBar(Component.text("You cannot build here"));
            return;
        }
        place(player, spot, item.asOne());
        if (player.getGameMode() != GameMode.CREATIVE) item.subtract();
    }

    private static void place(Player player, Location spot, ItemStack item) {
        spot.setYaw(Math.round(player.getYaw() / 45f) * 45f);
        ItemDisplay display = spot.getWorld().spawn(spot, ItemDisplay.class, entity -> {
            entity.setItemStack(item);
            entity.setShadowRadius(0.5f);
            // Models are centred on the entity, so lift this one onto the floor.
            entity.setTransformation(new Transformation(new Vector3f(0, 0.5f, 0), new Quaternionf(),
                    new Vector3f(1, 1, 1), new Quaternionf()));
        });
        spot.getWorld().spawn(spot, Interaction.class, entity -> {
            entity.setInteractionWidth(0.9f);
            entity.setInteractionHeight(1.3f);
            entity.setResponsive(true);
            entity.getPersistentDataContainer().set(DISPLAY, PersistentDataType.STRING, display.getUniqueId().toString());
            entity.getPersistentDataContainer().set(OWNER, PersistentDataType.STRING, player.getUniqueId().toString());
        });
        player.swingMainHand();
        spot.getWorld().playSound(spot, Sound.BLOCK_LODESTONE_PLACE, 1f, 0.9f);
        spot.getWorld().spawnParticle(Particle.END_ROD, spot.clone().add(0, 0.7, 0), 15, 0.35, 0.4, 0.35, 0.02);
        player.sendActionBar(Component.text("Sneak + right-click turns it, sneak + punch takes it back"));
    }

    @EventHandler
    public void onClick(PlayerInteractEntityEvent event) {
        if (!isHitbox(event.getRightClicked())) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;

        Player player = event.getPlayer();
        ItemDisplay display = displayOf(event.getRightClicked());
        if (display == null) return;

        if (player.isSneaking() && mayChange(player, event.getRightClicked())) {
            display.setRotation(display.getYaw() + 45, 0);
            display.getWorld().playSound(display.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 0.4f, 1.6f);
            return;
        }
        ItemStack item = display.getItemStack();
        String earnedBy = TrophyItem.earnedBy(item);
        Component text = item.effectiveName();
        if (earnedBy != null) {
            text = Component.empty().append(text).append(Component.text(" - earned by " + earnedBy));
        }
        player.sendActionBar(text);
    }

    @EventHandler
    public void onPunch(PrePlayerAttackEntityEvent event) {
        Entity hitbox = event.getAttacked();
        if (!isHitbox(hitbox)) return;
        event.setCancelled(true);

        Player player = event.getPlayer();
        if (!player.isSneaking()) return;
        if (!mayChange(player, hitbox)) {
            player.sendActionBar(Component.text("This trophy belongs to someone else"));
            return;
        }
        ItemDisplay display = displayOf(hitbox);
        Location spot = hitbox.getLocation();
        // Removed before the item is given, so it can never be taken twice.
        hitbox.remove();
        if (display == null) return;
        ItemStack item = display.getItemStack();
        display.remove();
        player.getInventory().addItem(item).values().forEach(left -> spot.getWorld().dropItem(spot, left));
        spot.getWorld().playSound(spot, Sound.ENTITY_ITEM_PICKUP, 1f, 0.8f);
    }

    private static boolean mayChange(Player player, Entity hitbox) {
        return player.getUniqueId().toString().equals(
                hitbox.getPersistentDataContainer().get(OWNER, PersistentDataType.STRING)) || player.hasPermission(ADMIN);
    }

    private static boolean isHitbox(Entity entity) {
        return entity instanceof Interaction && entity.isValid() && entity.getPersistentDataContainer().has(DISPLAY);
    }

    private static ItemDisplay displayOf(Entity hitbox) {
        String id = hitbox.getPersistentDataContainer().get(DISPLAY, PersistentDataType.STRING);
        return Bukkit.getEntity(UUID.fromString(id)) instanceof ItemDisplay display ? display : null;
    }

    private static boolean isTrophy(ItemStack item) {
        return item != null && CustomItemRegistry.getInstance().fromItemStack(item)
                .filter(TrophyItem.class::isInstance).isPresent();
    }
}
