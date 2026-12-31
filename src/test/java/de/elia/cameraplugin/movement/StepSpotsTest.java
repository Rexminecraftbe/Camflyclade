package de.elia.cameraplugin.movement;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@link FlightMedium#spotsOf}: where on its way a step is looked at. */
class StepSpotsTest {

    /** Two places have a distance only in a world, whichever it is. */
    private final World world = (World) Proxy.newProxyInstance(StepSpotsTest.class.getClassLoader(),
            new Class<?>[]{World.class}, (proxy, method, args) -> switch (method.getName()) {
                case "equals" -> proxy == args[0];
                case "hashCode" -> 1;
                case "getName", "toString" -> "world";
                default -> throw new UnsupportedOperationException(method.getName());
            });
    private final Location from = new Location(world, -3.0, 70.0, 5.0);

    @Test
    void aShortStepIsLookedAtWhereItEnds() {
        Location to = new Location(world, -2.5, 70.0, 5.0);
        List<Location> spots = FlightMedium.spotsOf(from, to);
        assertEquals(1, spots.size());
        assertSame(to, spots.getFirst());
        assertEquals(List.of(from), FlightMedium.spotsOf(from, from), "one that only turns the head");
    }

    @Test
    void aFastStepSkipsNoBlock() {
        Location to = new Location(world, -0.3, 70.0, 5.0);
        List<Location> spots = FlightMedium.spotsOf(from, to);
        assertSame(to, spots.getLast());
        Location last = from;
        for (Location spot : spots) {
            assertTrue(last.distance(spot) <= 1.0, last + " to " + spot);
            last = spot;
        }
        assertEquals(new Location(world, -3.0, 70.0, 5.0), from, "the step itself stays as it is");
        assertEquals(new Location(world, -0.3, 70.0, 5.0), to);
    }

    @Test
    void aStepAcrossTheWorldTakesNoMoreThanAFew() {
        List<Location> spots = FlightMedium.spotsOf(from, new Location(world, 100_000.0, 70.0, 5.0));
        assertTrue(spots.size() <= 8, String.valueOf(spots.size()));
    }
}
