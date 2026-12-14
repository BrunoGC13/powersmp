package net.tgc.powersmp.civilization.siege;

import net.tgc.powersmp.civilization.CivilizationItem;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** Crafted from 4 netherite blocks and an end crystal. The only thing that destroys a civilization's chest. */
public class SiegeCannonItem extends CivilizationItem {
    public SiegeCannonItem(Plugin plugin) {
        super(plugin, "siege_cannon", "<gradient:#ff9310:#c77dff>Siege Cannon", List.of(
                "Destroys the chest of a civilization.",
                "You take its towers and treasury.",
                "",
                "<yellow>Right-click <gray>the ground close to the chest",
                "and protect the cannon until it fires."));
    }
}
