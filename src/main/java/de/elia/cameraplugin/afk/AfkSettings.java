package de.elia.cameraplugin.afk;

import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.ConfigReader;

/**
 * The section {@code afk} of the config file: after how long without doing
 * anything a camera player counts as AFK, and what follows from it. From then
 * on his time no longer counts in the statistics, and with {@code end: true}
 * camera mode ends, see {@link CamAfk}. See {@link CamSettings#afk()}.
 *
 * <p>Until the ninth tidying up there were two times for it:
 * {@code afk-end.seconds}, after which camera mode ended, and
 * {@code statistics.afk-seconds}, after which time stopped counting. The
 * update of the file puts them together, see {@link #merged}; a file it could
 * not change is read the same way.</p>
 */
public final class AfkSettings {

    /** The section. */
    public static final String SECTION = "afk";

    /** After how many seconds without doing anything a camera player is AFK, 0 for never. */
    public static final String SECONDS = "afk.seconds";

    /** Whether camera mode ends then. */
    public static final String END = "afk.end";

    /** How many seconds before that end the warning comes, 0 for none. */
    public static final String WARNING = "afk.warning-seconds";

    /**
     * The shortest time {@link #SECONDS} accepts, short of 0 for never.
     * Anything shorter would take a player for AFK who only stops to look at
     * something for a moment.
     */
    public static final int MIN_SECONDS = 10;

    /** How many seconds before the end the warning comes out of the box. */
    public static final int DEFAULT_WARNING = 60;

    /** The section of before the ninth tidying up, for the end alone. */
    public static final String OLD_END_SECTION = "afk-end";

    /** After how many seconds the end came before the ninth tidying up, 0 for never. */
    public static final String OLD_END_SECONDS = "afk-end.seconds";

    /** The warning before that end, before the ninth tidying up. */
    public static final String OLD_WARNING = "afk-end.warning-seconds";

    /** After how many seconds time stopped counting in the statistics before the ninth tidying up, 0 for never. */
    public static final String OLD_STATISTICS_SECONDS = "statistics.afk-seconds";

    /**
     * The switch of {@code afk-end}, until {@code seconds: 0} said the same in
     * the seventh tidying up.
     */
    public static final String OLD_END_SWITCH = "afk-end.enabled";

    /** How long {@code afk-end} waited out of the box while it had its switch. */
    public static final int OLD_END_DEFAULT = 300;

    /**
     * The switch that left time without doing anything out of the statistics,
     * until {@code afk-seconds: 0} said the same in the seventh tidying up.
     */
    public static final String OLD_STATISTICS_SWITCH = "statistics.skip-afk-time";

    /** How long the statistics waited out of the box while they had that switch. */
    public static final int OLD_STATISTICS_DEFAULT = 60;

    /**
     * What {@link #OLD_WARNING} was before the fifth tidying up: the warning
     * after so much of {@code afk-end.seconds}, in percent.
     */
    public static final String OLD_WARNING_PERCENT = "afk-end.warning-percent";

    /** What {@link #OLD_WARNING_PERCENT} said without a value of its own. */
    public static final int OLD_WARNING_PERCENT_DEFAULT = 80;

    /** After how many seconds without doing anything a camera player is AFK, 0 for never. */
    private final int seconds;
    /** Whether camera mode ends then. */
    private final boolean end;
    /** How many seconds before that end the warning comes, 0 for none. */
    private final int warningSeconds;

    /**
     * The section as {@link #merged} puts the two times of before together.
     *
     * @param seconds        after how long a camera player is AFK, 0 for never
     * @param end            whether camera mode ends then
     * @param warningSeconds how many seconds before that end the warning comes
     */
    public record Merged(int seconds, boolean end, int warningSeconds) {
    }

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}. A file
     * from before the ninth tidying up, which the update could not change, is
     * read as {@link #merged} puts it together.
     */
    public AfkSettings(ConfigReader config) {
        if (hasOldLayout(config)) {
            int endSeconds = readOldSeconds(config, OLD_END_SWITCH, OLD_END_SECONDS, OLD_END_DEFAULT);
            Merged merged = merged(endSeconds, readOldWarning(config, endSeconds),
                    readOldSeconds(config, OLD_STATISTICS_SWITCH, OLD_STATISTICS_SECONDS, OLD_STATISTICS_DEFAULT));
            seconds = merged.seconds();
            end = merged.end();
            warningSeconds = merged.warningSeconds();
            return;
        }
        seconds = config.getIntOrOff(SECONDS, 0, MIN_SECONDS);
        end = config.getBoolean(END, false);
        warningSeconds = readWarning(config, WARNING, end ? seconds : 0);
    }

    /**
     * Puts the two times of before the ninth tidying up together. Did camera
     * mode end, that time is the one: whoever stood still for it is AFK, and
     * gone. Otherwise the time after which the statistics stopped counting,
     * and camera mode does not end. Only a file in which both were on, the
     * statistics with the shorter time, loses something - the time in between
     * counts in the statistics now, up to the end.
     *
     * @param endSeconds        {@code afk-end.seconds}, 0 for never
     * @param warningSeconds    {@code afk-end.warning-seconds}
     * @param statisticsSeconds {@code statistics.afk-seconds}, 0 for never
     */
    public static Merged merged(int endSeconds, int warningSeconds, int statisticsSeconds) {
        return endSeconds > 0
                ? new Merged(endSeconds, true, warningSeconds)
                : new Merged(statisticsSeconds, false, warningSeconds);
    }

    /** Whether the file is laid out as before the ninth tidying up: without the section, with one of the old keys. */
    private static boolean hasOldLayout(ConfigReader config) {
        return !config.isSet(SECTION) && (config.isSet(OLD_END_SECTION) || config.isSet(OLD_STATISTICS_SECONDS)
                || config.isSet(OLD_STATISTICS_SWITCH));
    }

    /**
     * Reads one of the two times of before: 0 for never, otherwise at least
     * {@link #MIN_SECONDS}. With its switch of before the seventh tidying up
     * as that says - on without seconds of its own after {@code otherwise} -,
     * without one off in a file from before {@link CamSettings#SLIMMER}.
     */
    private static int readOldSeconds(ConfigReader config, String oldSwitch, String path, int otherwise) {
        if (!CamSettings.oldSwitchOn(config, CamSettings.SLIMMER, oldSwitch)) {
            return 0;
        }
        if (config.isSet(oldSwitch)) {
            // Switched on it waited at least the shortest time, and so long without a number.
            return config.isSet(path) ? config.getInt(path, otherwise, MIN_SECONDS) : otherwise;
        }
        return config.getIntOrOff(path, 0, MIN_SECONDS);
    }

    /** Reads the warning of before, or the percent it was before the fifth tidying up. */
    private static int readOldWarning(ConfigReader config, int endSeconds) {
        if (!config.isSet(OLD_WARNING) && config.isSet(OLD_WARNING_PERCENT)) {
            return warningBefore(endSeconds, config.getInt(OLD_WARNING_PERCENT, OLD_WARNING_PERCENT_DEFAULT, 0, 99));
        }
        return readWarning(config, OLD_WARNING, endSeconds);
    }

    /**
     * Reads the warning: at most a second short of the seconds after which
     * camera mode ends, so that it comes after he stopped doing anything, not
     * with it. While nothing ends there is nothing to warn before, and it is
     * held against the seconds once something does.
     *
     * @param endSeconds after how long camera mode ends, 0 while it does not
     */
    private static int readWarning(ConfigReader config, String path, int endSeconds) {
        if (endSeconds == 0) {
            return config.getInt(path, DEFAULT_WARNING, 0);
        }
        int most = endSeconds - 1;
        return config.getInt(path, Math.min(DEFAULT_WARNING, most), 0, most);
    }

    /**
     * The seconds before the end at which the warning came after
     * {@code percent} of {@code endSeconds}, as {@code warning-percent} had
     * it; 0 for none, as 0 percent was.
     */
    public static int warningBefore(int endSeconds, int percent) {
        if (percent <= 0) {
            return 0;
        }
        int seconds = Math.max(endSeconds, MIN_SECONDS);
        int warnedAfter = (int) ((long) seconds * Math.min(percent, 99) / 100L);
        return Math.max(1, Math.min(seconds - 1, seconds - warnedAfter));
    }

    /** After how many seconds without doing anything a camera player is AFK; 0 for never. */
    public int seconds() {
        return seconds;
    }

    /** The same in milliseconds, for the statistics. */
    public long millis() {
        return seconds * 1000L;
    }

    /**
     * Whether time in camera mode without doing anything is left out of the
     * statistics once he is AFK: out of the time, the average and the longest
     * flight. {@code seconds} more than 0.
     */
    public boolean skipsStatisticsTime() {
        return seconds > 0;
    }

    /** Whether camera mode ends once he is AFK: {@code end: true} with {@code seconds} more than 0. */
    public boolean endsCamMode() {
        return end && seconds > 0;
    }

    /** How many seconds before that end the warning comes, 0 for none. */
    public int warningSeconds() {
        return warningSeconds;
    }
}
