package de.elia.cameraplugin.movement;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link CamMovementGuard#turnedBack}: which step of a camera another plugin
 * turned back, and which it sent on a trip.
 */
class TurnedBackStepTest {

    private final World world = world("world");
    private final Location from = new Location(world, 4.99, 70.9, 8.01, 30.0f, 10.0f);
    private final Location sent = new Location(world, 5.4, 70.9, 8.01, 30.0f, 10.0f);

    /** A world that knows its name and which one it is. */
    private static World world(String name) {
        return (World) Proxy.newProxyInstance(TurnedBackStepTest.class.getClassLoader(), new Class<?>[]{World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> name.hashCode();
                    case "getName", "toString" -> name;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void theMiddleOfTheBlockItCameFromIsNoTrip() {
        // As WorldGuard has it at the edge of a region he may not enter.
        assertTrue(CamMovementGuard.turnedBack(from, sent, new Location(world, 4.5, 70.0, 8.5, 30.0f, 10.0f)));
        assertTrue(CamMovementGuard.turnedBack(from, sent, from.clone()));
    }

    @Test
    void aStepNobodyChangedGoesOn() {
        assertFalse(CamMovementGuard.turnedBack(from, sent, sent.clone()));
        Location far = new Location(world, 5.4, 70.9, 30.0);
        assertFalse(CamMovementGuard.turnedBack(from, far, far.clone()));
    }

    @Test
    void aStepSentFarAwayOrIntoAnotherWorldIsATrip() {
        assertFalse(CamMovementGuard.turnedBack(from, sent, new Location(world, 100.0, 70.0, 8.0)));
        assertFalse(CamMovementGuard.turnedBack(from, sent, new Location(world("nether"), 4.5, 70.0, 8.5)));
        assertFalse(CamMovementGuard.turnedBack(from, sent, null));
    }
}
