package de.elia.cameraplugin.teleport;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The spot {@code /back} of EssentialsX takes a player to, read and written without its classes. */
class EssentialsBackTest {

    /** What the plugin offers, as far as it is needed: its methods and their names. */
    public static final class Essentials {
        private final User user;

        Essentials(User user) {
            this.user = user;
        }

        public User getUser(Object base) {
            throw new AssertionError("the one for a player is meant");
        }

        public User getUser(Player player) {
            return user;
        }
    }

    public static final class User {
        private Location last;
        private int flightTick = -1;

        public int getFlightTick() {
            return flightTick;
        }

        public void setFlightTick(int tick) {
            flightTick = tick;
        }

        public Location getLastLocation() {
            return last;
        }

        public void setLastLocation() {
            throw new AssertionError("writes down where he is, the camera");
        }

        public void setLastLocation(Location spot) {
            last = spot;
        }
    }

    private static final Player PLAYER = (Player) Proxy.newProxyInstance(EssentialsBackTest.class.getClassLoader(),
            new Class<?>[]{Player.class}, (proxy, method, args) -> null);

    @Test
    void readsAndWritesTheSpot() {
        User user = new User();
        EssentialsBack back = new EssentialsBack(() -> new Essentials(user));
        assertNull(back.spotOf(PLAYER));
        Location body = new Location(null, 1.5, 64.0, -2.5);
        back.set(PLAYER, body);
        assertEquals(body, user.last);
        assertEquals(body, back.spotOf(PLAYER));
    }

    @Test
    void takesTheFlightOfTheCameraOutOfWhatItNotedDown() {
        // The tick it wrote down for one who flies; what he has now; what is right for him.
        Object[][] cases = {{812, false, false, -1}, {812, true, false, -812}, {812, true, true, 812},
                {-812, false, false, -1}, {-1, true, true, -1}, {-1, false, false, -1}};
        for (Object[] each : cases) {
            User user = new User();
            user.flightTick = (int) each[0];
            Player player = (Player) Proxy.newProxyInstance(EssentialsBackTest.class.getClassLoader(),
                    new Class<?>[]{Player.class}, (proxy, method, args) -> switch (method.getName()) {
                        case "getAllowFlight" -> each[1];
                        case "isFlying" -> each[2];
                        default -> null;
                    });
            new EssentialsBack(() -> new Essentials(user)).noteFlight(player);
            assertEquals(each[3], user.flightTick, java.util.Arrays.toString(each));
        }
    }

    @Test
    void isSilentWithoutThePluginOrWithOneThatIsDifferent() {
        Location body = new Location(null, 1.5, 64.0, -2.5);
        for (EssentialsBack back : new EssentialsBack[]{new EssentialsBack(() -> null),
                new EssentialsBack(Object::new), new EssentialsBack(() -> new Essentials(null))}) {
            assertNull(back.spotOf(PLAYER));
            assertDoesNotThrow(() -> back.set(PLAYER, body));
            assertDoesNotThrow(() -> back.noteFlight(PLAYER));
        }
    }
}
