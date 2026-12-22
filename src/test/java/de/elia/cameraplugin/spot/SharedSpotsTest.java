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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link SharedSpots} on {@code storage: memory}: a page of the menu holds the
 * share it was drawn with, and its owner may take the spot back while it is
 * open.
 */
class SharedSpotsTest {

    private final UUID owner = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final Spot tower = new Spot("tower", "world", 0, 64, 0, 0f, 0f, 0L, null, null);
    private SharedSpots shared;

    @BeforeEach
    void inMemory() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("storage: memory\n");
        CamSettings settings = new CamSettings(null, null);
        Field spots = CamSettings.class.getDeclaredField("spots");
        spots.setAccessible(true);
        spots.set(settings, new SpotSettings(new ConfigReader(config)));
        shared = new SharedSpots(null, null, settings);
    }

    @Test
    void shareThatWasTakenBackIsNoLongerCurrent() {
        shared.share(owner, "Alex", tower, friend, "Sam");
        Share drawn = shared.offeredTo(friend).get(0);
        assertSame(drawn, shared.current(drawn));

        shared.deleted(owner, tower.key());

        assertNull(shared.current(drawn));
    }

    @Test
    void decliningWhatIsGoneAlreadyDoesNotFail() {
        shared.share(owner, "Alex", tower, friend, "Sam");
        Share drawn = shared.offeredTo(friend).get(0);
        shared.deleted(owner, tower.key());

        shared.decline(drawn, friend);

        assertTrue(shared.of(owner).isEmpty());
    }

    @Test
    void decliningWhatIsGoneKeepsTheOtherSharesOfItsOwner() {
        shared.share(owner, "Alex", tower, friend, "Sam");
        Share drawn = shared.offeredTo(friend).get(0);
        shared.deleted(owner, tower.key());
        shared.share(owner, "Alex", tower.withName("castle"), null, null);

        shared.decline(drawn, friend);

        assertEquals(1, shared.of(owner).size());
        assertFalse(shared.publicSpots().isEmpty());
    }
}
