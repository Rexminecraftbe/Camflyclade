package de.elia.cameraplugin.resume;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.SettingValues;
import de.elia.cameraplugin.storage.StorageMode;

import java.util.List;

/**
 * The section {@code resume-command} of the config file, for
 * {@code /cam resume}: whether the end of the last flight is kept, and what of
 * it comes back. See {@link de.elia.cameraplugin.config.CamSettings#resume()}.
 */
public final class ResumeSettings {

    /** The one switch for the time of day, the weather and the night vision of the last flight. */
    public static final String LOOK = "resume-command.look";

    /**
     * The three switches {@link #LOOK} took the place of, one for each. The
     * update of the file merges them; only a file it could not change still
     * has them, and is read as it was written - on only where all three were,
     * like the update does.
     */
    public static final List<String> OLD_LOOK_SWITCHES = List.of("resume-command.time", "resume-command.weather",
            "resume-command.night-vision");

    /** Whether {@code /cam resume} goes on where the last flight ended, {@code resume-command.enabled}. */
    private boolean resumeEnabled;
    /** Where the end of the last flight is kept, {@code storage}. */
    private StorageMode resumeStorage;
    /**
     * Whether {@code /cam resume} brings the time of day, the weather and the
     * night vision of the last flight back, {@code resume-command.look}.
     */
    private boolean resumeLook;

    /** {@code cam-time.enabled}, without which no time comes back either. */
    private final boolean camTimeEnabled;
    /** {@code cam-weather.enabled}, without which no weather comes back either. */
    private final boolean camWeatherEnabled;
    /** {@code night-vision.player-choice}, without which no choice of night vision comes back either. */
    private final boolean nightVisionPlayerChoice;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public ResumeSettings(ConfigReader config, boolean camTimeEnabled, boolean camWeatherEnabled, boolean nightVisionPlayerChoice) {
        this.camTimeEnabled = camTimeEnabled;
        this.camWeatherEnabled = camWeatherEnabled;
        this.nightVisionPlayerChoice = nightVisionPlayerChoice;
        resumeEnabled = config.getBoolean("resume-command.enabled", true);
        resumeStorage = SettingValues.storage(config, "resume-command.storage");
        resumeLook = config.getBoolean(LOOK, true);
        if (!config.isSet(LOOK)) {
            for (String old : OLD_LOOK_SWITCHES) {
                resumeLook &= config.getBoolean(old, true);
            }
        }
    }

    public boolean enabled() {
        return resumeEnabled;
    }

    public StorageMode storage() {
        return resumeStorage;
    }

    /** Whether {@code /cam resume} shows the time of day of the last flight again, while {@code cam-time} is on. */
    public boolean time() {
        return resumeLook && camTimeEnabled;
    }

    /** Whether {@code /cam resume} shows the weather of the last flight again, while {@code cam-weather} is on. */
    public boolean weather() {
        return resumeLook && camWeatherEnabled;
    }

    /**
     * Whether {@code /cam resume} gives the night vision of the last flight
     * again, while {@code night-vision.player-choice} lets anybody have one of
     * his own - as a spot gives its night vision.
     */
    public boolean nightVision() {
        return resumeLook && nightVisionPlayerChoice;
    }
}
