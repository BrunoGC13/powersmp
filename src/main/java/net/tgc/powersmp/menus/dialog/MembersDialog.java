package net.tgc.powersmp.menus.dialog;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationLifecycle;
import net.tgc.powersmp.civilization.CivilizationSystem;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** All members. The owner answers requests here and clicks a member to manage them. */
@SuppressWarnings("UnstableApiUsage")
public class MembersDialog extends BasicDialog {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int REQUESTS = 5;

    public MembersDialog(CivilizationSystem civilizations, Civilization civ, Player viewer) {
        boolean owner = civ.isOwner(viewer);
        setTitle(MM.deserialize("<aqua><bold>Members of " + civ.getName()));
        setCloseableEsc(true);

        StringBuilder text = new StringBuilder("<gray>" + civ.getMembers().size() + "/"
                + civilizations.manager().getSettings().maxMembers + " members");
        for (UUID id : civ.getMembers()) {
            text.append("<newline>").append(Bukkit.getPlayer(id) != null ? "<green>" : "<dark_gray>")
                    .append(CivilizationLifecycle.nameOf(id)).append(id.equals(civ.getOwner()) ? " <gold>Owner" : "");
        }
        if (owner && civ.getRequests().size() > REQUESTS) {
            text.append("<newline><newline><yellow>").append(civ.getRequests().size() - REQUESTS).append(" more requests follow after these.");
        }
        addBody(DialogBody.plainMessage(MM.deserialize(text.toString()), 300));

        List<ActionButton> buttons = new ArrayList<>();
        if (owner) {
            for (UUID id : civ.getRequests().stream().limit(REQUESTS).toList()) {
                String name = CivilizationLifecycle.nameOf(id);
                buttons.add(CivilizationDialog.command("<green>Accept " + name, "civ accept " + name));
                buttons.add(CivilizationDialog.command("<red>Deny " + name, "civ deny " + name));
            }
            for (UUID id : civ.getMembers()) {
                if (id.equals(civ.getOwner())) continue;
                String name = CivilizationLifecycle.nameOf(id);
                buttons.add(CivilizationDialog.open("<white>Manage " + name, manage(name)));
            }
            buttons.add(CivilizationDialog.open("<dark_red>Disband", new ConfirmDialog("Disband " + civ.getName() + "?",
                    "Your civilization ends forever. You keep its treasury and towers.", "civ disband confirm", "civ members")));
        } else {
            buttons.add(CivilizationDialog.open("<red>Leave", new ConfirmDialog("Leave " + civ.getName() + "?",
                    "You can only come back if the owner accepts you again.", "civ leave", "civ members")));
        }
        buttons.add(CivilizationDialog.command("<gray>Back", "civ info"));
        setType(DialogType.multiAction(buttons).columns(2).build());
    }

    private static BasicDialog manage(String name) {
        BasicDialog dialog = new BasicDialog();
        dialog.setTitle(MM.deserialize("<aqua><bold>" + name));
        dialog.setCloseableEsc(true);
        dialog.setType(DialogType.multiAction(List.of(
                CivilizationDialog.open("<gold>Make owner", new ConfirmDialog("Make " + name + " the owner?",
                        "You become a normal member. Only " + name + " can change it back.", "civ transfer " + name, "civ members")),
                CivilizationDialog.open("<red>Remove", new ConfirmDialog("Remove " + name + "?",
                        name + " loses access to your land.", "civ kick " + name, "civ members")),
                CivilizationDialog.command("<gray>Back", "civ members"))).columns(1).build());
        return dialog;
    }
}
