package net.tgc.powersmp.civilization.defense;

import net.tgc.powersmp.Main;
import net.tgc.powersmp.civilization.Civilization;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.List;

/**
 * A kind of tower. Price, health, range, cooldown and damage come from civilization_settings.yml,
 * a type only decides how a shot works. New types are added to {@link TowerTypes}.
 */
public abstract class TowerType {
    /** Everything a tower needs to know to shoot. All enemies in sight of the civilization are included. */
    public record Shot(Main plugin, Civilization civ, Location from, Player target, List<Player> enemies, double damage) {}

    private final String id;
    private final String name;
    private final String description;

    protected TowerType(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    public abstract void shoot(Shot shot);

    public String id() { return id; }
    public String displayName() { return name; }
    public String description() { return description; }

    public NamespacedKey itemKey(Plugin plugin) {
        return new NamespacedKey(plugin, "tower_" + id);
    }
}
