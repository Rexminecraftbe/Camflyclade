package de.elia.cameraplugin.mirrordamage;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link AttackerAftermath}: how high a mace with Wind Burst throws whoever
 * struck a body with it.
 */
class AttackerAftermathTest {

    @Test
    void windBurstThrowsAsHighAsInTheGame() {
        assertEquals(1.2, AttackerAftermath.windBurst(1));
        assertEquals(1.75, AttackerAftermath.windBurst(2));
        assertEquals(2.2, AttackerAftermath.windBurst(3));
        // Only a command gives more than that: the game goes on evenly there.
        assertEquals(2.55, AttackerAftermath.windBurst(4), 1e-9);
    }
}
