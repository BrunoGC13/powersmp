package net.tgc.powersmp.civilization;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.event.entity.DamageEntityEvent;
import com.sk89q.worldguard.bukkit.event.entity.UseEntityEvent;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

/** Protects the land of civilizations with WorldGuard regions named civ_&lt;name&gt;. */
public final class CivilizationClaims {
    public enum Result { OK, OVERLAP, UNAVAILABLE }

    private CivilizationClaims() {}

    /** Claims a square of land. Nothing changes unless the result is OK. */
    static Result claim(Civilization civ, World world, int x, int z, int radius) {
        return isAvailable() ? Hook.claim(civ, world, x, z, radius) : Result.UNAVAILABLE;
    }

    static void release(Civilization civ) {
        World world = civ.getWorldName() == null ? null : Bukkit.getWorld(civ.getWorldName());
        if (world != null && isAvailable()) Hook.release(civ, world);
    }

    /** Towers and siege cannons can be hit on protected land, without a warning from WorldGuard. */
    static void allowHittingModels(Plugin plugin) {
        if (isAvailable()) Bukkit.getPluginManager().registerEvents(new ModelHits(), plugin);
    }

    /** Copies the current members into the region. */
    static void syncMembers(Civilization civ) {
        World world = civ.isPlaced() ? Bukkit.getWorld(civ.getWorldName()) : null;
        if (world != null && isAvailable()) Hook.syncMembers(civ, world);
    }

    private static boolean isAvailable() {
        return Bukkit.getPluginManager().isPluginEnabled("WorldGuard");
    }

    private static final class ModelHits implements Listener {
        @EventHandler(priority = EventPriority.LOWEST)
        public void onDamage(DamageEntityEvent event) {
            if (StandingModel.isHitbox(event.getEntity())) event.setAllowed(true);
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onUse(UseEntityEvent event) {
            if (StandingModel.isHitbox(event.getEntity())) event.setAllowed(true);
        }
    }

    // Separate class, so WorldGuard classes are only loaded when the plugin exists.
    private static final class Hook {
        static Result claim(Civilization civ, World world, int x, int z, int radius) {
            RegionManager regions = regions(world);
            if (regions == null) return Result.UNAVAILABLE;

            ProtectedRegion region = new ProtectedCuboidRegion(id(civ),
                    BlockVector3.at(x - radius, world.getMinHeight(), z - radius),
                    BlockVector3.at(x + radius, world.getMaxHeight() - 1, z + radius));
            boolean overlaps = regions.getApplicableRegions(region).getRegions().stream()
                    .anyMatch(other -> !other.getId().equals(region.getId())
                            && !other.getId().equals(ProtectedRegion.GLOBAL_REGION));
            if (overlaps) return Result.OVERLAP;

            // Keeps flags that an admin has set on this land.
            ProtectedRegion before = regions.getRegion(region.getId());
            if (before != null) region.copyFrom(before);
            setMembers(civ, region);
            regions.addRegion(region);
            return Result.OK;
        }

        static void release(Civilization civ, World world) {
            RegionManager regions = regions(world);
            if (regions != null) regions.removeRegion(id(civ));
        }

        static void syncMembers(Civilization civ, World world) {
            RegionManager regions = regions(world);
            ProtectedRegion region = regions == null ? null : regions.getRegion(id(civ));
            if (region != null) setMembers(civ, region);
        }

        private static void setMembers(Civilization civ, ProtectedRegion region) {
            region.getMembers().clear();
            region.getOwners().clear();
            region.getOwners().addPlayer(civ.getOwner());
            civ.getMembers().forEach(region.getMembers()::addPlayer);
        }

        private static RegionManager regions(World world) {
            return WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(world));
        }

        private static String id(Civilization civ) {
            return "civ_" + civ.getKey();
        }
    }
}
