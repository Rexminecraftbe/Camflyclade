package de.elia.cameraplugin.chunk;

import java.util.UUID;

/**
 * The chunks a frozen camera still gets, see {@link CamChunkFreeze}: the ones
 * around one chunk, as far as the server sends the world to a client.
 *
 * <p>The shape is the one Paper sends in, so the area is exactly what the
 * client had when the camera froze: a circle of {@link #radius} chunks
 * around the centre, two chunks wider along the axes and the diagonals than
 * the radius alone, see {@link #contains}. A square would let the camera see
 * past its start at the corners, a smaller circle would never take back a
 * chunk at the rim that the client got at the start.</p>
 *
 * @param world   the world of the area
 * @param centerX the chunk in the middle
 * @param centerZ the chunk in the middle
 * @param radius  how many chunks the server sends around the middle, its
 *                view distance for the player
 */
record ChunkArea(UUID world, int centerX, int centerZ, int radius) {

    /** The smallest radius the client works with, whatever the server sends. */
    private static final int CLIENT_MIN_RADIUS = 2;

    /** How many chunks the client keeps beyond the radius the server sends. */
    private static final int CLIENT_SPARE = 3;

    /** The area around a chunk; a radius below the client's smallest counts as that. */
    static ChunkArea around(UUID world, int chunkX, int chunkZ, int radius) {
        return new ChunkArea(world, chunkX, chunkZ, Math.max(CLIENT_MIN_RADIUS, radius));
    }

    /** One number for a chunk, the one Paper and the game use. */
    static long key(int x, int z) {
        return (x & 0xFFFFFFFFL) | (z & 0xFFFFFFFFL) << 32;
    }

    static int keyX(long key) {
        return (int) key;
    }

    static int keyZ(long key) {
        return (int) (key >>> 32);
    }

    /**
     * Whether the server sends this chunk to a client standing in the middle
     * of the area.
     *
     * <p>Paper sends a chunk when it lies no further than one chunk past the
     * radius on either axis, and within the radius once two chunks are taken
     * off each axis: the game's {@code ChunkTrackingView.isWithinDistance},
     * with the chunks next to the border.</p>
     */
    boolean contains(int x, int z) {
        int dx = Math.abs(x - centerX);
        int dz = Math.abs(z - centerZ);
        if (Math.max(dx, dz) > radius + 1) {
            return false;
        }
        long nearX = Math.max(0, dx - 2);
        long nearZ = Math.max(0, dz - 2);
        return nearX * nearX + nearZ * nearZ < (long) radius * radius;
    }

    boolean isCenter(int x, int z) {
        return x == centerX && z == centerZ;
    }

    /**
     * How many chunks around its middle a client keeps, when the middle is
     * the middle of this area: the client throws away every chunk further
     * out, and ignores one that comes from out there. The client counts from
     * the radius the server told it, which is never smaller than the one the
     * server sends with - so this may be less than the client really keeps,
     * never more.
     */
    int clientKeeps() {
        return Math.max(CLIENT_MIN_RADIUS, radius) + CLIENT_SPARE;
    }

    /** Whether a client centred on {@code (centerX, centerZ)} with {@link #clientKeeps()} keeps this chunk. */
    static boolean keptAround(int centerX, int centerZ, int keeps, int x, int z) {
        return Math.abs(x - centerX) <= keeps && Math.abs(z - centerZ) <= keeps;
    }
}
