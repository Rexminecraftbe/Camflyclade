package de.elia.cameraplugin.trail;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link CamTrail}: how many specks the lines of the flights shown to a viewer
 * are drawn with - as many as the client and the network can take, however
 * long the flights were.
 */
class CamTrailTest {

    private static final UUID WORLD_ID = UUID.randomUUID();
    private static final World WORLD = (World) Proxy.newProxyInstance(CamTrailTest.class.getClassLoader(),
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
        server((Server) Proxy.newProxyInstance(CamTrailTest.class.getClassLoader(), new Class<?>[]{Server.class},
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

    /** Where the specks of these flights are drawn along the x axis, by a viewer in the middle of them. */
    private static List<Double> drawn(FlightTrail... flights) {
        List<Double> specks = new ArrayList<>();
        Player viewer = (Player) Proxy.newProxyInstance(CamTrailTest.class.getClassLoader(),
                new Class<?>[]{Player.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getWorld" -> WORLD;
                    case "getLocation" -> new Location(WORLD, 0.0, 64.0, 0.0);
                    case "spawnParticle" -> {
                        specks.add((Double) args[1]);
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        CamTrail.draw(viewer, List.of(flights));
        return specks;
    }

    /** A flight to and fro between -50 and 50, a block at a time. */
    private static FlightTrail flight(int blocks) {
        FlightTrail trail = new FlightTrail(UUID.randomUUID(), "Alex", new Location(WORLD, 0.0, 64.0, 0.0));
        double x = 0.0;
        double way = 1.0;
        for (int i = 0; i < blocks; i++) {
            if (Math.abs(x + way) > 50.0) {
                way = -way;
            }
            Location from = new Location(WORLD, x, 64.0, 0.0);
            x += way;
            trail.moved(from, new Location(WORLD, x, 64.0, 0.0));
        }
        return trail;
    }

    @Test
    void manyLongFlightsStayWithinTheMostSpecks() {
        FlightTrail[] flights = Collections.nCopies(20, flight(1000)).toArray(new FlightTrail[0]);

        int specks = drawn(flights).size();

        // 2000 along the lines, and the two ends of each flight. A line may get one more, for what is left over.
        assertTrue(specks <= 2000 + 20 * 3, specks + " specks");
        assertTrue(specks >= 1900, specks + " specks");
    }

    @Test
    void shortFlightHasASpeckEveryHalfBlock() {
        List<Double> specks = drawn(flight(10));

        // 10 blocks, and the two ends.
        assertEquals(22, specks.size());
        for (int i = 0; i < 20; i++) {
            assertEquals(i * 0.5, specks.get(i), 1e-9);
        }
    }
}
