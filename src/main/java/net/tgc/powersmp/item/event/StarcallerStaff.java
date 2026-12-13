package net.tgc.powersmp.item.event;

import net.tgc.powersmp.ability.StarfallAbility;
import net.tgc.powersmp.other.FontIcon;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** Calls down a small meteor, made from Meteorite Cores. */
public class StarcallerStaff extends EventItem {
    public StarcallerStaff(Plugin plugin) {
        super(plugin, "starcaller_staff", List.of(new StarfallAbility()), Material.STICK, "minecraft:breeze_rod",
                "<gradient:#ffb347:#b06bff>Starcaller Staff</gradient>",
                List.of(
                        "The sky owes you a favour.",
                        "Point, and let it fall."
                ), FontIcon.LEGENDARY);
    }
}
