package net.tgc.powersmp.listener.dialogs;

import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.menus.dialog.SkillsDialog;
import net.tgc.powersmp.menus.dialog.StreakDialog;
import net.tgc.powersmp.streak.LoginStreakManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/** Handles the buttons of the skills and streak dialogs. */
@SuppressWarnings("UnstableApiUsage")
public class MenuDialogListener implements Listener {
    private final Main plugin;

    public MenuDialogListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(PlayerCustomClickEvent event) {
        if (!(event.getCommonConnection() instanceof PlayerGameConnection connection)) return;
        Player player = connection.getPlayer();
        Key key = event.getIdentifier();

        if (key.equals(SkillsDialog.OVERVIEW)) {
            new SkillsDialog(plugin, player).displayDialogTo(player);
        } else if (key.equals(StreakDialog.CLAIM)) {
            claim(player);
        } else {
            for (SkillsDialog.Entry entry : SkillsDialog.Entry.values()) {
                if (key.equals(entry.key())) new SkillsDialog(plugin, player, entry).displayDialogTo(player);
            }
        }
    }

    private void claim(Player player) {
        LoginStreakManager streaks = plugin.getLoginStreakManager();
        if (streaks.claim(player) == LoginStreakManager.ClaimResult.INVENTORY_FULL) {
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<red>Make some room in your inventory first. <gray>Your reward stays available in <white>/streak<gray>."));
            return;
        }
        if (!streaks.getUnclaimed(player).isEmpty()) new StreakDialog(player, streaks).displayDialogTo(player);
    }
}
