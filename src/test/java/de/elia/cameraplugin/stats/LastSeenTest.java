package de.elia.cameraplugin.stats;

import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * {@link CamStats#lastSeen}: a player by his name among all who ever played,
 * several of whom may have had it.
 */
class LastSeenTest {

    private static OfflinePlayer player(String name, long lastPlayed) {
        return (OfflinePlayer) Proxy.newProxyInstance(LastSeenTest.class.getClassLoader(),
                new Class<?>[]{OfflinePlayer.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> name;
                    case "getLastPlayed" -> lastPlayed;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void foundWithoutRegardForCapitals() {
        OfflinePlayer alex = player("Alex", 1L);
        assertSame(alex, CamStats.lastSeen(new OfflinePlayer[]{player(null, 9L), player("Sam", 9L), alex}, "ALEX"));
        assertNull(CamStats.lastSeen(new OfflinePlayer[]{alex}, "Kim"));
        assertNull(CamStats.lastSeen(new OfflinePlayer[0], "Kim"));
    }

    @Test
    void ofSeveralTheOneHereLastHasTheName() {
        OfflinePlayer before = player("Alex", 1_000L);
        OfflinePlayer now = player("Alex", 2_000L);
        assertSame(now, CamStats.lastSeen(new OfflinePlayer[]{before, now}, "Alex"));
        assertSame(now, CamStats.lastSeen(new OfflinePlayer[]{now, before}, "Alex"));
    }
}
