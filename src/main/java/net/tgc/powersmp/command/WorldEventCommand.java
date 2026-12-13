package net.tgc.powersmp.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.events.WorldEventManager;
import org.bukkit.command.CommandSender;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

@SuppressWarnings("UnstableApiUsage")
public class WorldEventCommand implements BasicCommand {
    private final Main plugin;

    public WorldEventCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        WorldEventManager events = plugin.getWorldEventManager();

        switch (args.length == 0 ? "" : args[0].toLowerCase()) {
            case "start" -> {
                if (args.length < 2 || !events.getEventIds().contains(args[1].toLowerCase())) {
                    sender.sendRichMessage("<red>Choose an event: <gray>" + String.join(", ", events.getEventIds()));
                } else if (events.begin(args[1].toLowerCase())) {
                    sender.sendRichMessage("<green>The event is starting.");
                } else {
                    sender.sendRichMessage("<red>It cannot start now. <gray>Either an event is already running, or no "
                            + "player fits its rules (see events.yml).");
                }
            }
            case "stop" -> sender.sendRichMessage(events.cancel()
                    ? "<green>The event was stopped." : "<red>No event is running.");
            case "status" -> sender.sendRichMessage("<gray>" + events.status());
            case "reload" -> {
                events.reload();
                sender.sendRichMessage("<green>events.yml reloaded. <gray>A running event keeps its old settings.");
            }
            default -> sender.sendRichMessage("<red>Usage: /worldevent <start|stop|status|reload> [event]");
        }
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        if (args.length <= 1) {
            String typed = args.length == 0 ? "" : args[0].toLowerCase();
            return List.of("start", "stop", "status", "reload").stream().filter(s -> s.startsWith(typed)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("start")) {
            return plugin.getWorldEventManager().getEventIds().stream()
                    .filter(id -> id.startsWith(args[1].toLowerCase())).toList();
        }
        return List.of();
    }

    @Override
    public @Nullable String permission() {
        return "powersmp.worldevent.admin";
    }
}
