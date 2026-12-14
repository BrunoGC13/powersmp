package net.tgc.powersmp.menus.dialog;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationSystem;
import net.tgc.powersmp.civilization.war.WarManager;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Shows the running war, or possible opponents. Only the owner can decide, members can look. */
@SuppressWarnings("UnstableApiUsage")
public class WarDialog extends BasicDialog {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int SHOWN = 10;

    public WarDialog(CivilizationSystem civilizations, Civilization civ, Player viewer) {
        WarManager wars = civilizations.wars();
        boolean owner = civ.isOwner(viewer);
        long now = System.currentTimeMillis();
        setTitle(MM.deserialize("<red><bold>⚔ War"));
        setCloseableEsc(true);

        List<ActionButton> buttons = new ArrayList<>();
        Civilization enemy = civilizations.manager().get(civ.getEnemy());
        if (enemy != null) {
            boolean offered = civ.getPeaceOffers().contains(enemy.getKey());
            boolean waiting = enemy.getPeaceOffers().contains(civ.getKey());
            text("<white>" + civ.getName() + " <gray>Lv. " + civ.getLevel() + "  <red>against  <white>" + enemy.getName()
                    + " <gray>Lv. " + enemy.getLevel() + "<newline><gray>Enemies online: <white>" + enemy.getOnlineMembers().size()
                    + "<newline><gray>Ends in: <white>" + time(civ.getWarEnds() - now)
                    + (offered ? "<newline><green>The enemy offers peace!" : waiting ? "<newline><yellow>You offered peace. Waiting for the enemy." : ""));
            text("<gray>Place a siege cannon close to their chest to win their towers and treasury.");
            if (owner && !waiting) {
                buttons.add(CivilizationDialog.command(offered ? "<green>Accept peace" : "<green>Offer peace", "civ peace"));
            }
        } else if (wars.isProtected(civ)) {
            text("<gray>Your civilization is new. It can be in a war in <white>" + time(wars.getProtectedUntil(civ) - now) + "<gray>.");
        } else if (civ.getWarPauseUntil() > now) {
            text("<gray>Your civilization rests after its last war for <white>" + time(civ.getWarPauseUntil() - now) + "<gray>.");
        } else {
            text("<gray>In a war, the towers of both sides shoot the other side on sight. "
                    + "Chests cannot be moved, and nothing can be taken out of the treasury or storage.");
            List<Civilization> opponents = civilizations.manager().getAll().stream()
                    .filter(other -> wars.problem(civ, other) == null)
                    .sorted(Comparator.comparingInt(other -> Math.abs(other.getLevel() - civ.getLevel())))
                    .limit(SHOWN).toList();
            if (opponents.isEmpty()) {
                text("<yellow>There is nobody you could fight right now.");
            } else if (owner) {
                addInput(DialogInput.text("name", MM.deserialize("<yellow>Opponent")).maxLength(20).width(200).build());
                buttons.add(CivilizationDialog.template("<red>Declare war", "civ war $(name)"));
                for (Civilization other : opponents) {
                    buttons.add(CivilizationDialog.open("<red>" + other.getName() + " <gray>Lv. " + other.getLevel(),
                            new ConfirmDialog("Declare war on " + other.getName() + "?",
                                    other.getMembers().size() + " members, " + other.getOnlineMembers().size() + " online. "
                                            + "They are told at once.", "civ war " + other.getName(), "civ war")));
                }
            } else {
                text("<gray>Only the owner can declare war.");
            }
        }
        buttons.add(CivilizationDialog.command("<gray>Back", "civ info"));
        setType(DialogType.multiAction(buttons).columns(2).build());
    }

    private void text(String text) {
        addBody(DialogBody.plainMessage(MM.deserialize(text), 300));
    }

    private static String time(long millis) {
        long minutes = Math.max(0, millis) / 60_000 + 1;
        return minutes >= 60 ? minutes / 60 + " h " + minutes % 60 + " min" : minutes + " min";
    }
}
