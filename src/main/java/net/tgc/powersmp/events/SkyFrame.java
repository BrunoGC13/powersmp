package net.tgc.powersmp.events;

/**
 * One step of a short sky animation, see {@link SkyController#playMoment}.
 *
 * @param dayTime time of day to move to, or {@link #REAL} for the sky the player would normally see
 * @param ticks   how long the change takes
 */
public record SkyFrame(long dayTime, int ticks) {
    public static final long REAL = -1;
}
