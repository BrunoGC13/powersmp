package net.tgc.powersmp.trophy;

import net.tgc.powersmp.other.FontIcon;

/**
 * One trophy a player can earn.
 *
 * @param track  what has to be killed: "kills" for players, otherwise the id of a boss
 * @param tier   1 is the lowest
 * @param kills  how many kills it needs
 * @param name   MiniMessage name, starts with its colour
 */
public record Trophy(String track, int tier, int kills, String name, String text, FontIcon rarity) {
    /** Also the name of its model in the resource pack. */
    public String id() {
        return track + "_" + tier;
    }
}
