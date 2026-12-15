package de.elia.cameraplugin.chunk;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the client of one frozen camera has and is to get, and the decision
 * on every packet about chunks that goes out to it, see {@link CamChunkFreeze}.
 *
 * <p>The decisions come on the thread of the connection, everything else on
 * the main thread, so every method holds the lock of the view. Nothing in
 * here knows the server: the filter of {@link ChunkHook} reads the packets and
 * asks with plain numbers, which is also what the tests do.</p>
 */
final class FrozenView {

    /** What a packet about chunks says, as far as the view cares. */
    enum Kind {
        /** A chunk, with its blocks and light. */
        CHUNK,
        /** The client is to throw a chunk away. */
        FORGET,
        /** The middle of the chunks the client keeps. */
        CENTER,
        /** New light for a chunk the client has. */
        LIGHT,
        /** The client throws every chunk away: another world, or the game started over. */
        RESET
    }

    /** What the filter does. */
    enum Mode {
        /** Only the chunks of the area come through, and nothing is thrown away. */
        FROZEN,
        /**
         * The client is in another world: everything comes through until the
         * main thread freezes the view there, see {@link CamChunkFreeze}.
         */
        SETTLING,
        /**
         * Camera mode has ended: everything comes through, and the view only
         * keeps count of what the client has, until the chunks it lacks have
         * been sent again.
         */
        TRACKING
    }

    private ChunkArea area;
    private Mode mode = Mode.FROZEN;
    /** The chunks the client has, as far as this view knows. */
    private final Set<Long> clientHas = new HashSet<>();

    /**
     * @param area what the camera sees from now on
     * @param has  the chunks the client has right now
     */
    FrozenView(ChunkArea area, Collection<Long> has) {
        this.area = area;
        clientHas.addAll(has);
    }

    /**
     * Whether a packet of this kind about this chunk goes on to the client,
     * and what it changes about what the client has. On the thread of the
     * connection.
     */
    synchronized boolean passes(Kind kind, int x, int z) {
        boolean frozen = mode == Mode.FROZEN;
        switch (kind) {
            case CHUNK -> {
                if (frozen && !area.contains(x, z)) {
                    return false;
                }
                clientHas.add(ChunkArea.key(x, z));
                return true;
            }
            case FORGET -> {
                if (frozen) {
                    // The client keeps what it saw at the start.
                    return false;
                }
                clientHas.remove(ChunkArea.key(x, z));
                return true;
            }
            case CENTER -> {
                if (frozen && !area.isCenter(x, z)) {
                    // The middle stays where the area is: the client would
                    // throw away what lies far from the camera.
                    return false;
                }
                int keeps = area.clientKeeps();
                clientHas.removeIf(key -> !ChunkArea.keptAround(x, z, keeps, ChunkArea.keyX(key), ChunkArea.keyZ(key)));
                return true;
            }
            case LIGHT -> {
                // Light for a chunk the client lacks would only pile up in it.
                return !frozen || clientHas.contains(ChunkArea.key(x, z));
            }
            case RESET -> {
                clientHas.clear();
                if (frozen) {
                    mode = Mode.SETTLING;
                }
                return true;
            }
            default -> {
                return true;
            }
        }
    }

    /** The area the camera sees now. */
    synchronized ChunkArea area() {
        return area;
    }

    synchronized Mode mode() {
        return mode;
    }

    /** From now on the camera sees this area, and nothing else comes through. */
    synchronized void freezeAt(ChunkArea next) {
        area = next;
        mode = Mode.FROZEN;
    }

    /** Camera mode has ended: everything comes through, and the view keeps count. */
    synchronized void track() {
        mode = Mode.TRACKING;
    }

    /**
     * The chunks the server takes the client to have and the client lacks,
     * the nearest to the middle of the area first. Only those inside the
     * area when it is given: the filter would hold back any other.
     *
     * @param sent   what the server takes the client to have
     * @param within the area the chunks are to lie in, or {@code null} for all
     */
    synchronized List<Long> missing(Collection<Long> sent, ChunkArea within) {
        List<Long> missing = new ArrayList<>();
        for (Long key : sent) {
            if (!clientHas.contains(key)
                    && (within == null || within.contains(ChunkArea.keyX(key), ChunkArea.keyZ(key)))) {
                missing.add(key);
            }
        }
        ChunkArea from = within != null ? within : area;
        missing.sort((a, b) -> Long.compare(distance(from, a), distance(from, b)));
        return missing;
    }

    /**
     * The chunks the client has and the server does not take it to have:
     * kept while the camera was frozen, and never thrown away since. The
     * server would neither send them again nor have them forgotten.
     */
    synchronized List<Long> extra(Collection<Long> sent) {
        Set<Long> server = new HashSet<>(sent);
        List<Long> extra = new ArrayList<>();
        for (Long key : clientHas) {
            if (!server.contains(key)) {
                extra.add(key);
            }
        }
        return extra;
    }

    /** That the client threw a chunk away, told by the plugin itself. */
    synchronized void forgot(long key) {
        clientHas.remove(key);
    }

    private static long distance(ChunkArea area, long key) {
        long dx = ChunkArea.keyX(key) - (long) area.centerX();
        long dz = ChunkArea.keyZ(key) - (long) area.centerZ();
        return dx * dx + dz * dz;
    }
}
