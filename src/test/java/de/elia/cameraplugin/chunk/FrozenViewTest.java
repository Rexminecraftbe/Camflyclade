package de.elia.cameraplugin.chunk;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static de.elia.cameraplugin.chunk.FrozenView.Kind.CENTER;
import static de.elia.cameraplugin.chunk.FrozenView.Kind.CHUNK;
import static de.elia.cameraplugin.chunk.FrozenView.Kind.FORGET;
import static de.elia.cameraplugin.chunk.FrozenView.Kind.LIGHT;
import static de.elia.cameraplugin.chunk.FrozenView.Kind.RESET;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link FrozenView}: which packets about chunks reach the client of a frozen
 * camera, and what the view then knows the client to have.
 */
class FrozenViewTest {

    private static final UUID WORLD = UUID.randomUUID();
    private static final ChunkArea START = ChunkArea.around(WORLD, 0, 0, 4);

    /** A view that starts with every chunk of the area, as the client had them. */
    private static FrozenView frozenAtStart() {
        List<Long> has = new ArrayList<>();
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                if (START.contains(x, z)) {
                    has.add(ChunkArea.key(x, z));
                }
            }
        }
        return new FrozenView(START, has);
    }

    @Test
    void onlyTheChunksOfTheAreaComeThrough() {
        FrozenView view = frozenAtStart();
        assertTrue(view.passes(CHUNK, 3, 0));
        assertTrue(view.passes(CHUNK, -5, 0));
        assertFalse(view.passes(CHUNK, 6, 0));
        assertFalse(view.passes(CHUNK, 40, -12));
    }

    @Test
    void theClientKeepsWhatItHasAndItsMiddleStaysPut() {
        FrozenView view = frozenAtStart();
        assertFalse(view.passes(FORGET, 0, 0));
        assertFalse(view.passes(FORGET, 9, 9));
        assertFalse(view.passes(CENTER, 2, 0));
        assertTrue(view.passes(CENTER, 0, 0));
        assertEquals(List.of(), view.missing(List.of(ChunkArea.key(0, 0), ChunkArea.key(3, 3)), null));
    }

    @Test
    void lightGoesOnlyToChunksTheClientHas() {
        FrozenView view = frozenAtStart();
        assertTrue(view.passes(LIGHT, 1, 1));
        assertFalse(view.passes(LIGHT, 20, 0));
    }

    @Test
    void whatWasHeldBackIsWhatTheClientLacks() {
        FrozenView view = frozenAtStart();
        assertFalse(view.passes(CHUNK, 20, 0));
        assertFalse(view.passes(CHUNK, 21, 0));
        List<Long> sent = List.of(ChunkArea.key(0, 0), ChunkArea.key(20, 0), ChunkArea.key(21, 0));
        assertEquals(List.of(ChunkArea.key(20, 0), ChunkArea.key(21, 0)), view.missing(sent, null));
        // Only the ones of an area, when it is given: the others would be held back again.
        ChunkArea there = ChunkArea.around(WORLD, 21, 0, 4);
        view.freezeAt(there);
        assertEquals(List.of(ChunkArea.key(21, 0), ChunkArea.key(20, 0)), view.missing(sent, there));
        assertEquals(List.of(), view.missing(sent, ChunkArea.around(WORLD, -50, 0, 4)));
    }

    @Test
    void aNewAreaLetsItsChunksThroughAndItsMiddleThrowsAwayWhatIsTooFar() {
        FrozenView view = frozenAtStart();
        ChunkArea there = ChunkArea.around(WORLD, 30, 0, 4);
        view.freezeAt(there);
        assertTrue(view.passes(CHUNK, 31, 1));
        assertFalse(view.passes(CHUNK, 0, 0));
        assertFalse(view.passes(CENTER, 0, 0));
        assertTrue(view.passes(CENTER, 30, 0));
        // The client threw away the start, which lies too far from the new middle.
        List<Long> sent = List.of(ChunkArea.key(0, 0), ChunkArea.key(31, 1));
        assertEquals(List.of(ChunkArea.key(0, 0)), view.missing(sent, null));
    }

    @Test
    void anotherWorldLetsEverythingThroughUntilItIsFrozenThere() {
        FrozenView view = frozenAtStart();
        assertTrue(view.passes(RESET, 0, 0));
        assertEquals(FrozenView.Mode.SETTLING, view.mode());
        assertTrue(view.passes(CHUNK, 100, 100));
        assertTrue(view.passes(CENTER, 100, 100));
        assertTrue(view.passes(FORGET, 100, 100));
        assertTrue(view.passes(CHUNK, 101, 100));
        // Nothing of the old world is left in the client.
        assertEquals(List.of(ChunkArea.key(0, 0)), view.missing(List.of(ChunkArea.key(0, 0)), null));
        view.freezeAt(ChunkArea.around(WORLD, 100, 100, 4));
        assertEquals(FrozenView.Mode.FROZEN, view.mode());
        assertFalse(view.passes(CHUNK, 200, 100));
        assertEquals(List.of(), view.missing(List.of(ChunkArea.key(101, 100)), null));
    }

    @Test
    void afterTheEndEverythingComesThroughAndIsCounted() {
        FrozenView view = frozenAtStart();
        assertFalse(view.passes(CHUNK, 20, 0));
        view.track();
        assertTrue(view.passes(CHUNK, 50, 0));
        assertTrue(view.passes(FORGET, 1, 0));
        assertTrue(view.passes(CENTER, 50, 0));
        assertTrue(view.passes(LIGHT, 99, 99));
        assertTrue(view.passes(RESET, 0, 0));
        assertEquals(FrozenView.Mode.TRACKING, view.mode());
    }

    @Test
    void whatTheClientKeptBeyondTheServersViewIsFound() {
        FrozenView view = frozenAtStart();
        view.track();
        // The server has moved on: it sends the chunks over there and takes
        // the client to have only those and the middle of the start.
        assertTrue(view.passes(CHUNK, 6, 0));
        List<Long> sent = List.of(ChunkArea.key(0, 0), ChunkArea.key(6, 0));
        List<Long> extra = view.extra(sent);
        assertFalse(extra.contains(ChunkArea.key(0, 0)));
        assertFalse(extra.contains(ChunkArea.key(6, 0)));
        assertTrue(extra.contains(ChunkArea.key(-4, 0)));
        view.forgot(ChunkArea.key(-4, 0));
        assertFalse(view.extra(sent).contains(ChunkArea.key(-4, 0)));
    }
}
