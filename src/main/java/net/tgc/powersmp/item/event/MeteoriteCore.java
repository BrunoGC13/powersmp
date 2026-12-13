package net.tgc.powersmp.item.event;

import net.tgc.powersmp.other.FontIcon;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** Only found in fallen meteors. Crafted into the {@link StarcallerStaff}. */
public class MeteoriteCore extends EventItem {
    public MeteoriteCore(Plugin plugin) {
        super(plugin, "meteorite_core", List.of(), Material.AMETHYST_SHARD, "minecraft:magma_cream",
                "<gold>Meteorite Core",
                List.of(
                        "Still warm from the fall.",
                        "Found in meteors that crash into the overworld."
                ), FontIcon.EPIC);
    }
}
