package de.elia.cameraplugin.potion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link CamPotionGuard}: how long an effect lasts that an arrow brings, how
 * much a splash of instant health heals from further away, and which effect
 * lasts for good.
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
    void onlyAnEffectWithoutAnEndLastsForGood() {
        assertEquals(true, CamPotionGuard.isEndless(-1));
        assertEquals(true, CamPotionGuard.isEndless(Integer.MAX_VALUE));
        // Given with the longest time there is an hour ago: it runs down all the same.
        assertEquals(true, CamPotionGuard.isEndless(Integer.MAX_VALUE - 72_000));
        // The longest potion there is.
        assertEquals(false, CamPotionGuard.isEndless(9600));
        assertEquals(false, CamPotionGuard.isEndless(1));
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
