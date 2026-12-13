package net.tgc.powersmp.item.event;

import net.tgc.powersmp.other.FontIcon;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** Only earned by surviving a hunt. Crafted into the {@link DreadTalisman}. */
public class DreadShard extends EventItem {
    public DreadShard(Plugin plugin) {
        super(plugin, "dread_shard", List.of(), Material.AMETHYST_SHARD, "minecraft:echo_shard",
                "<dark_red>Dread Shard",
                List.of(
                        "Fear, hardened into crystal.",
                        "Only those who survive The Hunt carry one."
                ), FontIcon.EPIC);
    }
}
