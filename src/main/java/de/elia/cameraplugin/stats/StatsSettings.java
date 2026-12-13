package de.elia.cameraplugin.stats;

import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.SettingValues;
import de.elia.cameraplugin.list.ListAccess;

/**
 * The section {@code statistics} of the config file, for {@code /cam stats}:
 * what is counted and who sees the numbers of others. See
 * {@link CamSettings#statistics()}.
 */
public final class StatsSettings {

    /** After how many seconds without doing anything time stops counting, 0 for never. */
    public static final String AFK_SECONDS = "statistics.afk-seconds";

    /** Who may look at the statistics of others, {@code statistics.view-others}. */
    public static final String VIEW_OTHERS = "statistics.view-others";

    /**
     * The switch that left time without doing anything out, until
     * {@code afk-seconds: 0} said that every second counts. The update of the
     * file takes it out; only a file it could not change still has it, and is
     * read as it was written.
     */
    public static final String OLD_SWITCH = "statistics.skip-afk-time";

    /** How long {@code statistics.afk-seconds} was out of the box, which a file switched on without it has. */
    public static final int OLD_AFK_SECONDS_DEFAULT = 60;

    /** Whether camera mode is counted for {@code /cam stats}, {@code statistics.enabled}. */
    private boolean statsEnabled;
    /** Who may look at the statistics of somebody else, {@code statistics.view-others}. */
    private ListAccess statsViewOthers;
    /** How long a camera mode has to run to be counted, in seconds, {@code statistics.min-seconds}. */
    private int statsMinSeconds;
    /**
     * After how many seconds without doing anything time is left out of the
     * statistics, 0 while every second counts, {@code statistics.afk-seconds}.
     */
    private int statsAfkSeconds;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public StatsSettings(ConfigReader config) {
        statsEnabled = config.getBoolean("statistics.enabled", true);
        statsViewOthers = SettingValues.access(config, VIEW_OTHERS);
        statsMinSeconds = config.getInt("statistics.min-seconds", 5, 0);
        statsAfkSeconds = readAfkSeconds(config);
    }

    /**
     * Reads {@code statistics.afk-seconds}: 0 while every second counts,
     * otherwise at least {@link CamSettings#MIN_AFK_SECONDS}. A file the update
     * could not change is read as it was written: with its switch
     * {@code skip-afk-time} as that says - on without seconds of its own after
     * {@link #OLD_AFK_SECONDS_DEFAULT} -, without one off in a file from before
     * {@link CamSettings#SLIMMER}.
     */
    private static int readAfkSeconds(ConfigReader config) {
        if (!CamSettings.oldSwitchOn(config, CamSettings.SLIMMER, OLD_SWITCH)) {
            return 0;
        }
        if (config.isSet(OLD_SWITCH)) {
            return config.isSet(AFK_SECONDS)
                    ? config.getInt(AFK_SECONDS, OLD_AFK_SECONDS_DEFAULT, CamSettings.MIN_AFK_SECONDS)
                    : OLD_AFK_SECONDS_DEFAULT;
        }
        return config.getIntOrOff(AFK_SECONDS, 0, CamSettings.MIN_AFK_SECONDS);
    }

    public boolean enabled() {
        return statsEnabled;
    }

    public ListAccess viewOthers() {
        return statsViewOthers;
    }

    /** How long a camera mode has to run to be counted, in seconds; 0 counts every one. */
    public int minSeconds() {
        return statsMinSeconds;
    }

    /**
     * Whether time in camera mode without doing anything is left out of the
     * statistics once it has gone on for {@link #afkMillis()}:
     * out of the time, the average and the longest flight.
     * {@code statistics.afk-seconds} more than 0.
     */
    public boolean skipAfkTime() {
        return statsAfkSeconds > 0;
    }

    /**
     * After how long without doing anything time stops counting for the
     * statistics, in milliseconds; 0 while every second counts.
     */
    public long afkMillis() {
        return statsAfkSeconds * 1000L;
    }
}
