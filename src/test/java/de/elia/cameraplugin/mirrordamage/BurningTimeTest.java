package de.elia.cameraplugin.mirrordamage;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link DamageMirror#burningTicks}: how long a hit on the body sets its
 * player on fire, with the attribute Fire Protection lowers by 0.15 a level.
 */
class BurningTimeTest {

    @Test
    void fireProtectionHasTheFireOutSooner() {
        assertEquals(160, DamageMirror.burningTicks(160, 1.0));
        assertEquals(64, DamageMirror.burningTicks(160, 0.4));
        assertEquals(85, DamageMirror.burningTicks(100, 0.8499));
    }

    @Test
    void withEnoughOfItNothingBurns() {
        assertEquals(0, DamageMirror.burningTicks(160, 0.0));
    }
}
