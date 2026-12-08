package de.elia.cameraplugin.timelimit;

import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.SettingValues;
import de.elia.cameraplugin.storage.StorageMode;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;


/**
 * The sections {@code time-limit} of the config file, while
 * {@code flight-limit: time-limit}: how long a flight may last - and
 * {@code cooldown}, whatever {@code flight-limit} says: how long a player
 * waits before the next. See {@link de.elia.cameraplugin.config.CamSettings#timeLimit()}.
 *
 * <p>The cooldown was part of {@code time-limit} before it got a section of
 * its own; an older file is read as it was written, see
 * {@link ConfigReader#renamed}.</p>
 */
public final class TimeLimitSettings {

    /**
     * The switch of the cooldown, until {@code seconds: 0} said the same - and
     * under {@code time-limit} its name of before that. The update of the file
     * takes them out; only a file it could not change still has them, and is
     * read as it was written.
     */
    public static final String OLD_COOLDOWN_SWITCH = "cooldown.enabled";
    public static final String OLDER_COOLDOWN_SWITCH = "time-limit.cooldowns-enabled";

    /**
     * How both bossbars of this section are divided: not at all. A time that
     * runs out says itself how much is left; notches would only cut it up.
     */
    private static final BarStyle BOSSBAR_STYLE = BarStyle.SOLID;

    // Time limit and cooldown settings
    private int durationSeconds;
    /** How long a player waits after camera mode, 0 for not at all, {@code cooldown.seconds}. */
    private int cooldownSeconds;
    private boolean showBossbar;
    /** Whether the cooldown shows as a bossbar until it is over, {@code cooldown.show-bossbar}. */
    private boolean cooldownBossbar;
    private BarColor bossbarColor;
    /** The colour of the bossbar of the cooldown, {@code cooldown.bossbar-color}. */
    private BarColor cooldownBossbarColor;
    /** Where the cooldowns are kept, {@code storage}. */
    private StorageMode cooldownStorage;

    /** {@code flight-limit}, which says whether this section counts at all. */
    private final FlightLimit flightLimit;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public TimeLimitSettings(ConfigReader config, FlightLimit flightLimit) {
        this.flightLimit = flightLimit;
        durationSeconds = config.getInt("time-limit.duration-seconds", 300, 1);
        showBossbar = config.getBoolean("time-limit.show-bossbar", true);
        bossbarColor = config.getEnum("time-limit.bossbar-color", BarColor.class, BarColor.BLUE);
        String seconds = config.renamed("cooldown.seconds", "time-limit.cooldown-seconds");
        cooldownSeconds = config.getInt(seconds, 0, 0);
        if (!CamSettings.oldSwitchOn(config, OLD_COOLDOWN_SWITCH, OLDER_COOLDOWN_SWITCH)) {
            cooldownSeconds = 0;
        } else if ((config.isSet(OLD_COOLDOWN_SWITCH) || config.isSet(OLDER_COOLDOWN_SWITCH)) && !config.isSet(seconds)) {
            // Switched on without a number of its own, it lasted 120 seconds.
            cooldownSeconds = 120;
        }
        cooldownBossbar = config.getBoolean(
                config.renamed("cooldown.show-bossbar", "time-limit.show-bossbar-cooldown"), true);
        // Both bossbars had the colour of time-limit, until the cooldown got
        // a section of its own.
        cooldownBossbarColor = config.getEnum(config.renamed("cooldown.bossbar-color", "time-limit.bossbar-color"),
                BarColor.class, BarColor.BLUE);
        cooldownStorage = SettingValues.storage(config);
    }

    /** Whether {@code flight-limit} is {@code time-limit}. */
    public boolean enabled() {
        return flightLimit == FlightLimit.TIME_LIMIT;
    }

    /** Whether a player waits after camera mode at all: {@code cooldown.seconds} more than 0. */
    public boolean cooldownsEnabled() {
        return cooldownSeconds > 0;
    }

    public int durationSeconds() {
        return durationSeconds;
    }

    public int cooldownSeconds() {
        return cooldownSeconds;
    }

    public boolean showsBossbar() {
        return showBossbar;
    }

    public BarColor bossbarColor() {
        return bossbarColor;
    }

    public boolean showsCooldownBossbar() {
        return cooldownBossbar;
    }

    public BarStyle bossbarStyle() {
        return BOSSBAR_STYLE;
    }

    public BarColor cooldownBossbarColor() {
        return cooldownBossbarColor;
    }

    public BarStyle cooldownBossbarStyle() {
        return BOSSBAR_STYLE;
    }

    public StorageMode cooldownStorage() {
        return cooldownStorage;
    }
}
