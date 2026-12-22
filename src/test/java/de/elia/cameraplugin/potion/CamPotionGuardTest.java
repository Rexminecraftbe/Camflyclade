package de.elia.cameraplugin.potion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link CamPotionGuard}: how long an effect lasts that an arrow brings, and
 * how much a splash of instant health heals from further away.
 */
class CamPotionGuardTest {

    @Test
    void tippedArrowBringsAnEighthOfTheTimeOfItsPotion() {
        assertEquals(450, CamPotionGuard.scaledTicks(3600, 0.125));
        assertEquals(112, CamPotionGuard.scaledTicks(900, 0.125));
    }

    @Test
    void effectWithoutATimeLastsATick() {
        assertEquals(1, CamPotionGuard.scaledTicks(1, 0.125));
        assertEquals(1, CamPotionGuard.scaledTicks(0, 1.0));
    }

    @Test
    void splashOfHealingHealsInFullUpClose() {
        assertEquals(4, CamPotionGuard.splashHealing(0, 1.0));
        assertEquals(8, CamPotionGuard.splashHealing(1, 1.0));
    }

    @Test
    void splashOfHealingHealsLessFurtherAwayRoundedToAHalfHeart() {
        assertEquals(2, CamPotionGuard.splashHealing(0, 0.5));
        assertEquals(6, CamPotionGuard.splashHealing(1, 0.75));
        assertEquals(1, CamPotionGuard.splashHealing(0, 0.2));
        assertEquals(0, CamPotionGuard.splashHealing(0, 0.1));
    }
}
