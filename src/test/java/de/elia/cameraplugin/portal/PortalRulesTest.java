package de.elia.cameraplugin.portal;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** {@link PortalRules}: which new portals open a remembered one again. */
class PortalRulesTest {

    private static final UUID WORLD_ID = UUID.randomUUID();
    private static final World WORLD = (World) Proxy.newProxyInstance(PortalRulesTest.class.getClassLoader(),
            new Class<?>[]{World.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getUID" -> WORLD_ID;
                case "getMinHeight" -> -64;
                case "getMaxHeight" -> 320;
                case "getBlockAt" -> args[0] instanceof Location at
                        ? block(at.getBlockX(), at.getBlockY(), at.getBlockZ())
                        : block((int) args[0], (int) args[1], (int) args[2]);
                case "equals" -> proxy == args[0];
                case "hashCode" -> WORLD_ID.hashCode();
                default -> throw new UnsupportedOperationException(method.getName());
            });

    @BeforeAll
    static void serverThatKnowsTheWorld() throws ReflectiveOperationException {
        server((Server) Proxy.newProxyInstance(PortalRulesTest.class.getClassLoader(), new Class<?>[]{Server.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getWorld" -> WORLD;
                    default -> throw new UnsupportedOperationException(method.getName());
                }));
    }

    @AfterAll
    static void noServer() throws ReflectiveOperationException {
        server(null);
    }

    private static void server(Server server) throws ReflectiveOperationException {
        Field field = Bukkit.class.getDeclaredField("server");
        field.setAccessible(true);
        field.set(null, server);
    }

    /** The world is empty: neither portal stands in it, which the rules take as they do the end. */
    private static Block block(int x, int y, int z) {
        return (Block) Proxy.newProxyInstance(PortalRulesTest.class.getClassLoader(), new Class<?>[]{Block.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getType" -> Material.AIR;
                    case "getX" -> x;
                    case "getY" -> y;
                    case "getZ" -> z;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static List<BlockState> newPortalAt(int x) {
        return List.of((BlockState) Proxy.newProxyInstance(PortalRulesTest.class.getClassLoader(),
                new Class<?>[]{BlockState.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getX" -> x;
                    case "getZ" -> 0;
                    default -> throw new UnsupportedOperationException(method.getName());
                }));
    }

    /** What is behind a portal that came out at x = 100, once a portal has been built over there. */
    private static String behindAfterNewPortalAt(int x) {
        PortalRules rules = new PortalRules();
        Location portal = new Location(WORLD, 1000.5, 64.0, 0.5);
        rules.rememberForbiddenArea(portal, "Swamp", new Location(WORLD, 100.5, 64.0, 0.5));
        assertEquals("Swamp", rules.forbiddenAreaBehind(portal, where -> "Swamp"));
        rules.forgetPortalsNear(WORLD, newPortalAt(x));
        return rules.forbiddenAreaBehind(portal, where -> "Swamp");
    }

    @Test
    void newPortalOnTheOtherSideOfWhereTheTripLeadsOpensItAgain() {
        // The trip leads to x = 0 and came out at 100; one at -60 is closer.
        assertNull(behindAfterNewPortalAt(-60));
        assertNull(behindAfterNewPortalAt(-156));
    }

    @Test
    void newPortalNoTripCouldTakeInsteadLeavesItShut() {
        assertEquals("Swamp", behindAfterNewPortalAt(-157));
        assertEquals("Swamp", behindAfterNewPortalAt(400));
    }
}
