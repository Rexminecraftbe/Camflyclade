package de.elia.cameraplugin.stats;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.list.ListAccess;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link StatsSettings}: {@code view-others} of a file the update could not
 * change. The time without doing anything, which was here until the ninth
 * tidying up, is tested in AfkSettingsTest.
 */
class StatsSettingsTest {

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
