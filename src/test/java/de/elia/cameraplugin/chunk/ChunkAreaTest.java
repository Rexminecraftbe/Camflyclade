package de.elia.cameraplugin.chunk;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ChunkArea}: the chunks a frozen camera keeps getting, in the shape
 * Paper sends the world in.
 */
class ChunkAreaTest {

    private static final UUID WORLD = UUID.randomUUID();

    /** Paper's check, written out the way the server has it, to hold the area against. */
    private static boolean paperSends(int centerX, int centerZ, int radius, int x, int z) {
        if (Math.max(Math.abs(x - centerX), Math.abs(z - centerZ)) > radius + 1) {
            return false;
        }
        long dx = Math.max(0, Math.abs(x - centerX) - 2);
        long dz = Math.max(0, Math.abs(z - centerZ) - 2);
        return dx * dx + dz * dz < (long) radius * radius;
    }

    @Test
    void theKeyOfAChunkIsTheOneOfPaperAndGivesItsCoordinatesBack() {
        for (int[] chunk : new int[][] {{0, 0}, {5, -7}, {-1, -1}, {Integer.MAX_VALUE, Integer.MIN_VALUE}, {-30000, 29999}}) {
            long key = ChunkArea.key(chunk[0], chunk[1]);
            assertEquals(chunk[0], ChunkArea.keyX(key));
            assertEquals(chunk[1], ChunkArea.keyZ(key));
            // Paper's Chunk.getChunkKey: x in the low half, z in the high one.
            assertEquals((long) chunk[0] & 0xFFFFFFFFL | ((long) chunk[1] & 0xFFFFFFFFL) << 32, key);
        }
    }

    @Test
    void theAreaReachesOneChunkPastTheRadiusAlongTheAxes() {
        ChunkArea area = ChunkArea.around(WORLD, 100, -40, 10);
        assertTrue(area.contains(100, -40));
        assertTrue(area.contains(111, -40));
        assertTrue(area.contains(89, -40));
        assertTrue(area.contains(100, -29));
        assertFalse(area.contains(112, -40));
        assertFalse(area.contains(100, -52));
    }

    @Test
    void itIsRoundAndNotSquare() {
        ChunkArea area = ChunkArea.around(WORLD, 0, 0, 10);
        assertTrue(area.contains(9, 9));
        assertFalse(area.contains(10, 10));
        assertFalse(area.contains(11, 11));
        assertTrue(area.contains(11, 6));
        assertFalse(area.contains(11, 7));
    }

    @Test
    void itHoldsEveryChunkPaperSendsAndNoOther() {
        for (int radius : new int[] {2, 3, 6, 10, 12, 32}) {
            ChunkArea area = ChunkArea.around(WORLD, -3, 7, radius);
            for (int x = -3 - radius - 4; x <= -3 + radius + 4; x++) {
                for (int z = 7 - radius - 4; z <= 7 + radius + 4; z++) {
                    assertEquals(paperSends(-3, 7, radius, x, z), area.contains(x, z),
                            "radius " + radius + " chunk " + x + " " + z);
                }
            }
        }
    }

    @Test
    void aRadiusBelowTheClientsSmallestCountsAsThat() {
        assertEquals(2, ChunkArea.around(WORLD, 0, 0, 0).radius());
        assertEquals(2, ChunkArea.around(WORLD, 0, 0, 1).radius());
        assertEquals(3, ChunkArea.around(WORLD, 0, 0, 3).radius());
    }

    @Test
    void theClientKeepsThreeChunksMoreThanTheRadius() {
        assertEquals(13, ChunkArea.around(WORLD, 0, 0, 10).clientKeeps());
        assertEquals(5, ChunkArea.around(WORLD, 0, 0, 2).clientKeeps());
        assertTrue(ChunkArea.keptAround(0, 0, 13, 13, -13));
        assertFalse(ChunkArea.keptAround(0, 0, 13, 14, 0));
        assertFalse(ChunkArea.keptAround(0, 0, 13, 0, -14));
    }

    @Test
    void everyChunkOfTheAreaIsOneTheClientKeepsAroundItsMiddle() {
        ChunkArea area = ChunkArea.around(WORLD, 4, 4, 8);
        for (int x = -20; x <= 30; x++) {
            for (int z = -20; z <= 30; z++) {
                if (area.contains(x, z)) {
                    assertTrue(ChunkArea.keptAround(4, 4, area.clientKeeps(), x, z), x + " " + z);
                }
            }
        }
    }
}
