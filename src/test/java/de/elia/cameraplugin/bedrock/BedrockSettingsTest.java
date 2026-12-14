package de.elia.cameraplugin.bedrock;

import de.elia.cameraplugin.config.ConfigReader;
import org.bukkit.Particle;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@code bedrock.glow-particle} as {@link BedrockSettings} reads it: dust in
 * the colour of the outline, none, or a particle that needs nothing but its
 * name.
 */
class BedrockSettingsTest {

    private static ConfigReader reader(String value) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(value == null ? "bedrock: {}\n" : "bedrock:\n  glow-particle: " + value + "\n");
        return new ConfigReader(config);
    }

    private static Particle glowParticle(ConfigReader reader) {
        return BedrockSettings.readGlowParticle(reader, "allowed");
    }

    private static List<String> notes(ConfigReader reader) {
        return reader.getWarnings().stream()
                .map(issue -> issue.format(issue.getMessageKey() + " {path}={value} {allowed} {used}"))
                .toList();
    }

    @Test
    void outlineIsDustInTheColourOfTheOutline() throws InvalidConfigurationException {
        assertEquals(Particle.DUST, glowParticle(reader("outline")));
        assertEquals(Particle.DUST, glowParticle(reader("Outline")));
        // A file without it draws the outline that way as well.
        assertEquals(Particle.DUST, glowParticle(reader(null)));
    }

    @Test
    void falseIsNoOutline() throws InvalidConfigurationException {
        assertNull(glowParticle(reader("false")));
        assertNull(glowParticle(reader("\"false\"")));
    }

    @Test
    void particleThatNeedsNothingButItsNameIsThatParticle() throws InvalidConfigurationException {
        ConfigReader reader = reader("minecraft:end_rod");

        assertEquals(Particle.END_ROD, glowParticle(reader));
        assertEquals(Particle.GLOW, glowParticle(reader("glow")));
        assertEquals(List.of(), notes(reader));
    }

    @Test
    void dustByNameAndUnknownNamesAreNotedAndDrawTheOutline() throws InvalidConfigurationException {
        // Dust by its name would come without a colour - that is what outline is for.
        ConfigReader dust = reader("dust");
        ConfigReader unknown = reader("leuchten");

        assertEquals(Particle.DUST, glowParticle(dust));
        assertEquals(Particle.DUST, glowParticle(unknown));
        assertEquals(List.of("config-unknown-value bedrock.glow-particle=dust allowed outline"), notes(dust));
        assertEquals(List.of("config-unknown-value bedrock.glow-particle=leuchten allowed outline"), notes(unknown));
    }
}
