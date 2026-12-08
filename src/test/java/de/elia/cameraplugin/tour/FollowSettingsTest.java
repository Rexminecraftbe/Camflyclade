package de.elia.cameraplugin.tour;

import de.elia.cameraplugin.config.ConfigReader;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link FollowSettings}: the switches that stand for several parts at once,
 * {@code follow.guide-look} and {@code follow.mirror-hands} - and those they
 * took the place of, in a file the update could not change.
 */
class FollowSettingsTest {

    private static FollowSettings read(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return new FollowSettings(new ConfigReader(config), true, true);
    }

    @Test
    void bothAreOnWithoutTheirKeys() throws InvalidConfigurationException {
        FollowSettings follow = read("follow:\n  enabled: true\n");

        assertTrue(follow.guideTime());
        assertTrue(follow.guideWeather());
        assertTrue(follow.guideNightVision());
        assertTrue(follow.mirrorHands());
    }

    @Test
    void guideLookOffShowsNothingOfTheGuidesSky() throws InvalidConfigurationException {
        FollowSettings follow = read("follow:\n  guide-look: false\n");

        assertFalse(follow.guideTime());
        assertFalse(follow.guideWeather());
        assertFalse(follow.guideNightVision());
    }

    @Test
    void timeAndWeatherOnlyWhileTheirSectionsAreOn() throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("follow:\n  guide-look: true\n");
        FollowSettings follow = new FollowSettings(new ConfigReader(config), false, false);

        assertFalse(follow.guideTime());
        assertFalse(follow.guideWeather());
        assertTrue(follow.guideNightVision());
    }

    @Test
    void oneOfTheOldGuideSwitchesOffIsTheWholeLookOff() throws InvalidConfigurationException {
        FollowSettings follow = read("follow:\n  guide-time: true\n  guide-weather: true\n"
                + "  guide-night-vision: false\n");

        assertFalse(follow.guideTime());
        assertFalse(follow.guideWeather());
        assertFalse(follow.guideNightVision());
    }

    @Test
    void oldSwitchesAreReadInTheSectionOfItsOldNameToo() throws InvalidConfigurationException {
        FollowSettings follow = read("tour:\n  guide-weather: false\n  mirror-off-hand: false\n");

        assertFalse(follow.guideTime());
        assertFalse(follow.mirrorHands());
    }

    @Test
    void theNewSwitchesCountOverTheOldOnes() throws InvalidConfigurationException {
        FollowSettings follow = read("follow:\n  guide-look: true\n  guide-time: false\n"
                + "  mirror-hands: true\n  mirror-main-hand: false\n");

        assertTrue(follow.guideTime());
        assertTrue(follow.mirrorHands());
    }
}
