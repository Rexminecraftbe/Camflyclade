package de.elia.cameraplugin.start;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.mob.MobTargeting;

/**
 * The section {@code cam-safety} of the config file: what keeps camera mode
 * from starting in the middle of a fight. See {@link de.elia.cameraplugin.config.CamSettings#camSafety()}.
 */
public final class CamSafetySettings {

    /**
     * The switch of the whole section, until {@code delay: 0} and
     * {@code nearby-radius: 0} said each for itself that it is off. The update
     * of the file takes it out; only a file it could not change still has it,
     * and is read as it was written.
     */
    public static final String OLD_SWITCH = "cam-safety.enabled";

    /**
     * The switch of the lock by nearness, until {@code nearby-radius: 0} said
     * that it is off. Gone and still read like {@link #OLD_SWITCH}.
     */
    public static final String OLD_NEARBY_SWITCH = "cam-safety.nearby-players";

    /** How long he waits after a hit, in seconds, {@code cam-safety.delay}; 0 for no wait. */
    private int camSafetyDelay;
    /** Whether a hit on another player makes him wait as well, {@code cam-safety.after-attack.players}. */
    private boolean camSafetyAfterPlayers;
    /** The same for a hit on a hostile mob, {@code cam-safety.after-attack.mobs}. */
    private boolean camSafetyAfterMobs;
    /** The same for a hit on anything friendly, {@code cam-safety.after-attack.friendly}. */
    private boolean camSafetyAfterFriendly;
    /**
     * How close another player keeps camera mode from starting, in blocks,
     * {@code cam-safety.nearby-radius}; 0 for nobody.
     */
    private double camSafetyNearbyRadius;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public CamSafetySettings(ConfigReader config) {
        boolean on = config.getBoolean(OLD_SWITCH, true);
        camSafetyDelay = on ? config.getInt("cam-safety.delay", 5, 0) : 0;
        camSafetyAfterPlayers = config.getBoolean("cam-safety.after-attack.players", false);
        camSafetyAfterMobs = config.getBoolean("cam-safety.after-attack.mobs", false);
        camSafetyAfterFriendly = config.getBoolean("cam-safety.after-attack.friendly", false);
        camSafetyNearbyRadius = config.getDouble("cam-safety.nearby-radius", 0.0, 0.0,
                MobTargeting.MAX_MOB_TARGET_RANGE);
        if (!on || !config.getBoolean(OLD_NEARBY_SWITCH, true)) {
            camSafetyNearbyRadius = 0.0;
        }
    }

    /** How long a player waits after a hit before camera mode starts, in seconds; 0 for no wait. */
    public int delay() {
        return camSafetyDelay;
    }

    public boolean waitsAfterHittingPlayers() {
        return camSafetyAfterPlayers;
    }

    public boolean waitsAfterHittingMobs() {
        return camSafetyAfterMobs;
    }

    public boolean waitsAfterHittingFriendly() {
        return camSafetyAfterFriendly;
    }

    /** Whether another player close by keeps camera mode from starting: a radius anybody can stand inside of. */
    public boolean locksNearPlayers() {
        return camSafetyNearbyRadius > 0.0;
    }

    public double nearbyRadius() {
        return camSafetyNearbyRadius;
    }
}
