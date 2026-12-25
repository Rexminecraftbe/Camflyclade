package de.elia.cameraplugin.tour;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link Saddles}: a player who steers an animal is where he sits, not at its
 * feet, where the server puts him with every step of it.
 */
class SaddlesTest {

    private final UUID rider = UUID.randomUUID();
    private Entity animal = animal();
    private Location feet = new Location(null, 10.0, 64.0, 10.0, 0.0f, 0.0f);
    private Location at = feet.clone();

    private final Player player = (Player) Proxy.newProxyInstance(SaddlesTest.class.getClassLoader(),
            new Class<?>[]{Player.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getUniqueId" -> rider;
                case "getLocation" -> at.clone();
                case "getVehicle" -> animal;
                default -> throw new UnsupportedOperationException(method.getName());
            });

    /** Up to where the ground goes he sits in, as high as the player may be stuck in it. */
    private double ground = -100.0;
    private final Saddles saddles = new Saddles((stuck, where) -> where.getY() < ground);

    private Entity animal() {
        UUID id = UUID.randomUUID();
        return (Entity) Proxy.newProxyInstance(SaddlesTest.class.getClassLoader(), new Class<?>[]{Entity.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getLocation" -> feet.clone();
                    case "getHeight" -> 4.0;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private void assertPlace(double x, double y, double z) {
        Location place = saddles.placeOf(player);
        assertEquals(x, place.getX(), 1.0E-6);
        assertEquals(y, place.getY(), 1.0E-6);
        assertEquals(z, place.getZ(), 1.0E-6);
    }

    /** What the server does with a step of the animal he steers. */
    private void steerTo(double x, double y, double z, float yaw) {
        feet = new Location(null, x, y, z, yaw, 0.0f);
        at = feet.clone();
        at.setYaw(120.0f);
    }

    @Test
    void steeringHeStaysInTheSaddleHeWasSeenIn() {
        at = feet.clone().add(0.0, 3.3, 1.5);
        assertPlace(10.0, 67.3, 11.5);
        steerTo(10.0, 63.0, 14.0, 0.0f);
        assertPlace(10.0, 66.3, 15.5);
        // Turned west, the front of the animal is there.
        steerTo(9.0, 63.0, 14.0, 90.0f);
        assertPlace(7.5, 66.3, 14.0);
        // Seen in the saddle again, turned as it is.
        at = feet.clone().add(-1.5, 3.3, 0.0);
        assertPlace(7.5, 66.3, 14.0);
        steerTo(9.0, 63.0, 14.0, 180.0f);
        assertPlace(9.0, 66.3, 12.5);
    }

    @Test
    void neverSeenInItHeSitsNearTheTop() {
        steerTo(10.0, 64.0, 11.0, 45.0f);
        assertPlace(10.0, 67.4, 11.0);
        // The saddle of another animal does not count.
        at = feet.clone().add(0.0, 1.0, 0.0);
        assertPlace(10.0, 65.0, 11.0);
        animal = animal();
        steerTo(10.0, 64.0, 12.0, 45.0f);
        assertPlace(10.0, 67.4, 12.0);
    }

    @Test
    void aCameraIsNotPutBelowWhatCarriesHim() {
        // On ice: the boat stands on it, he sits in it.
        at = feet.clone().add(0.0, -0.4125, 0.2);
        assertPlace(10.0, 63.5875, 10.2);
        assertEquals(64.0, saddles.cameraAt(player).getY(), 1.0E-6);
        steerTo(12.0, 70.0, 10.0, 0.0f);
        assertPlace(12.0, 69.5875, 10.2);
        assertEquals(70.0, saddles.cameraAt(player).getY(), 1.0E-6);
        assertEquals(10.2, saddles.cameraAt(player).getZ(), 1.0E-6);
        // On an animal it is where he sits.
        at = feet.clone().add(0.0, 3.3, 0.0);
        assertEquals(73.3, saddles.cameraAt(player).getY(), 1.0E-6);
        animal = null;
        assertEquals(73.3, saddles.cameraAt(player).getY(), 1.0E-6);
    }

    @Test
    void outOfTheGroundAChairOfAPluginIsIn() {
        // A cloud half a block under the top of the block he seems to sit on.
        feet = new Location(null, 10.0, 63.5, 10.0, 0.0f, 0.0f);
        at = feet.clone().add(0.0, -0.1, 0.0);
        ground = 64.0;
        assertEquals(64.0, saddles.cameraAt(player).getY(), 1.0E-6);
        // On a stair, an armour stand far below, the step behind him up to 64.
        feet = new Location(null, 10.0, 61.0, 10.0, 0.0f, 0.0f);
        at = feet.clone().add(0.0, 1.9, 0.0);
        assertEquals(64.0, saddles.cameraAt(player).getY(), 1.0E-6);
        // No way out: where he is.
        ground = 70.0;
        assertEquals(62.9, saddles.cameraAt(player).getY(), 1.0E-6);
        // Nor is he moved on foot.
        animal = null;
        assertEquals(62.9, saddles.cameraAt(player).getY(), 1.0E-6);
    }

    @Test
    void onFootHeIsWhereHeStands() {
        animal = null;
        assertPlace(10.0, 64.0, 10.0);
    }
}
