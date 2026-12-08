package de.elia.cameraplugin.display;

import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.ConfigReader;

import java.util.Map;

/**
 * The section {@code action-bar} of the config file: what stands above the
 * hotbar while camera mode runs. See {@link de.elia.cameraplugin.config.CamSettings#actionBar()}.
 */
public final class ActionBarSettings {

    /** The value of {@code action-bar.display} for the line at the start alone. */
    public static final String START_ONLY = "start-only";

    /** The value of {@code action-bar.display} for nothing at all, where it was a switch of its own. */
    public static final String OFF = "false";

    /**
     * What {@link #START_ONLY} was called before: {@code false}, which an older
     * file may still have. Only in a file from before
     * {@link CamSettings#LEANER}: since then {@code false} is {@link #OFF}.
     */
    public static final Map<String, String> OLD_DISPLAY_VALUES = Map.of(OFF, START_ONLY);

    /**
     * The switch of the whole action bar, until {@code display: false} said
     * the same. The update of the file takes it out; only a file it could not
     * change still has it, and is read as it was written.
     */
    public static final String OLD_SWITCH = "action-bar.enabled";

    /** How long {@code actionbar-on} stands at the start, in seconds. */
    public static final String ON_SECONDS = "action-bar.on-seconds";

    /**
     * What {@link #ON_SECONDS} was before: the same in ticks, the one time in
     * the file that was not given in seconds. The update of the file turns it
     * into seconds; only a file it could not change still has it, and is read
     * as it was written.
     */
    public static final String OLD_ON_DURATION = "action-bar.on-duration";

    /** Ticks in a second. */
    private static final int TICKS_PER_SECOND = 20;

    /**
     * How long {@code actionbar-on} stands at the start before the distance,
     * {@code action-bar.on-seconds} - in ticks, which the action bar counts in.
     */
    private int actionBarOnDuration;
    /** What the action bar shows while camera mode runs, {@code action-bar.display}. */
    private ActionBarDisplay actionBarDisplay;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public ActionBarSettings(ConfigReader config) {
        if (!config.isSet(ON_SECONDS) && config.isSet(OLD_ON_DURATION)) {
            actionBarOnDuration = config.getInt(OLD_ON_DURATION, 60, 0);
        } else {
            actionBarOnDuration = toTicks(config.getDouble(ON_SECONDS, 3.0, 0.0));
        }
        Map<String, String> oldValues = config.fileVersion() < CamSettings.LEANER ? OLD_DISPLAY_VALUES : Map.of();
        String display = config.getChoice("action-bar.display", "distance", oldValues,
                "distance", "text", START_ONLY, OFF);
        actionBarDisplay = switch (display) {
            case "text" -> ActionBarDisplay.TEXT;
            case START_ONLY -> ActionBarDisplay.START;
            case OFF -> ActionBarDisplay.OFF;
            default -> ActionBarDisplay.DISTANCE;
        };
        if (!config.getBoolean(OLD_SWITCH, true)) {
            actionBarDisplay = ActionBarDisplay.OFF;
        }
    }

    /** Seconds in ticks, rounded to the nearest one - and at most as many as an int holds. */
    private static int toTicks(double seconds) {
        return (int) Math.min(Integer.MAX_VALUE, Math.round(seconds * TICKS_PER_SECOND));
    }

    /** How long {@code actionbar-on} stands at the start, in ticks. */
    public int onDuration() {
        return actionBarOnDuration;
    }

    public ActionBarDisplay display() {
        return actionBarDisplay;
    }
}
