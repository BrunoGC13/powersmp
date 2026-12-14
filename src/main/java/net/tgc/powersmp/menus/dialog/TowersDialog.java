package net.tgc.powersmp.menus.dialog;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.api.item.CustomItemRegistry;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationSettings;
import net.tgc.powersmp.civilization.CivilizationSystem;
import net.tgc.powersmp.civilization.defense.TowerType;
import net.tgc.powersmp.civilization.defense.TowerTypes;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** All tower types with their values. The owner can buy them and take stored ones. */
@SuppressWarnings("UnstableApiUsage")
public class TowersDialog extends BasicDialog {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    public TowersDialog(CivilizationSystem civilizations, Civilization civ, Player viewer) {
        CivilizationSettings settings = civilizations.manager().getSettings();
        setTitle(MM.deserialize("<aqua><bold>Towers of " + civ.getName()));
        setCloseableEsc(true);
        addBody(DialogBody.plainMessage(MM.deserialize("<gray>Standing: <white>" + civ.getTowers().size() + "/"
                + settings.towerSlotsAt(civ.getLevel()) + "   <gray>Treasury: <gold>" + (long) civ.getTreasury() + " coins"), 300));

        List<ActionButton> buttons = new ArrayList<>();
        for (TowerType type : TowerTypes.all()) {
            int stored = civ.getStoredTowers().getOrDefault(type.id(), 0);
            addBody(DialogBody.item(CustomItemRegistry.getInstance().createItemStack(new NamespacedKey("powersmp", "tower_" + type.id())))
                    .showDecorations(false)
                    .showTooltip(false)
                    .description(DialogBody.plainMessage(MM.deserialize(type.displayName() + " <gold>" + price(settings, type) + " coins"
                            + "<newline><gray>" + type.description()
                            + "<newline><gray>Range <white>" + (int) settings.tower(type.id(), "range", 20)
                            + " <gray>Damage <white>" + (int) settings.tower(type.id(), "damage", 3)
                            + " <gray>Every <white>" + settings.tower(type.id(), "cooldown", 3) + "s"
                            + (stored > 0 ? "<newline><green>" + stored + " in the storage" : "")), 240))
                    .build());
            if (!civ.isOwner(viewer)) continue;
            buttons.add(CivilizationDialog.command("<gold>Buy " + type.displayName(), "civ buytower " + type.id()));
            if (stored > 0) buttons.add(CivilizationDialog.command("<green>Take " + type.displayName(), "civ taketower " + type.id()));
        }
        buttons.add(CivilizationDialog.command("<gray>Back", "civ info"));
        setType(DialogType.multiAction(buttons).columns(2).build());
    }

    private static long price(CivilizationSettings settings, TowerType type) {
        return (long) settings.tower(type.id(), "price", 10_000);
    }
}
