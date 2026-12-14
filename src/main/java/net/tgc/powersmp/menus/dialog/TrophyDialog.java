package net.tgc.powersmp.menus.dialog;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.trophy.Trophy;
import net.tgc.powersmp.trophy.TrophyItem;
import net.tgc.powersmp.trophy.TrophyManager;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** Progress towards every trophy and the bonuses earned so far. */
@SuppressWarnings("UnstableApiUsage")
public class TrophyDialog extends BasicDialog {
    private static final int WIDTH = 240;
    private static final int BAR = 20;

    public TrophyDialog(Player player, TrophyManager trophies) {
        MiniMessage mm = MiniMessage.miniMessage();
        setTitle(mm.deserialize("<gradient:#fff0a0:#f0b52c><bold>🏆 Trophies</bold></gradient>"));
        setCloseableEsc(true);

        addBody(DialogBody.plainMessage(mm.deserialize(
                "<red>⚔ +" + percent(trophies.getDamageBonus(player)) + " <gray>weapon damage from player kills"
                        + "<newline><aqua>🛡 " + percent(trophies.getProtection(player)) + " less <gray>damage from monsters"
                        + "<newline><dark_gray>Every kill helps, but each one a little less."), WIDTH + 60));

        for (String track : trophies.getActiveTracks()) {
            List<TrophyItem> items = trophies.getTrophies(track);
            if (items.isEmpty()) continue;

            int kills = trophies.getKills(player, track);
            Trophy next = trophies.next(player, track);
            // Shows the next trophy to look forward to, or the best one when all are earned.
            TrophyItem shown = items.stream().filter(item -> item.trophy() == next).findFirst().orElse(items.getLast());
            long earned = items.stream().filter(item -> item.trophy().kills() <= kills).count();

            String progress = next == null
                    ? "<green>All " + items.size() + " trophies earned <gray>(" + kills + " kills)"
                    : bar(kills, next.kills()) + " <white>" + kills + "/" + next.kills()
                    + "   <dark_gray>" + earned + " of " + items.size() + " earned";
            addBody(DialogBody.item(shown.buildItem())
                    .showDecorations(false)
                    .showTooltip(true)
                    .description(DialogBody.plainMessage(mm.deserialize(
                            shown.trophy().name() + "<newline><reset><gray>"
                                    + (track.equals(TrophyManager.PLAYERS) ? "Players: " : "Boss: ") + progress), WIDTH))
                    .build());
        }
        setType(DialogType.multiAction(List.of(
                new BasicActionButton().setTitle(mm.deserialize("<red>Close")).setWidth(150).getButton())).columns(1).build());
    }

    private static String bar(int value, int goal) {
        int filled = Math.min(BAR, value * BAR / Math.max(1, goal));
        return "<gold>" + "|".repeat(filled) + "<dark_gray>" + "|".repeat(BAR - filled);
    }

    private static String percent(double value) {
        return String.format(Locale.ENGLISH, "%.1f%%", value * 100);
    }
}
