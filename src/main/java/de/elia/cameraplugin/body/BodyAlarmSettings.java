package de.elia.cameraplugin.body;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.mob.MobTargeting;

/**
 * The section {@code body-alarm} of the config file: when a camera player
 * is warned that something comes for the body. See {@link de.elia.cameraplugin.config.CamSettings#bodyAlarm()}.
 */
public final class BodyAlarmSettings {

    /**
     * The switch of the alarm about players, until {@code player-radius: 0}
     * said the same. The update of the file takes it out; only a file it could
     * not change still has it, and is read as it was written.
     */
    public static final String OLD_PLAYER_SWITCH = "body-alarm.players";

    /** Whether a mob after the body sets off the alarm, {@code body-alarm.mobs}. */
    private boolean bodyAlarmMobs;
    /**
     * How close a player has to come to the body to set it off, in blocks,
     * {@code body-alarm.player-radius}; 0 for no alarm about players.
     */
    private double bodyAlarmPlayerRadius;
    /** Seconds before the next alarm, {@code body-alarm.cooldown}. */
    private int bodyAlarmCooldown;

    /** {@code body.mob-target}: a body no mob notices needs no alarm about mobs. */
    private final MobTargetMode mobTargetMode;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public BodyAlarmSettings(ConfigReader config, MobTargetMode mobTargetMode) {
        this.mobTargetMode = mobTargetMode;
        bodyAlarmMobs = config.getBoolean("body-alarm.mobs", true);
        bodyAlarmPlayerRadius = config.getDouble("body-alarm.player-radius", 0.0, 0.0,
                MobTargeting.MAX_MOB_TARGET_RANGE);
        if (!config.getBoolean(OLD_PLAYER_SWITCH, true)) {
            bodyAlarmPlayerRadius = 0.0;
        }
        bodyAlarmCooldown = config.getInt("body-alarm.cooldown", 5, 0);
    }

    /**
     * Whether a mob after the body sets off the alarm. Only where a mob can
     * be after it at all: in the mode {@code false} of {@code body.mob-target}
     * none is.
     */
    public boolean forMobs() {
        return bodyAlarmMobs && mobTargetMode.attractsMobs();
    }

    /** Whether a player close to the body sets off the alarm: not with {@code player-radius: 0}. */
    public boolean forPlayers() {
        return bodyAlarmPlayerRadius > 0.0;
    }

    public double playerRadius() {
        return bodyAlarmPlayerRadius;
    }

    public int cooldown() {
        return bodyAlarmCooldown;
    }
}
