package de.elia.cameraplugin.mob;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When it is day to a drowned, which then leaves everybody alone who is not in the water. */
class MobTargetingTest {

    @Test
    void clearDayIsBrightUntilTheTimeToSleep() {
        assertTrue(MobTargeting.isBrightOutside(0L, false, false));
        assertTrue(MobTargeting.isBrightOutside(12_541L, false, false));
        assertFalse(MobTargeting.isBrightOutside(12_542L, false, false));
        assertFalse(MobTargeting.isBrightOutside(23_459L, false, false));
        assertTrue(MobTargeting.isBrightOutside(23_460L, false, false));
    }

    @Test
    void rainShortensTheDayAndAThunderstormTakesIt() {
        assertTrue(MobTargeting.isBrightOutside(12_009L, true, false));
        assertFalse(MobTargeting.isBrightOutside(12_010L, true, false));
        assertFalse(MobTargeting.isBrightOutside(23_991L, true, false));
        assertFalse(MobTargeting.isBrightOutside(6_000L, true, true));
        // Thunder announced for later, while no rain falls, is no storm yet.
        assertTrue(MobTargeting.isBrightOutside(6_000L, false, true));
    }
}
