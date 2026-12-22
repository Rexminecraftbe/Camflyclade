package de.elia.cameraplugin.area;

import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CamAreaRulesTest {

    /** A piece from its first to its last block, the way the server hands it over. */
    private static BoundingBox piece(int firstX, int lastX) {
        return new BoundingBox(firstX, 48, 10, lastX, 57, 14);
    }

    @Test
    void lastBlocksOfAPieceBelongToIt() {
        BoundingBox corridor = CamAreaRules.wholeBlocks(piece(0, 18));

        assertEquals(new BoundingBox(0, 48, 10, 19, 58, 15), corridor);
        assertTrue(corridor.contains(18.5, 57.5, 14.5));
        assertFalse(corridor.contains(19.5, 57.5, 14.5));
        assertFalse(corridor.contains(-0.5, 48.5, 10.5));
    }

    @Test
    void piecesNextToEachOtherLeaveNoGap() {
        BoundingBox corridor = CamAreaRules.wholeBlocks(piece(0, 18));
        BoundingBox next = CamAreaRules.wholeBlocks(piece(19, 37));

        for (double x = 0.5; x < 38; x++) {
            assertTrue(corridor.contains(x, 50.5, 12.5) ^ next.contains(x, 50.5, 12.5), "at " + x);
        }
    }
}
