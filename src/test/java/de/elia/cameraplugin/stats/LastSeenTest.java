package de.elia.cameraplugin.stats;

import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link CamStats#namesOf}: whose name everybody who ever played has, several
 * of whom may have had the same, and {@link CamStats#rename} as they come in.
 */
class LastSeenTest {

    private static final UUID ONE = new UUID(0L, 1L);
    private static final UUID TWO = new UUID(0L, 2L);

    private static OfflinePlayer player(UUID id, String name, long lastPlayed) {
        return (OfflinePlayer) Proxy.newProxyInstance(LastSeenTest.class.getClassLoader(),
                new Class<?>[]{OfflinePlayer.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getName" -> name;
                    case "getLastPlayed" -> lastPlayed;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void keptWithoutRegardForCapitals() {
        assertEquals(Map.of("alex", ONE, "sam", TWO), CamStats.namesOf(new OfflinePlayer[]{
                player(new UUID(0L, 3L), null, 9L), player(TWO, "Sam", 9L), player(ONE, "Alex", 1L)}));
        assertTrue(CamStats.namesOf(new OfflinePlayer[0]).isEmpty());
    }

    @Test
    void ofSeveralTheOneHereLastHasTheName() {
        OfflinePlayer before = player(ONE, "Alex", 1_000L);
        OfflinePlayer now = player(TWO, "ALEX", 2_000L);
        assertEquals(Map.of("alex", TWO), CamStats.namesOf(new OfflinePlayer[]{before, now}));
        assertEquals(Map.of("alex", TWO), CamStats.namesOf(new OfflinePlayer[]{now, before}));
    }

    /** Who comes in has the name he has now, and not the one from before. */
    @Test
    void whoComesInHasHisNewNameOnly() {
        Map<String, UUID> names = CamStats.namesOf(new OfflinePlayer[]{player(ONE, "Alex", 1L), player(TWO, "Sam", 1L)});
        CamStats.rename(names, ONE, "Kim");
        assertEquals(Map.of("kim", ONE, "sam", TWO), names);
        CamStats.rename(names, TWO, "Kim");
        assertEquals(Map.of("kim", TWO), names);
    }
}
