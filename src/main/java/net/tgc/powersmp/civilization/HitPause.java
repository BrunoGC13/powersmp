package net.tgc.powersmp.civilization;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Limits how fast a player can hit towers and cannons, so clicking faster does not help. */
public final class HitPause {
    private static final long MILLIS = 450;
    private final Map<UUID, Long> last = new HashMap<>();

    public boolean mayHit(Player player) {
        long now = System.currentTimeMillis();
        Long before = last.get(player.getUniqueId());
        if (before != null && now - before < MILLIS) return false;
        last.put(player.getUniqueId(), now);
        return true;
    }

    public void forget(Player player) {
        last.remove(player.getUniqueId());
    }
}
