package de.elia.cameraplugin.cost;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link XpPoints}: what a player keeps of his experience once a start is
 * paid with points.
 */
class XpPointsTest {

    /**
     * Level, bar and total of a player - who is handed out nothing: points
     * handed out count as earned, and any other method throws here.
     */
    private static final class Experience {
        private int level;
        private float bar;
        private int total;

        private final Player player = (Player) Proxy.newProxyInstance(XpPointsTest.class.getClassLoader(),
                new Class<?>[]{Player.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "setLevel" -> level = (int) args[0];
                        case "setExp" -> {
                            float wanted = (float) args[0];
                            assertTrue(wanted >= 0.0f && wanted <= 1.0f, "bar " + wanted);
                            bar = wanted;
                        }
                        case "setTotalExperience" -> total = (int) args[0];
                        case "getLevel" -> {
                            return level;
                        }
                        case "getExp" -> {
                            return bar;
                        }
                        case "getExpToLevel" -> {
                            return level >= 31 ? 9 * level - 158 : level >= 16 ? 5 * level - 38 : 2 * level + 7;
                        }
                        default -> throw new UnsupportedOperationException(method.getName());
                    }
                    return null;
                });
    }

    @Test
    void pointsAreTheLevelsAndTheBarTheyStandFor() {
        Experience experience = new Experience();
        XpPoints.set(experience.player, 15);
        assertEquals(1, experience.level);
        assertEquals(8.0f / 9.0f, experience.bar, 1e-6f);
        assertEquals(15, experience.total);

        XpPoints.set(experience.player, 1395);
        assertEquals(30, experience.level);
        assertEquals(0.0f, experience.bar);
    }

    @Test
    void justEnoughForALevelIsThatLevelAndNotAFullBar() {
        Experience experience = new Experience();
        XpPoints.set(experience.player, 550);
        assertEquals(20, experience.level);
        assertEquals(0.0f, experience.bar);
    }

    @Test
    void whatIsPutDownIsWhatHeHas() {
        Experience experience = new Experience();
        for (int points : new int[]{0, 1, 6, 7, 351, 352, 353, 394, 1506, 1507, 1508, 30_971, 1_000_000}) {
            XpPoints.set(experience.player, points);
            assertEquals(points, XpPoints.total(experience.player), points + " points");
        }
    }

    @Test
    void lessThanNothingIsNothing() {
        Experience experience = new Experience();
        XpPoints.set(experience.player, -3);
        assertEquals(0, XpPoints.total(experience.player));
        assertEquals(0, experience.total);
    }
}
