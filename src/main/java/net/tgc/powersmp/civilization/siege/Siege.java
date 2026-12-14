package net.tgc.powersmp.civilization.siege;

import net.kyori.adventure.bossbar.BossBar;
import net.tgc.powersmp.civilization.Civilization;
import net.tgc.powersmp.civilization.StandingModel;
import org.bukkit.Location;

import java.util.UUID;

/** A siege cannon that is about to fire at a chest. */
final class Siege {
    final Civilization target;
    final UUID attacker;
    final Location spot;
    final StandingModel model;
    final BossBar bar;
    int secondsLeft;
    int health;

    Siege(Civilization target, UUID attacker, Location spot, StandingModel model, BossBar bar, int seconds, int health) {
        this.target = target;
        this.attacker = attacker;
        this.spot = spot;
        this.model = model;
        this.bar = bar;
        this.secondsLeft = seconds;
        this.health = health;
    }
}
