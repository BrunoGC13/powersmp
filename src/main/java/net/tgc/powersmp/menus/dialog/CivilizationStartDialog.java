package net.tgc.powersmp.menus.dialog;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationManager;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** For players without a civilization: found one or ask to join one. */
@SuppressWarnings("UnstableApiUsage")
public class CivilizationStartDialog extends BasicDialog {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int SHOWN = 10;

    public CivilizationStartDialog(CivilizationManager manager, Player viewer) {
        setTitle(MM.deserialize("<gradient:#fff0a0:#f0b52c><bold>Civilizations</bold></gradient>"));
        setCloseableEsc(true);
        addBody(DialogBody.plainMessage(MM.deserialize(
                "<gray>Found your own for <gold>" + manager.getSettings().foundingCost + " coins<gray>. Its chest appears where you stand,"
                        + " at least <white>" + manager.getSettings().distanceFromSpawn + " blocks <gray>from spawn."
                        + "<newline><newline>Or ask to join one. Its owner decides."), 300));
        // Both buttons below use this name.
        addInput(DialogInput.text("name", MM.deserialize("<yellow>Name of the civilization")).maxLength(20).width(200).build());

        List<ActionButton> buttons = new ArrayList<>();
        buttons.add(CivilizationDialog.template("<gold>Found it", "civ create $(name)"));
        buttons.add(CivilizationDialog.template("<green>Ask to join it", "civ join $(name)"));
        for (Civilization civ : manager.strongest(SHOWN)) {
            boolean asked = civ.getRequests().contains(viewer.getUniqueId());
            buttons.add(CivilizationDialog.command((asked ? "<dark_gray>Asked: " : "<green>Join ") + civ.getName()
                            + " <gray>Lv. " + civ.getLevel(), "civ join " + civ.getName()));
        }
        buttons.add(CivilizationDialog.close());
        setType(DialogType.multiAction(buttons).columns(2).build());
    }
}
