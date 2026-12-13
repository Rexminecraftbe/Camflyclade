package de.elia.cameraplugin.stats;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.list.ListAccess;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link StatsSettings}: the AFK time of {@code statistics.afk-seconds}, 0
 * for every second - and the switch {@code skip-afk-time} it took the place
 * of, in a file the update could not change.
 */
class StatsSettingsTest {

    private static StatsSettings read(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return new StatsSettings(new ConfigReader(config));
    }

    @Test
    void zeroSecondsCountEverySecond() throws InvalidConfigurationException {
        StatsSettings stats = read("config-version: 3\nstatistics:\n  afk-seconds: 0\n");

        assertFalse(stats.skipAfkTime());
    }

    @Test
    void secondsLeaveTheTimeOutAfterThatLongAndAtLeastTen() throws InvalidConfigurationException {
        StatsSettings stats = read("config-version: 3\nstatistics:\n  afk-seconds: 45\n");
        StatsSettings shortOne = read("config-version: 3\nstatistics:\n  afk-seconds: 3\n");

        assertTrue(stats.skipAfkTime());
        assertEquals(45_000L, stats.afkMillis());
        assertEquals(10_000L, shortOne.afkMillis());
    }

    @Test
    void oldSwitchIsReadAsItWasWritten() throws InvalidConfigurationException {
        StatsSettings off = read("config-version: 2\nstatistics:\n  skip-afk-time: false\n  afk-seconds: 45\n");
        StatsSettings on = read("config-version: 2\nstatistics:\n  skip-afk-time: true\n  afk-seconds: 45\n");
        StatsSettings onWithout = read("config-version: 2\nstatistics:\n  skip-afk-time: true\n");

        assertFalse(off.skipAfkTime());
        assertEquals(45_000L, on.afkMillis());
        assertEquals(StatsSettings.OLD_AFK_SECONDS_DEFAULT * 1000L, onWithout.afkMillis());
    }

    @Test
    void secondsWithoutTheSwitchInAnOlderFileWereOff() throws InvalidConfigurationException {
        StatsSettings stats = read("config-version: 2\nstatistics:\n  afk-seconds: 45\n");

        assertFalse(stats.skipAfkTime());
    }

    @Test
    void viewOthersFalseOfBeforeTheEighthTidyUpIsForWhoHasTheRight() throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("config-version: 3\nstatistics:\n  view-others: false\n");
        ConfigReader reader = new ConfigReader(config);

        StatsSettings stats = new StatsSettings(reader);

        assertEquals(ListAccess.ADMIN, stats.viewOthers());
        assertTrue(reader.getWarnings().isEmpty(), reader.getWarnings().toString());
    }
}
