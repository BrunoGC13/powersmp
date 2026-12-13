package net.tgc.powersmp.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.menus.dialog.StreakDialog;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

@SuppressWarnings("UnstableApiUsage")
public class StreakCommand implements BasicCommand {
    private final Main plugin;

    public StreakCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        if (!(source.getSender() instanceof Player player)) return;
        if (!plugin.getLoginStreakManager().isEnabled()) {
            player.sendRichMessage("<red>Login streaks are turned off.");
            return;
        }
        new StreakDialog(player, plugin.getLoginStreakManager()).displayDialogTo(player);
    }

    @Override
    public @Nullable String permission() {
        return "powersmp.commands.streak";
    }
}
