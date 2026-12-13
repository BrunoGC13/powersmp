package net.tgc.powersmp.menus.dialog;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.tgc.powersmp.Main;
import net.tgc.powersmp.skills.Skill;
import net.tgc.powersmp.skills.SkillsManager;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Skill overview, and a detail page per skill. */
@SuppressWarnings("UnstableApiUsage")
public class SkillsDialog extends BasicDialog {
    /** Add a constant here to show another skill in the menu. */
    public enum Entry {
        MINING("mining_skill", "Mining", "<aqua>", Material.DIAMOND_PICKAXE, "Break ores to level up."),
        LUMBER("lumber_skill", "Lumber", "<green>", Material.STONE_AXE, "Chop logs to level up."),
        HUNTING("hunting_skill", "Hunting", "<red>", Material.IRON_SWORD, "Defeat mobs to level up.");

        private final String skill;
        private final String title;
        private final String color;
        private final Material icon;
        private final String hint;

        Entry(String skill, String title, String color, Material icon, String hint) {
            this.skill = skill;
            this.title = title;
            this.color = color;
            this.icon = icon;
            this.hint = hint;
        }

        public Key key() {
            return Key.key("powersmp", "skills/" + skill);
        }

        /** Player-facing name of a skill id, e.g. "Mining" for "mining_skill". */
        public static String titleOf(String skill) {
            return Arrays.stream(values()).filter(entry -> entry.skill.equals(skill))
                    .map(entry -> entry.title).findFirst().orElse(skill);
        }
    }

    public static final Key OVERVIEW = Key.key("powersmp:skills/overview");
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int WIDTH = 280;

    /** The overview with all skills. */
    public SkillsDialog(Main plugin, Player player) {
        setTitle(MM.deserialize("<gradient:#7afcff:#8a7dff><bold>✦ Your Skills</bold></gradient>"));
        setCloseableEsc(true);

        List<ActionButton> buttons = new ArrayList<>();
        for (Entry entry : Entry.values()) {
            addSkill(plugin, player, entry);
            buttons.add(new BasicActionButton()
                    .setTitle(MM.deserialize(entry.color + entry.title))
                    .setTooltip(MM.deserialize("<gray>Show details"))
                    .setAction(DialogAction.customClick(entry.key(), null))
                    .getButton());
        }
        setType(DialogType.multiAction(buttons).columns(3).exitAction(closeButton()).build());
    }

    /** The detail page of one skill. */
    public SkillsDialog(Main plugin, Player player, Entry entry) {
        setTitle(MM.deserialize(entry.color + "<bold>✦ " + entry.title + " Skill"));
        setCloseableEsc(true);
        addSkill(plugin, player, entry);

        SkillsManager skills = plugin.getSkillsManager();
        Skill skill = plugin.getSkillsRegistry().getSkillData(entry.skill);
        int level = skills.getLevel(player, skill);
        // A level is reached once progress goes past the target.
        int left = Math.max(1, skills.getTarget(player, skill) - skills.getProgress(player, skill) + 1);

        StringBuilder details = new StringBuilder("<gray>" + entry.hint)
                .append("<newline><gray>Left until level ").append(level + 1).append(": <white>").append(left)
                .append("<newline><gray>Level-up reward: <gold>").append(skills.calcXp(level + 1)).append(" XP");

        FileConfiguration config = plugin.getConfig();
        if (config.getBoolean("nether.skill.netherSkillRequirements")
                && entry.skill.equals(config.getString("nether.skill.requiredSkill"))) {
            int required = config.getInt("nether.skill.requiredSkillLevel");
            details.append("<newline>").append(level >= required
                    ? "<green>✔ Meets the Nether requirement"
                    : "<dark_red>✖ <gray>The Nether requires level <white>" + required);
        }
        addBody(DialogBody.plainMessage(MM.deserialize(details.toString()), WIDTH));

        ActionButton back = new BasicActionButton()
                .setTitle(MM.deserialize("<gray>← Back"))
                .setAction(DialogAction.customClick(OVERVIEW, null))
                .getButton();
        setType(DialogType.multiAction(List.of(back)).columns(1).exitAction(closeButton()).build());
    }

    private void addSkill(Main plugin, Player player, Entry entry) {
        SkillsManager skills = plugin.getSkillsManager();
        Skill skill = plugin.getSkillsRegistry().getSkillData(entry.skill);
        int progress = skills.getProgress(player, skill);
        int target = Math.max(1, skills.getTarget(player, skill));
        int filled = Math.clamp(Math.round(progress * 15f / target), 0, 15);

        addBody(DialogBody.item(new ItemStack(entry.icon))
                .showDecorations(false)
                .showTooltip(false)
                .description(DialogBody.plainMessage(MM.deserialize(
                        entry.color + "<bold>" + entry.title + "</bold> <gray>Level <white>" + skills.getLevel(player, skill)
                                + "<newline>" + entry.color + "■".repeat(filled)
                                + "<dark_gray>" + "■".repeat(15 - filled)
                                + " <gray>" + progress + "/" + target), 200))
                .build());
    }

    private static ActionButton closeButton() {
        return new BasicActionButton().setTitle(MM.deserialize("<red>Close")).getButton();
    }
}
