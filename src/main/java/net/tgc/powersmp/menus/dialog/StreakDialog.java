package net.tgc.powersmp.menus.dialog;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.streak.LoginStreakManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("UnstableApiUsage")
public class StreakDialog extends BasicDialog {
    public static final Key CLAIM = Key.key("powersmp:streak/claim");
    private static final int UPCOMING = 4;
    private static final int WIDTH = 320;

    public StreakDialog(Player player, LoginStreakManager streaks) {
        MiniMessage mm = MiniMessage.miniMessage();
        int streak = streaks.getStreak(player);
        int waiting = streaks.getUnclaimed(player).size();

        setTitle(mm.deserialize("<gradient:#ffd54a:#ff6a00><bold>🔥 Login Streak</bold></gradient>"));
        setCloseableEsc(true);

        addBody(DialogBody.item(new ItemStack(waiting > 0 ? Material.CHEST : Material.BLAZE_POWDER))
                .showDecorations(false)
                .showTooltip(false)
                .description(DialogBody.plainMessage(mm.deserialize(
                        "<gray>Current: <gold><bold>" + streak + "</bold> days   <gray>Best: <white>"
                                + streaks.getBest(player))))
                .build());

        Component upcoming = mm.deserialize("<yellow><bold>Next rewards");
        int day = streak;
        for (int i = 0; i < UPCOMING; i++) {
            day = streaks.nextMilestone(day);
            upcoming = upcoming.append(mm.deserialize("<newline><gray>Day <white>" + day + "<gray>: "))
                    .append(streaks.preview(day));
        }
        addBody(DialogBody.plainMessage(upcoming, WIDTH));

        if (streaks.getGraceDays() > 0) {
            addBody(DialogBody.plainMessage(mm.deserialize("<dark_gray>Life happens: missing "
                    + (streaks.getGraceDays() == 1 ? "one day" : streaks.getGraceDays() + " days")
                    + " in a row does not break your streak."), WIDTH));
        }

        List<ActionButton> buttons = new ArrayList<>();
        if (waiting > 0) {
            buttons.add(new BasicActionButton()
                    .setTitle(mm.deserialize("<green><bold>Claim reward" + (waiting > 1 ? " (" + waiting + ")" : "")))
                    .setWidth(150)
                    .setAction(DialogAction.customClick(CLAIM, null))
                    .getButton());
        }
        buttons.add(new BasicActionButton().setTitle(mm.deserialize("<red>Close")).setWidth(150).getButton());
        setType(DialogType.multiAction(buttons).columns(1).build());
    }
}
