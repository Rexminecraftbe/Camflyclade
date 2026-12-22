package de.elia.cameraplugin.movement;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link CamBorderWall#isResent}: every block of the wall is sent again now
 * and then, however seldom it is looked at.
 */
class CamBorderWallTest {

    /** Every tenth of the turns of a block, as the wall has it. */
    private static final int TURNS = 10;

    @Test
    void everyBlockIsSentAgainEveryTenthTimeItsTurnComes() {
        for (long every = 1L; every <= 20L; every++) {
            for (int offset : new int[]{0, 1, 7, 12_345, -1, -98_765, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
                int turns = 0;
                int resent = 0;
                for (long look = 1L; look <= every * TURNS * 5; look++) {
                    if (Math.floorMod(look + offset, every) == 0) {
                        turns++;
                        resent += CamBorderWall.isResent(look, offset, every) ? 1 : 0;
                    }
                }
                assertEquals(TURNS * 5, turns);
                assertEquals(5, resent, "every " + every + ", offset " + offset);
            }
        }
    }
}
