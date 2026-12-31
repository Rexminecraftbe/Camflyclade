package de.elia.cameraplugin.ore;

import de.elia.cameraplugin.ore.CamOreHider.ChunkId;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** {@link CopyTurns}: whose chunk is looked at for its ores next. */
class CopyTurnsTest {

    private static final UUID WORLD = UUID.randomUUID();
    private static final UUID FIRST = UUID.randomUUID();
    private static final UUID SECOND = UUID.randomUUID();

    private final CopyTurns turns = new CopyTurns();

    private static ChunkId chunk(int x) {
        return new ChunkId(WORLD, x, 0);
    }

    /** Four hundred chunks of one who started before do not keep the nearest ones of another waiting. */
    @Test
    void whoComesLastWaitsForNobodyElsesFarChunks() {
        for (int x = 0; x < 400; x++) {
            turns.want(FIRST, chunk(x));
        }
        turns.want(SECOND, chunk(1000));
        turns.want(SECOND, chunk(1001));

        List<ChunkId> order = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            order.add(turns.next((player, id) -> true));
        }
        assertEquals(List.of(chunk(0), chunk(1000), chunk(1), chunk(1001), chunk(2), chunk(3)), order);
    }

    @Test
    void whatHeNoLongerWaitsForCostsNoTurn() {
        turns.want(FIRST, chunk(0));
        turns.want(FIRST, chunk(1));
        turns.want(FIRST, chunk(2));
        turns.want(SECOND, chunk(10));

        assertEquals(chunk(2), turns.next((player, id) -> id.x() >= 2));
        assertEquals(chunk(10), turns.next((player, id) -> id.x() >= 2));
        assertNull(turns.next((player, id) -> true));
    }

    @Test
    void whoLeavesCameraModeIsPassedOver() {
        turns.want(FIRST, chunk(0));
        turns.want(SECOND, chunk(10));
        turns.leave(FIRST);

        assertEquals(chunk(10), turns.next((player, id) -> true));
        assertNull(turns.next((player, id) -> true));
    }
}
