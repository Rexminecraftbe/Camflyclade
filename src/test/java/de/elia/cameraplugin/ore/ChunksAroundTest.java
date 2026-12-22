package de.elia.cameraplugin.ore;

import de.elia.cameraplugin.ore.CamOreHider.ChunkId;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@link CamOreHider#chunksAround}: the chunks an ore near a block may lie in. */
class ChunksAroundTest {

    private static final UUID WORLD_ID = new UUID(0L, 1L);

    private static final World WORLD = (World) Proxy.newProxyInstance(ChunksAroundTest.class.getClassLoader(),
            new Class<?>[]{World.class}, (proxy, method, args) -> WORLD_ID);

    private static Block block(int x, int z) {
        return (Block) Proxy.newProxyInstance(ChunksAroundTest.class.getClassLoader(), new Class<?>[]{Block.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getWorld" -> WORLD;
                    case "getX" -> x;
                    case "getZ" -> z;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static ChunkId chunk(int x, int z) {
        return new ChunkId(WORLD_ID, x, z);
    }

    @Test
    void inTheMiddleOnlyItsOwn() {
        assertEquals(Set.of(chunk(0, 0)), CamOreHider.chunksAround(block(8, 8), 2));
        assertEquals(Set.of(chunk(0, 0)), CamOreHider.chunksAround(block(1, 14), 1));
    }

    @Test
    void atTheEdgeTheOneNextDoor() {
        assertEquals(Set.of(chunk(0, 0), chunk(-1, 0)), CamOreHider.chunksAround(block(1, 8), 2));
        assertEquals(Set.of(chunk(0, 0), chunk(0, 1)), CamOreHider.chunksAround(block(8, 15), 1));
    }

    @Test
    void inTheCornerTheOneOverItToo() {
        assertEquals(Set.of(chunk(0, 0), chunk(1, 0), chunk(0, 1), chunk(1, 1)),
                CamOreHider.chunksAround(block(15, 15), 1));
        assertEquals(Set.of(chunk(-1, -1), chunk(-2, -1), chunk(-1, -2), chunk(-2, -2)),
                CamOreHider.chunksAround(block(-15, -16), 2));
    }
}
