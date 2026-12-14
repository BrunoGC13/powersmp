package net.tgc.powersmp.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.CivilizationLifecycle;
import net.tgc.powersmp.civilization.CivilizationManager;
import net.tgc.powersmp.civilization.CivilizationSystem;
import net.tgc.powersmp.civilization.defense.TowerTypes;
import net.tgc.powersmp.menus.dialog.CivilizationDialog;
import net.tgc.powersmp.menus.dialog.CivilizationStartDialog;
import net.tgc.powersmp.menus.dialog.MembersDialog;
import net.tgc.powersmp.menus.dialog.TowersDialog;
import net.tgc.powersmp.menus.dialog.WarDialog;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

import static net.tgc.powersmp.civilization.CivilizationManager.tell;
import static net.tgc.powersmp.civilization.CivilizationManager.tellAll;

/** /civilization. Every subcommand is one entry in the constructor. */
public class CivilizationCommand implements BasicCommand {
    private static final String PERMISSION = "powersmp.commands.civilization";
    private static final String ADMIN = "powersmp.command.civilization.admin";

    /** Who may use a subcommand. */
    private enum Role { ANYONE, MEMBER, OWNER }

    /** The civilization is the one of the player, and null for ANYONE if they have none. */
    private interface Action {
        void run(Player player, Civilization civ, String[] args);
    }

    private record Sub(Role role, String usage, String help, Action action,
                       BiFunction<Civilization, Player, Collection<String>> suggestions) {
        int arguments() {
            return usage.isEmpty() || usage.startsWith("[") ? 0 : 1; // [optional]
        }
    }

    private final Main plugin;
    private final CivilizationSystem civilizations;
    private final CivilizationManager manager;
    private final Map<String, Sub> subs = new LinkedHashMap<>();

    public CivilizationCommand(Main plugin) {
        this.plugin = plugin;
        this.civilizations = plugin.getCivilizations();
        this.manager = civilizations.manager();

        add("create", Role.ANYONE, "<name>", "Found a civilization", this::create, (civ, player) -> List.of("<name>"));
        add("join", Role.ANYONE, "<name>", "Ask to join", this::join, (civ, player) -> names());
        add("list", Role.ANYONE, "", "Show all civilizations", this::list, null);
        add("info", Role.ANYONE, "", "Open the menu", this::info, null);
        add("deposit", Role.MEMBER, "<coins>", "Put coins into the treasury", this::deposit, null);
        add("leave", Role.MEMBER, "", "Leave your civilization", this::leave, null);
        add("members", Role.MEMBER, "", "Show and manage members", (player, civ, args) ->
                new MembersDialog(civilizations, civ, player).displayDialogTo(player), null);
        add("help", Role.ANYONE, "", "Show all commands", (player, civ, args) -> help(player, civ), null);
        add("accept", Role.OWNER, "<player>", "Let someone join", this::accept, (civ, player) -> namesOf(civ.getRequests()));
        add("deny", Role.OWNER, "<player>", "Refuse a request", this::deny, (civ, player) -> namesOf(civ.getRequests()));
        add("kick", Role.OWNER, "<player>", "Remove a member", this::kick, (civ, player) -> namesOf(civ.getMembers()));
        add("transfer", Role.OWNER, "<player>", "Make a member the owner", this::transfer, (civ, player) -> namesOf(civ.getMembers()));
        add("withdraw", Role.OWNER, "<coins>", "Take coins from the treasury", this::withdraw, null);
        add("towers", Role.MEMBER, "", "Show and buy towers", (player, civ, args) ->
                new TowersDialog(civilizations, civ, player).displayDialogTo(player), null);
        add("buytower", Role.OWNER, "<type>", "Buy a tower from the treasury", this::buyTower, (civ, player) -> towerTypes());
        add("taketower", Role.OWNER, "<type>", "Take a tower from the storage", this::takeTower,
                (civ, player) -> civ.getStoredTowers().keySet());
        add("guard", Role.OWNER, "", "Towers shoot every stranger, or only enemies", this::guard, null);
        add("chest", Role.OWNER, "", "Get a lost chest back", this::chest, null);
        add("war", Role.MEMBER, "[name]", "Open the war menu, or declare war", this::war, (civ, player) -> names());
        add("peace", Role.OWNER, "", "Offer or accept peace", (player, civ, args) -> {
            if (civ.isAtWar()) civilizations.wars().offerPeace(civ);
            else fail(player, "You are not at war.");
        }, null);
        add("disband", Role.OWNER, "confirm", "End your civilization", this::disband, (civ, player) -> List.of("confirm"));
    }

    private void add(String name, Role role, String usage, String help, Action action,
                     BiFunction<Civilization, Player, Collection<String>> suggestions) {
        subs.put(name, new Sub(role, usage, help, action, suggestions));
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        if (args.length == 3 && args[0].equalsIgnoreCase("admin") && args[1].equalsIgnoreCase("disband")
                && sender.hasPermission(ADMIN)) {
            adminDisband(sender, args[2]);
            return;
        }
        if (!(source.getExecutor() instanceof Player player)) {
            sender.sendRichMessage("<red>Only players can use this command!");
            return;
        }
        Civilization civ = manager.of(player);
        if (args.length == 0) {
            info(player, civ, args);
            return;
        }
        Sub sub = subs.get(args[0].toLowerCase(Locale.ROOT));
        if (sub == null) {
            help(player, civ);
        } else if (sub.role() != Role.ANYONE && civ == null) {
            fail(player, "You are not in a civilization.");
        } else if (sub.role() == Role.OWNER && !civ.isOwner(player)) {
            fail(player, "Only the owner can do this.");
        } else if (args.length - 1 < sub.arguments()) {
            tell(player, "Usage: <yellow>/civ " + args[0].toLowerCase(Locale.ROOT) + " " + sub.usage());
        } else {
            sub.action().run(player, civ, args);
        }
    }

    private void help(Player player, Civilization civ) {
        tell(player, "<yellow><bold>Commands");
        subs.forEach((name, sub) -> {
            if (!mayUse(player, civ, sub)) return;
            player.sendRichMessage("<yellow>/civ " + name + (sub.usage().isEmpty() ? "" : " " + sub.usage())
                    + " <dark_gray>- <gray>" + sub.help());
        });
    }

    private static boolean mayUse(Player player, Civilization civ, Sub sub) {
        return switch (sub.role()) {
            case ANYONE -> true;
            case MEMBER -> civ != null;
            case OWNER -> civ != null && civ.isOwner(player);
        };
    }

    // ── For everyone ─────────────────────────────────────────────────────────

    private void create(Player player, Civilization civ, String[] args) {
        if (!player.hasPermission("powersmp.command.civilization.create")) {
            fail(player, "You are not allowed to found a civilization.");
            return;
        }
        String problem = civilizations.lifecycle().found(player, args[1]);
        if (problem != null) {
            fail(player, problem);
            return;
        }
        tell(player, "Right-click the <yellow>chest <white>to see everything. If it is destroyed by a siege cannon, your civilization falls!");
    }

    private void join(Player player, Civilization civ, String[] args) {
        Civilization target = manager.get(args[1]);
        if (!player.hasPermission("powersmp.command.civilization.join")) {
            fail(player, "You are not allowed to join a civilization.");
        } else if (civ != null) {
            fail(player, "You are already in a civilization.");
        } else if (target == null) {
            fail(player, "There is no civilization with this name.");
        } else if (!target.getRequests().add(player.getUniqueId())) {
            fail(player, "You already asked. Wait until the owner answers.");
        } else {
            manager.changed(target);
            tell(player, "You asked to join <yellow>" + target.getName() + "<white>.");
            Player owner = Bukkit.getPlayer(target.getOwner());
            if (owner != null) {
                tell(owner, "<yellow>" + player.getName() + " <white>wants to join. <click:run_command:'/civ accept "
                        + player.getName() + "'><green>[Accept]</green></click> <click:run_command:'/civ deny "
                        + player.getName() + "'><red>[Deny]</red></click>");
            }
        }
    }

    private void list(Player player, Civilization civ, String[] args) {
        if (manager.getAll().isEmpty()) {
            tell(player, "There are no civilizations yet.");
            return;
        }
        tell(player, "<yellow><bold>Strongest civilizations");
        manager.strongest(10).forEach(one -> player.sendRichMessage("<yellow>" + one.getName() + " <gray>Level " + one.getLevel() + ", "
                        + one.getMembers().size() + " members" + (one.isAtWar() ? " <red>⚔ at war" : "")));
    }

    private void info(Player player, Civilization civ, String[] args) {
        if (civ == null) new CivilizationStartDialog(manager, player).displayDialogTo(player);
        else new CivilizationDialog(civilizations, civ, player).displayDialogTo(player);
    }

    // ── For members ──────────────────────────────────────────────────────────

    private void deposit(Player player, Civilization civ, String[] args) {
        int coins = coins(player, args[1]);
        if (coins <= 0) return;
        if (!plugin.getCoinsEconomy().has(player, coins)
                || !plugin.getCoinsEconomy().withdrawPlayer(player, coins).transactionSuccess()) {
            fail(player, "You do not have that many coins.");
            return;
        }
        civ.setTreasury(civ.getTreasury() + coins);
        manager.changed(civ);
        tellAll(civ, "<yellow>" + player.getName() + " <white>put <yellow>" + coins + " coins <white>into the treasury.");
    }

    private void leave(Player player, Civilization civ, String[] args) {
        if (civ.isOwner(player)) {
            fail(player, "The owner cannot leave. Use /civ transfer or /civ disband first.");
            return;
        }
        manager.removeMember(civ, player.getUniqueId());
        tell(player, "You left <yellow>" + civ.getName() + "<white>.");
        tellAll(civ, "<yellow>" + player.getName() + " <white>left the civilization.");
    }

    // ── For the owner ────────────────────────────────────────────────────────

    private void accept(Player player, Civilization civ, String[] args) {
        UUID target = find(civ.getRequests(), args[1]);
        if (target == null) {
            fail(player, "This player did not ask to join.");
        } else if (civ.getMembers().size() >= manager.getSettings().maxMembers) {
            fail(player, "Your civilization is full.");
        } else {
            manager.addMember(civ, target);
            tellAll(civ, "<green>" + CivilizationLifecycle.nameOf(target) + " <white>is now a member!");
            Player online = Bukkit.getPlayer(target);
            if (online != null) plugin.getMoments().civilizationJoined(online);
        }
    }

    private void deny(Player player, Civilization civ, String[] args) {
        UUID target = find(civ.getRequests(), args[1]);
        if (target == null) {
            fail(player, "This player did not ask to join.");
            return;
        }
        civ.getRequests().remove(target);
        manager.changed(civ);
        tell(player, "Request refused.");
        Player online = Bukkit.getPlayer(target);
        if (online != null) tell(online, "<yellow>" + civ.getName() + " <white>refused your request.");
    }

    private void kick(Player player, Civilization civ, String[] args) {
        UUID target = find(civ.getMembers(), args[1]);
        if (target == null || target.equals(civ.getOwner())) {
            fail(player, "You can only remove other members.");
            return;
        }
        tellAll(civ, "<yellow>" + CivilizationLifecycle.nameOf(target) + " <white>was removed from the civilization.");
        manager.removeMember(civ, target);
    }

    private void transfer(Player player, Civilization civ, String[] args) {
        UUID target = find(civ.getMembers(), args[1]);
        if (target == null || target.equals(civ.getOwner())) {
            fail(player, "Choose another member.");
            return;
        }
        manager.setOwner(civ, target);
        tellAll(civ, "<yellow>" + CivilizationLifecycle.nameOf(target) + " <white>is the new owner.");
    }

    private void withdraw(Player player, Civilization civ, String[] args) {
        if (isLocked(player, civ)) return;
        int coins = coins(player, args[1]);
        if (coins <= 0) return;
        if (civ.getTreasury() < coins) {
            fail(player, "The treasury only holds " + (long) civ.getTreasury() + " coins.");
            return;
        }
        civ.setTreasury(civ.getTreasury() - coins);
        manager.changed(civ);
        plugin.getCoinsEconomy().depositPlayer(player, coins);
        tellAll(civ, "<yellow>" + player.getName() + " <white>took <yellow>" + coins + " coins <white>from the treasury.");
    }

    private void buyTower(Player player, Civilization civ, String[] args) {
        String type = args[1].toLowerCase(Locale.ROOT);
        if (TowerTypes.get(type) == null) {
            fail(player, "There is no such tower.");
            return;
        }
        double price = manager.getSettings().tower(type, "price", 10_000);
        if (civ.getTreasury() < price) {
            fail(player, "The treasury needs " + (long) price + " coins for this. Add some with /civ deposit.");
            return;
        }
        if (!hasRoom(player)) return;
        civ.setTreasury(civ.getTreasury() - price);
        manager.changed(civ);
        civilizations.defense().give(type, player);
        tell(player, "You bought: " + TowerTypes.get(type).displayName() + "<white>. Right-click the ground on your land to place it.");
    }

    private void takeTower(Player player, Civilization civ, String[] args) {
        String type = args[1].toLowerCase(Locale.ROOT);
        int amount = civ.getStoredTowers().getOrDefault(type, 0);
        if (amount <= 0 || TowerTypes.get(type) == null) {
            fail(player, "There is no such tower in the storage.");
            return;
        }
        if (isLocked(player, civ) || !hasRoom(player)) return;
        if (amount == 1) civ.getStoredTowers().remove(type);
        else civ.getStoredTowers().put(type, amount - 1);
        manager.changed(civ);
        civilizations.defense().give(type, player);
    }

    private void guard(Player player, Civilization civ, String[] args) {
        civ.setGuarded(!civ.isGuarded());
        manager.changed(civ);
        tellAll(civ, civ.isGuarded() ? "Towers now shoot <red>every stranger <white>on your land."
                : "Towers now only shoot <yellow>enemies and attackers<white>.");
    }

    private void chest(Player player, Civilization civ, String[] args) {
        if (civ.isPlaced()) {
            fail(player, "Your chest stands at " + civ.getX() + " " + civ.getY() + " " + civ.getZ() + ". Break it to move it.");
        } else if (hasRoom(player)) {
            civilizations.core().giveItem(civ, player);
            tell(player, "Here is your chest. Any older one has lost its power.");
        }
    }

    private void war(Player player, Civilization civ, String[] args) {
        if (args.length < 2) {
            new WarDialog(civilizations, civ, player).displayDialogTo(player);
            return;
        }
        if (!civ.isOwner(player)) {
            fail(player, "Only the owner can do this.");
            return;
        }
        Civilization target = manager.get(args[1]);
        String problem = target == null ? "There is no civilization with this name." : civilizations.wars().problem(civ, target);
        if (problem != null) fail(player, problem);
        else civilizations.wars().start(civ, target);
    }

    private void disband(Player player, Civilization civ, String[] args) {
        if (isLocked(player, civ)) return;
        if (!args[1].equalsIgnoreCase("confirm")) {
            fail(player, "Type /civ disband confirm. This cannot be undone.");
            return;
        }
        civilizations.lifecycle().disband(civ);
    }

    private void adminDisband(CommandSender sender, String name) {
        Civilization civ = manager.get(name);
        if (civ == null) {
            fail(sender, "There is no civilization with this name.");
        } else if (civilizations.sieges().isBesieged(civ)) {
            fail(sender, "Wait until the siege is over.");
        } else {
            civilizations.lifecycle().disband(civ);
            tell(sender, "Disbanded <yellow>" + civ.getName() + "<white>.");
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private static void fail(CommandSender sender, String message) {
        tell(sender, "<red>" + message);
    }

    private boolean isLocked(Player player, Civilization civ) {
        if (!civilizations.isLocked(civ)) return false;
        fail(player, "This is not possible during a war or siege.");
        return true;
    }

    private static boolean hasRoom(Player player) {
        if (player.getInventory().firstEmpty() >= 0) return true;
        fail(player, "Make some room in your inventory first.");
        return false;
    }

    /** A positive whole number, or 0 after telling the player what is wrong. */
    private static int coins(Player player, String text) {
        try {
            int coins = Integer.parseInt(text.trim());
            if (coins > 0) return coins;
        } catch (NumberFormatException ignored) {
            // Explained below.
        }
        fail(player, "Enter a whole number above 0.");
        return 0;
    }

    private static UUID find(Collection<UUID> players, String name) {
        return players.stream().filter(id -> CivilizationLifecycle.nameOf(id).equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    private static List<String> namesOf(Collection<UUID> players) {
        return players.stream().map(CivilizationLifecycle::nameOf).toList();
    }

    private List<String> names() {
        return manager.getAll().stream().map(Civilization::getName).toList();
    }

    private static List<String> towerTypes() {
        return TowerTypes.all().stream().map(type -> type.id()).toList();
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        if (!(source.getExecutor() instanceof Player player)) return List.of();
        Civilization civ = manager.of(player);
        String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        Collection<String> options = List.of();
        if (args.length <= 1) {
            options = subs.entrySet().stream().filter(entry -> mayUse(player, civ, entry.getValue())).map(Map.Entry::getKey).toList();
        } else if (args.length == 2) {
            Sub sub = subs.get(args[0].toLowerCase(Locale.ROOT));
            if (sub != null && sub.suggestions() != null && mayUse(player, civ, sub)) options = sub.suggestions().apply(civ, player);
        }
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }

    @Override
    public String permission() {
        return PERMISSION;
    }
}
