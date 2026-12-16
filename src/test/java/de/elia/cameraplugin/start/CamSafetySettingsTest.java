package de.elia.cameraplugin.start;

import de.elia.cameraplugin.config.ConfigReader;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The effects a player may start camera mode with, in {@link CamSafetySettings}
 * since the eleventh tidying up - and where {@code camera-mode} had them until
 * then, in a file the update could not change.
 */
class CamSafetySettingsTest {

    private static ConfigReader reader(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return new ConfigReader(config);
    }

    private static EffectStart effects(String yaml) throws InvalidConfigurationException {
        return new CamSafetySettings(reader(yaml)).startWithEffects();
    }

    @Test
    void effectsAreReadInCamSafety() throws InvalidConfigurationException {
        assertEquals(EffectStart.ANY, effects("cam-safety:\n  start-with-effects: true\n"));
        assertEquals(EffectStart.NONE, effects("cam-safety:\n  start-with-effects: false\n"));
        assertEquals(EffectStart.POSITIVE, effects("cam-safety:\n  start-with-effects: positive\n"));
    }

    @Test
    void withoutTheKeyOnlyHarmlessEffectsLetHimStart() throws InvalidConfigurationException {
        assertEquals(EffectStart.POSITIVE, effects("cam-safety:\n  delay: 5\n"));
    }

    @Test
    void fileTheUpdateCouldNotChangeIsReadWhereCameraModeHadThem() throws InvalidConfigurationException {
        assertEquals(EffectStart.NONE, effects("camera-mode:\n  start-with-effects: false\ncam-safety:\n  delay: 5\n"));
    }

    @Test
    void newPlaceCountsWhereTheFileHasBoth() throws InvalidConfigurationException {
        assertEquals(EffectStart.ANY, effects("camera-mode:\n  start-with-effects: false\n"
                + "cam-safety:\n  start-with-effects: true\n"));
    }

    @Test
    void unknownValueIsReportedAndHarmlessEffectsLetHimStart() throws InvalidConfigurationException {
        ConfigReader reader = reader("cam-safety:\n  start-with-effects: some\n");

        assertEquals(EffectStart.POSITIVE, new CamSafetySettings(reader).startWithEffects());
        assertEquals(1, reader.getWarnings().size());
    }
}
