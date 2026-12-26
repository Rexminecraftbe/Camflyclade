package de.elia.cameraplugin.trail;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link FlightTrail}: where the line of a flight goes on and where it breaks
 * off, for a guest on a tour, whose camera is taken after the way of his
 * guide.
 */
class FlightTrailTest {

    private static final double REACH = 6.0;
    private static final UUID WORLD_ID = UUID.randomUUID();
    private static final World WORLD = (World) Proxy.newProxyInstance(FlightTrailTest.class.getClassLoader(),
            new Class<?>[]{World.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getUID" -> WORLD_ID;
                case "getName" -> "world";
                case "equals" -> proxy == args[0];
                case "hashCode" -> WORLD_ID.hashCode();
                default -> throw new UnsupportedOperationException(method.getName());
            });

    /** A spot asks the server whether its world is loaded. */
    @BeforeAll
    static void serverThatKnowsTheWorld() throws ReflectiveOperationException {
        server((Server) Proxy.newProxyInstance(FlightTrailTest.class.getClassLoader(), new Class<?>[]{Server.class},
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

    private static Location at(double x) {
        return new Location(WORLD, x, 64.0, 0.0);
    }

    private static FlightTrail trail() {
        return new FlightTrail(UUID.randomUUID(), "Alex", at(0.0));
    }

    @Test
    void stepsOfTheGuideThatComeUnevenlyAreOneLine() {
        FlightTrail trail = trail();
        double x = 0.0;
        for (int i = 0; i < 50; i++) {
            // The network: one step, none, then two at once.
            for (double step : new double[]{1.0, 0.0, 2.0}) {
                x += step;
                trail.led(at(x), REACH);
            }
        }

        assertEquals(1, trail.pieces().size());
        assertEquals(150.0, trail.distanceFlown(), 1e-6);
    }

    @Test
    void jumpOfTheGuideBreaksTheLineOff() {
        FlightTrail trail = trail();
        trail.led(at(2.0), REACH);
        trail.led(at(50.0), REACH);
        trail.led(at(51.0), REACH);

        assertEquals(2, trail.pieces().size());
        assertEquals(3.0, trail.distanceFlown(), 1e-6);
    }

    @Test
    void endAheadOfTheLastStepBehindAGuideStaysOnTheLine() {
        FlightTrail trail = trail();
        trail.led(at(2.0), REACH);
        trail.end(at(4.0), true);

        assertEquals(1, trail.pieces().size());
        assertEquals(4.0, trail.distanceFlown(), 1e-6);
    }

    @Test
    void endAfterHeLeftTheGuideIsNoStepBackToHisOwnCamera() {
        FlightTrail trail = trail();
        trail.led(at(5.0), REACH);
        trail.end(at(1.0), false);

        assertEquals(2, trail.pieces().size());
        assertEquals(5.0, trail.distanceFlown(), 1e-6);
    }

    @Test
    void lineFromAFileLiesInTheWorldOfItsIdOrItsName() {
        // Made anew under its name, a world has another id.
        assertTrue(fromFile("world", UUID.randomUUID()).isIn(WORLD));
        assertTrue(fromFile("world", null).isIn(WORLD));
        assertTrue(fromFile("renamed", WORLD_ID).isIn(WORLD));
        assertFalse(fromFile("world_nether", UUID.randomUUID()).isIn(WORLD));
    }

    private static FlightTrail.Piece fromFile(String world, UUID id) {
        return FlightTrail.piecesOf(List.of(new TrailFile.Line(world, id, new double[]{0.0, 64.0, 0.0}))).get(0);
    }

    @Test
    void stepOfHisOwnThatStartsSomewhereElseBreaksItOff() {
        FlightTrail trail = trail();
        trail.moved(at(0.0), at(1.0));
        trail.moved(at(1.0), at(2.0));
        trail.moved(at(4.0), at(5.0));

        assertEquals(2, trail.pieces().size());
        assertEquals(3.0, trail.distanceFlown(), 1e-6);
    }
}
