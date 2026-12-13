package net.tgc.powersmp.events;

/**
 * How the sky looks while an event runs. Only the client's view changes: the real
 * world time, weather, crops and mob spawning are not touched.
 *
 * @param dayTime time of day to fade to (0-23999, e.g. 12900 = deep sunset, 18000 = midnight)
 * @param storm   true for rain, false for a clear sky
 */
public record SkyPreset(long dayTime, boolean storm) {
    public static final SkyPreset BLOOD_DUSK = new SkyPreset(12900, false);
    public static final SkyPreset STARFALL_NIGHT = new SkyPreset(18000, false);
}
