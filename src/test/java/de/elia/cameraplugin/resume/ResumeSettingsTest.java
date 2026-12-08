package de.elia.cameraplugin.resume;

import de.elia.cameraplugin.config.ConfigReader;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ResumeSettings}: {@code resume-command.look}, the one switch for the
 * time of day, the weather and the night vision of the last flight - and the
 * three it took the place of, in a file the update could not change.
 */
class ResumeSettingsTest {

    private static ResumeSettings read(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return new ResumeSettings(new ConfigReader(config), true, true, true);
    }

    @Test
    void lookIsOnWithoutTheKey() throws InvalidConfigurationException {
        ResumeSettings resume = read("resume-command:\n  enabled: true\n");

        assertTrue(resume.time());
        assertTrue(resume.weather());
        assertTrue(resume.nightVision());
    }

    @Test
    void lookOffBringsNothingBack() throws InvalidConfigurationException {
        ResumeSettings resume = read("resume-command:\n  look: false\n");

        assertFalse(resume.time());
        assertFalse(resume.weather());
        assertFalse(resume.nightVision());
    }

    @Test
    void eachPartOnlyWhileItsOwnSectionIsOn() throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("resume-command:\n  look: true\n");
        ResumeSettings resume = new ResumeSettings(new ConfigReader(config), false, true, false);

        assertFalse(resume.time());
        assertTrue(resume.weather());
        assertFalse(resume.nightVision());
    }

    @Test
    void oneOfTheOldSwitchesOffIsTheWholeLookOff() throws InvalidConfigurationException {
        ResumeSettings resume = read("resume-command:\n  time: true\n  weather: false\n  night-vision: true\n");

        assertFalse(resume.time());
        assertFalse(resume.weather());
        assertFalse(resume.nightVision());
    }

    @Test
    void theNewSwitchCountsOverTheOldOnes() throws InvalidConfigurationException {
        ResumeSettings resume = read("resume-command:\n  look: true\n  weather: false\n");

        assertTrue(resume.weather());
    }
}
