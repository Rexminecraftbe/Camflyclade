package de.elia.cameraplugin.stats;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.SettingValues;
import de.elia.cameraplugin.list.ListAccess;

/**
 * The section {@code statistics} of the config file, for {@code /cam stats}:
 * what is counted and who sees the numbers of others. See
 * {@link de.elia.cameraplugin.config.CamSettings#statistics()}. When time
 * without doing anything stops counting, the section {@code afk} says, see
 * {@link de.elia.cameraplugin.afk.AfkSettings}.
 */
public final class StatsSettings {

    /** Who may look at the statistics of others, {@code statistics.view-others}. */
    public static final String VIEW_OTHERS = "statistics.view-others";

    /** Whether camera mode is counted for {@code /cam stats}, {@code statistics.enabled}. */
    private boolean statsEnabled;
    /** Who may look at the statistics of somebody else, {@code statistics.view-others}. */
    private ListAccess statsViewOthers;
    /** How long a camera mode has to run to be counted, in seconds, {@code statistics.min-seconds}. */
    private int statsMinSeconds;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public StatsSettings(ConfigReader config) {
        statsEnabled = config.getBoolean("statistics.enabled", true);
        statsViewOthers = SettingValues.access(config, VIEW_OTHERS);
        statsMinSeconds = config.getInt("statistics.min-seconds", 5, 0);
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
}
