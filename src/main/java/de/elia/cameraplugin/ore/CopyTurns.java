package de.elia.cameraplugin.ore;

import de.elia.cameraplugin.ore.CamOreHider.ChunkId;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * Whose chunk {@link CamOreHider} copies next: the camera players take turns,
 * each with the nearest chunk he waits for. All in one row as they came in,
 * whoever starts last would see the ores around him until the chunks far from
 * all the others are done.
 */
final class CopyTurns {

    /** The chunks each camera player waits for, nearest first as they came in; who had his turn goes to the end. */
    private final Map<UUID, Queue<ChunkId>> wanted = new LinkedHashMap<>();

    /** Puts a chunk behind the ones he waits for already. */
    void want(UUID player, ChunkId id) {
        wanted.computeIfAbsent(player, key -> new ArrayDeque<>()).add(id);
    }

    /** He waits for nothing any more. */
    void leave(UUID player) {
        wanted.remove(player);
    }

    void clear() {
        wanted.clear();
    }

    /**
     * The chunk whose turn it is, or {@code null} for none.
     *
     * @param waits whether a player still waits for a chunk: his client may
     *              have dropped it, or it was copied for somebody else
     */
    ChunkId next(BiPredicate<UUID, ChunkId> waits) {
        while (!wanted.isEmpty()) {
            Iterator<Map.Entry<UUID, Queue<ChunkId>>> first = wanted.entrySet().iterator();
            Map.Entry<UUID, Queue<ChunkId>> turn = first.next();
            UUID player = turn.getKey();
            Queue<ChunkId> his = turn.getValue();
            first.remove();
            ChunkId found = null;
            while (found == null && !his.isEmpty()) {
                ChunkId id = his.poll();
                if (waits.test(player, id)) {
                    found = id;
                }
            }
            if (!his.isEmpty()) {
                wanted.put(player, his);
            }
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
