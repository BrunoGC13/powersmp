package net.tgc.powersmp.menus.dialog;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationLifecycle;
import net.tgc.powersmp.civilization.CivilizationSettings;
import net.tgc.powersmp.civilization.CivilizationSystem;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Opens with a right-click on the chest. Strangers only see the public part. */
@SuppressWarnings("UnstableApiUsage")
public class CivilizationDialog extends BasicDialog {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int WIDTH = 300;
    private static final int BAR = 30;

    public CivilizationDialog(CivilizationSystem civilizations, Civilization civ, Player viewer) {
        CivilizationSettings settings = civilizations.manager().getSettings();
        boolean member = civ.isMember(viewer);
        setTitle(MM.deserialize("<gradient:#fff0a0:#f0b52c><bold>" + civ.getName() + "</bold></gradient>"));
        setCloseableEsc(true);

        int filled = Math.min(BAR, civ.getXp() * BAR / settings.xpPerLevel);
        text("<yellow>Level " + civ.getLevel() + "  <gold>" + "|".repeat(filled) + "<dark_gray>" + "|".repeat(BAR - filled)
                + " <white>" + civ.getXp() + "/" + settings.xpPerLevel + " XP"
                + "<newline><gray>Every level or skill level of a member gives 1 XP.");

        Civilization enemy = civilizations.manager().get(civ.getEnemy());
        if (enemy != null) {
            long hours = Math.max(0, civ.getWarEnds() - System.currentTimeMillis()) / 3_600_000L + 1;
            text("<red>⚔ At war with " + enemy.getName() + " <gray>for up to " + hours + " more hours");
        }
        text("<gray>Owner: <white>" + CivilizationLifecycle.nameOf(civ.getOwner())
                + "<newline><gray>Members (" + civ.getMembers().size() + "/" + settings.maxMembers + "): " + members(civ));

        List<ActionButton> buttons = new ArrayList<>();
        if (member) {
            text("<gray>Treasury: <gold>" + (long) civ.getTreasury() + " coins"
                    + "<newline><gray>Towers: <white>" + civ.getTowers().size() + "/" + settings.towerSlotsAt(civ.getLevel())
                    + (civ.isGuarded() ? " <red>shoot every stranger" : " <gray>shoot enemies only")
                    + "<newline><gray>Land: <white>" + (civ.isPlaced() ? civ.getRadius() + " blocks around the chest" : "<red>none, place the chest"));
            addInput(DialogInput.text("coins", MM.deserialize("<gold>Coins for the treasury")).maxLength(9).width(150).build());
            buttons.add(template("<gold>Deposit", "civ deposit $(coins)"));
            if (civ.isOwner(viewer)) buttons.add(template("<gold>Withdraw", "civ withdraw $(coins)"));
            buttons.add(command("<aqua>Towers", "civ towers"));
            int requests = civ.isOwner(viewer) ? civ.getRequests().size() : 0;
            buttons.add(command("<aqua>Members" + (requests > 0 ? " <green>(" + requests + " new)" : ""), "civ members"));
            buttons.add(command("<red>War", "civ war"));
        }
        if (civ.isOwner(viewer)) {
            if (!civ.isPlaced()) buttons.add(command("<yellow>Get the chest", "civ chest"));
            buttons.add(command(civ.isGuarded() ? "<yellow>Shoot enemies only" : "<red>Shoot all strangers", "civ guard"));
        }
        buttons.add(close());
        setType(DialogType.multiAction(buttons).columns(2).build());
    }

    private void text(String text) {
        addBody(DialogBody.plainMessage(MM.deserialize(text), WIDTH));
    }

    static ActionButton command(String title, String command) {
        return new BasicActionButton().setTitle(MM.deserialize(title)).setWidth(140)
                .setAction(DialogAction.staticAction(ClickEvent.runCommand("/" + command))).getButton();
    }

    /** Runs a command with the text a player typed, such as "civ join $(name)". */
    static ActionButton template(String title, String command) {
        return new BasicActionButton().setTitle(MM.deserialize(title)).setWidth(140)
                .setAction(DialogAction.commandTemplate(command)).getButton();
    }

    static ActionButton open(String title, BasicDialog dialog) {
        return new BasicActionButton().setTitle(MM.deserialize(title)).setWidth(140)
                .setAction(DialogAction.staticAction(ClickEvent.showDialog(dialog.getDialog()))).getButton();
    }

    static ActionButton close() {
        return new BasicActionButton().setTitle(MM.deserialize("<red>Close")).setWidth(140).getButton();
    }

    private static String members(Civilization civ) {
        return civ.getMembers().stream()
                .map(id -> (Bukkit.getPlayer(id) != null ? "<green>" : "<dark_gray>") + CivilizationLifecycle.nameOf(id))
                .collect(Collectors.joining("<gray>, "));
    }
}
