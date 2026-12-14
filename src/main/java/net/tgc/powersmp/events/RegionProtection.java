package net.tgc.powersmp.events;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/** WorldGuard checks that also work when WorldGuard is not installed. */
public final class RegionProtection {
    private RegionProtection() {}

    public static boolean isPvpDenied(Location location) {
        return isAvailable() && Hook.isPvpDenied(location);
    }

    public static boolean isInRegion(Location location) {
        return isAvailable() && Hook.isInRegion(location);
    }

    public static boolean canBuild(Player player, Location location) {
        return !isAvailable() || Hook.canBuild(player, location);
    }

    private static boolean isAvailable() {
        return Bukkit.getPluginManager().isPluginEnabled("WorldGuard");
    }

    // Separate class, so WorldGuard classes are only loaded when the plugin exists.
    private static final class Hook {
        static boolean isPvpDenied(Location location) {
            return WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery()
                    .queryState(BukkitAdapter.adapt(location), null, Flags.PVP) == StateFlag.State.DENY;
        }

        static boolean canBuild(Player player, Location location) {
            LocalPlayer localPlayer = WorldGuardPlugin.inst().wrapPlayer(player);
            return WorldGuard.getInstance().getPlatform().getSessionManager().hasBypass(localPlayer, localPlayer.getWorld())
                    || WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery()
                    .testState(BukkitAdapter.adapt(location), localPlayer, Flags.BUILD);
        }

        static boolean isInRegion(Location location) {
            return WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery()
                    .getApplicableRegions(BukkitAdapter.adapt(location)).size() > 0;
        }
    }
}
