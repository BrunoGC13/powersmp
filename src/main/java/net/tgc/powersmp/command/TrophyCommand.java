package net.tgc.powersmp.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.menus.dialog.TrophyDialog;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

@SuppressWarnings("UnstableApiUsage")
public class TrophyCommand implements BasicCommand {
    private final Main plugin;

    public TrophyCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        if (!(source.getSender() instanceof Player player)) return;
        if (!plugin.getTrophyManager().isEnabled()) {
            player.sendRichMessage("<red>Trophies are turned off.");
            return;
        }
        new TrophyDialog(player, plugin.getTrophyManager()).displayDialogTo(player);
    }

    @Override
    public @Nullable String permission() {
        return "powersmp.commands.trophies";
    }
}
