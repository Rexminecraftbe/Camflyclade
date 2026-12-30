package de.elia.cameraplugin.mirrordamage;

import de.elia.cameraplugin.config.ConfigReader;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link MirrorDamageSettings}: the least a hit of the way "custom" takes -
 * and the 0 that took nothing until the seventh tidying up, in a file the
 * update could not change.
 */
class MirrorDamageSettingsTest {

    private static ConfigReader reader(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return new ConfigReader(config);
    }

    @Test
    void customOfNothingInAFileOfNowIsTheLeastAndReported() throws InvalidConfigurationException {
        ConfigReader reader = reader("config-version: 3\nmirror-damage:\n  damage-mode: custom\n"
                + "  custom-damage-hearts: 0\n  damage-armor-mode: custom\n  custom-armor-damage: 0\n");
        MirrorDamageSettings damage = new MirrorDamageSettings(reader);

        assertEquals(DamageMode.CUSTOM, damage.damageMode());
        assertEquals(MirrorDamageSettings.MIN_CUSTOM_HEARTS, damage.customDamageHearts());
        assertEquals(ArmorDamageMode.CUSTOM, damage.armorDamageMode());
        assertEquals(MirrorDamageSettings.MIN_CUSTOM_ARMOR_DAMAGE, damage.customArmorDamage());
        assertEquals(2, reader.getWarnings().size());
    }

    @Test
    void customOfNothingInAFileFromBeforeIsNothingAsItWas() throws InvalidConfigurationException {
        ConfigReader reader = reader("config-version: 2\nmirror-damage:\n  damage-mode: custom\n"
                + "  custom-damage-hearts: 0\n  damage-armor-mode: custom\n  custom-armor-damage: 0\n");
        MirrorDamageSettings damage = new MirrorDamageSettings(reader);

        assertEquals(DamageMode.OFF, damage.damageMode());
        assertEquals(ArmorDamageMode.OFF, damage.armorDamageMode());
        assertTrue(reader.getWarnings().isEmpty());
    }

    @Test
    void customOfSomethingStaysAsItIs() throws InvalidConfigurationException {
        ConfigReader reader = reader("config-version: 2\nmirror-damage:\n  damage-mode: custom\n"
                + "  custom-damage-hearts: 1.5\n  damage-armor-mode: mirror\n  custom-armor-damage: 0\n");
        MirrorDamageSettings damage = new MirrorDamageSettings(reader);

        assertEquals(DamageMode.CUSTOM, damage.damageMode());
        assertEquals(1.5, damage.customDamageHearts());
        assertEquals(ArmorDamageMode.MIRROR, damage.armorDamageMode());
        assertTrue(reader.getWarnings().isEmpty());
    }

    /** "Breaks at once": each point is rolled for with Unbreaking, a billion of them would stop the server. */
    @Test
    void customArmorDamageHasAnEnd() throws InvalidConfigurationException {
        ConfigReader reader = reader("config-version: 4\nmirror-damage:\n  damage-armor-mode: custom\n"
                + "  custom-armor-damage: 999999999\n");
        MirrorDamageSettings damage = new MirrorDamageSettings(reader);

        assertEquals(MirrorDamageSettings.MAX_CUSTOM_ARMOR_DAMAGE, damage.customArmorDamage());
        assertEquals("config-too-large", reader.getWarnings().getFirst().getMessageKey());
    }
}
