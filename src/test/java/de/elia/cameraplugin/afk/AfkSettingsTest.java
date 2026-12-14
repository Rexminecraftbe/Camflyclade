package de.elia.cameraplugin.afk;

import de.elia.cameraplugin.config.ConfigReader;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link AfkSettings}: one time without doing anything, after which the
 * statistics stop counting and, with {@code end: true}, camera mode ends -
 * and the two times of before the ninth tidying up, in a file the update
 * could not change.
 */
class AfkSettingsTest {

    private static AfkSettings read(String yaml) throws InvalidConfigurationException {
        return new AfkSettings(reader(yaml));
    }

    private static ConfigReader reader(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return new ConfigReader(config);
    }

    @Test
    void zeroSecondsCountEverySecondAndEndNothing() throws InvalidConfigurationException {
        AfkSettings afk = read("config-version: 3\nafk:\n  seconds: 0\n  end: true\n");

        assertFalse(afk.skipsStatisticsTime());
        assertFalse(afk.endsCamMode());
    }

    @Test
    void secondsLeaveTheTimeOutAfterThatLongAndAtLeastTen() throws InvalidConfigurationException {
        AfkSettings afk = read("config-version: 3\nafk:\n  seconds: 45\n");
        ConfigReader shortReader = reader("config-version: 3\nafk:\n  seconds: 3\n");
        AfkSettings shortOne = new AfkSettings(shortReader);

        assertTrue(afk.skipsStatisticsTime());
        assertFalse(afk.endsCamMode());
        assertEquals(45_000L, afk.millis());
        assertEquals(10_000L, shortOne.millis());
        assertEquals(1, shortReader.getWarnings().size());
    }

    @Test
    void endTrueEndsCamModeAfterTheSameSeconds() throws InvalidConfigurationException {
        AfkSettings afk = read("config-version: 3\nafk:\n  seconds: 300\n  end: true\n  warning-seconds: 30\n");

        assertTrue(afk.skipsStatisticsTime());
        assertTrue(afk.endsCamMode());
        assertEquals(300, afk.seconds());
        assertEquals(30, afk.warningSeconds());
    }

    @Test
    void warningIsHeldAgainstTheSecondsOnlyWhenCamModeEnds() throws InvalidConfigurationException {
        ConfigReader ending = reader("config-version: 3\nafk:\n  seconds: 30\n  end: true\n  warning-seconds: 60\n");
        AfkSettings ends = new AfkSettings(ending);
        ConfigReader staying = reader("config-version: 3\nafk:\n  seconds: 30\n  warning-seconds: 60\n");
        AfkSettings stays = new AfkSettings(staying);

        assertEquals(29, ends.warningSeconds());
        assertEquals(1, ending.getWarnings().size());
        assertEquals(60, stays.warningSeconds());
        assertTrue(staying.getWarnings().isEmpty(), staying.getWarnings().toString());
    }

    @Test
    void endOfBeforeIsTheTimeAndEndsCamMode() throws InvalidConfigurationException {
        AfkSettings afk = read("config-version: 3\nstatistics:\n  afk-seconds: 45\n"
                + "afk-end:\n  seconds: 300\n  warning-seconds: 30\n");

        assertEquals(300, afk.seconds());
        assertTrue(afk.endsCamMode());
        assertEquals(30, afk.warningSeconds());
    }

    @Test
    void statisticsTimeOfBeforeStaysWithoutAnEnd() throws InvalidConfigurationException {
        AfkSettings afk = read("config-version: 3\nstatistics:\n  afk-seconds: 45\n"
                + "afk-end:\n  seconds: 0\n  warning-seconds: 60\n");

        assertEquals(45, afk.seconds());
        assertTrue(afk.skipsStatisticsTime());
        assertFalse(afk.endsCamMode());
    }

    @Test
    void oldSwitchesAreReadAsTheyWereWritten() throws InvalidConfigurationException {
        AfkSettings off = read("config-version: 2\nstatistics:\n  skip-afk-time: false\n  afk-seconds: 45\n");
        AfkSettings on = read("config-version: 2\nstatistics:\n  skip-afk-time: true\n  afk-seconds: 45\n");
        AfkSettings onWithout = read("config-version: 2\nstatistics:\n  skip-afk-time: true\n");
        AfkSettings endOn = read("config-version: 2\nafk-end:\n  enabled: true\n");
        AfkSettings endOff = read("config-version: 2\nafk-end:\n  enabled: false\n  seconds: 120\n");

        assertFalse(off.skipsStatisticsTime());
        assertEquals(45_000L, on.millis());
        assertEquals(AfkSettings.OLD_STATISTICS_DEFAULT * 1000L, onWithout.millis());
        assertTrue(endOn.endsCamMode());
        assertEquals(AfkSettings.OLD_END_DEFAULT, endOn.seconds());
        assertFalse(endOff.endsCamMode());
        assertFalse(endOff.skipsStatisticsTime());
    }

    @Test
    void secondsWithoutTheSwitchInAFileOfBeforeTheSeventhTidyUpWereOff() throws InvalidConfigurationException {
        AfkSettings stats = read("config-version: 2\nstatistics:\n  afk-seconds: 45\n");
        AfkSettings end = read("config-version: 2\nafk-end:\n  seconds: 300\n");
        AfkSettings now = read("config-version: 3\nafk-end:\n  seconds: 300\n");

        assertFalse(stats.skipsStatisticsTime());
        assertFalse(end.endsCamMode());
        assertTrue(now.endsCamMode());
    }

    @Test
    void percentOfTheWarningOfBeforeTheFifthTidyUpBecomesSeconds() throws InvalidConfigurationException {
        AfkSettings afk = read("config-version: 3\nafk-end:\n  seconds: 300\n  warning-percent: 80\n");

        assertEquals(60, afk.warningSeconds());
        assertEquals(60, AfkSettings.warningBefore(300, 80));
        assertEquals(0, AfkSettings.warningBefore(300, 0));
    }

    @Test
    void mergedKeepsTheEndBeforeTheStatistics() {
        assertEquals(new AfkSettings.Merged(300, true, 30), AfkSettings.merged(300, 30, 45));
        assertEquals(new AfkSettings.Merged(45, false, 30), AfkSettings.merged(0, 30, 45));
        assertEquals(new AfkSettings.Merged(0, false, 60), AfkSettings.merged(0, 60, 0));
    }
}
