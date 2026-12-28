package de.elia.cameraplugin.spot;

import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.ConfigReader;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@link SpotViews} on {@code storage: memory}: who counted at a spot a moment ago waits. */
class SpotViewsTest {

    private final UUID owner = UUID.randomUUID();
    private final UUID viewer = UUID.randomUUID();
    private SpotViews views;

    @BeforeEach
    void inMemory() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("storage: memory\nviewpoints:\n  views-cooldown-minutes: 10\n");
        CamSettings settings = new CamSettings(null, null);
        Field spots = CamSettings.class.getDeclaredField("spots");
        spots.setAccessible(true);
        spots.set(settings, new SpotSettings(new ConfigReader(config)));
        views = new SpotViews(null, null, settings);
        assertTrue(views.count(owner, "house", viewer));
        assertTrue(views.count(owner, "house/2", viewer));
    }

    @Test
    void deletedSpotLeavesTheWaitAtOneWhoseNameGoesOnWithASlash() {
        views.deleted(owner, "house");

        assertFalse(views.count(owner, "house/2", viewer));
        assertEquals(1L, views.of(owner, "house/2"));
        assertTrue(views.count(owner, "house", viewer));
    }

    @Test
    void renamedSpotTakesOnlyItsOwnWaitAlong() {
        views.renamed(owner, "house", "tower");

        assertFalse(views.count(owner, "house/2", viewer));
        assertFalse(views.count(owner, "tower", viewer));
        assertTrue(views.count(owner, "tower/2", viewer));
        assertEquals(1L, views.of(owner, "tower"));
    }
}
