package net.tgc.powersmp.menus.dialog;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.minimessage.MiniMessage;

/** Asks before something that cannot easily be undone. Both answers run a command. */
@SuppressWarnings("UnstableApiUsage")
public class ConfirmDialog extends BasicDialog {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    public ConfirmDialog(String question, String details, String yes, String no) {
        setTitle(MM.deserialize("<red><bold>" + question));
        setCloseableEsc(true);
        addBody(DialogBody.plainMessage(MM.deserialize("<gray>" + details), 260));
        setType(DialogType.confirmation(CivilizationDialog.command("<red>Yes", yes), CivilizationDialog.command("<green>No", no)));
    }
}
