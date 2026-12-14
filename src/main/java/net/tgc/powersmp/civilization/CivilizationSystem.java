package net.tgc.powersmp.civilization;

import net.tgc.powersmp.Main;
import net.tgc.powersmp.civilization.core.CoreListener;
import net.tgc.powersmp.civilization.core.CoreService;
import net.tgc.powersmp.civilization.defense.DefenseListener;
import net.tgc.powersmp.civilization.defense.DefenseManager;
import net.tgc.powersmp.civilization.siege.SiegeListener;
import net.tgc.powersmp.civilization.siege.SiegeManager;
import net.tgc.powersmp.civilization.war.WarManager;
import org.bukkit.event.Listener;

/** Creates the parts of the civilization system and connects them. */
public class CivilizationSystem {
    private final CivilizationManager manager;
    private final CivilizationLevelManager levels;
    private final WarManager wars;
    private final CoreService core;
    private final DefenseManager defense;
    private final SiegeManager sieges;
    private final CivilizationLifecycle lifecycle;

    public CivilizationSystem(Main plugin) {
        manager = new CivilizationManager(plugin);
        levels = new CivilizationLevelManager(plugin, manager);
        wars = new WarManager(plugin, manager);
        defense = new DefenseManager(plugin, manager);
        core = new CoreService(plugin, manager, defense);
        lifecycle = new CivilizationLifecycle(plugin, manager, core, defense, wars);
        sieges = new SiegeManager(plugin, manager, wars, defense, lifecycle);

        CivilizationClaims.allowHittingModels(plugin);
        register(plugin, new CoreListener(this));
        register(plugin, new DefenseListener(this));
        register(plugin, new SiegeListener(this));
        register(plugin, new CivilizationJoinListener(manager));
    }

    private static void register(Main plugin, Listener listener) {
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
    }

    /** During a war or siege nothing of value may be moved away. */
    public boolean isLocked(Civilization civ) {
        return civ.isAtWar() || sieges.isBesieged(civ);
    }

    public CivilizationManager manager() { return manager; }
    public CivilizationLevelManager levels() { return levels; }
    public WarManager wars() { return wars; }
    public CoreService core() { return core; }
    public DefenseManager defense() { return defense; }
    public SiegeManager sieges() { return sieges; }
    public CivilizationLifecycle lifecycle() { return lifecycle; }

    public void shutdown() {
        sieges.shutdown();
        defense.shutdown();
        manager.shutdown();
    }
}
