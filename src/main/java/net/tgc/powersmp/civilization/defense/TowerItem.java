package net.tgc.powersmp.civilization.defense;

import net.tgc.powersmp.civilization.CivilizationItem;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** A tower that can be placed on the land of a civilization. */
public class TowerItem extends CivilizationItem {
    private final TowerType type;

    public TowerItem(Plugin plugin, TowerType type) {
        super(plugin, "tower_" + type.id(), type.displayName(), List.of(
                type.description(), "", "<yellow>Right-click <gray>the ground on your civilization's land."));
        this.type = type;
    }

    TowerType type() {
        return type;
    }
}
