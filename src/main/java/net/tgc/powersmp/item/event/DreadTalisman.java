package net.tgc.powersmp.item.event;

import net.tgc.powersmp.ability.DreadShroudAbility;
import net.tgc.powersmp.other.FontIcon;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** An escape tool, made from Dread Shards. */
public class DreadTalisman extends EventItem {
    public DreadTalisman(Plugin plugin) {
        super(plugin, "dread_talisman", List.of(new DreadShroudAbility()), Material.AMETHYST_SHARD, "minecraft:ender_eye",
                "<dark_red>Dread Talisman",
                List.of(
                        "You were the prey once.",
                        "Now you decide when you are seen."
                ), FontIcon.LEGENDARY);
    }
}
