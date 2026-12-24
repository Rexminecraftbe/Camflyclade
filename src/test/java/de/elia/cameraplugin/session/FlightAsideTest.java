package de.elia.cameraplugin.session;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link FlightAside}: what another plugin sees of the flight of a player in
 * the tick after his game mode changed, and that he has it back after it.
 */
class FlightAsideTest {

    private GameMode mode = GameMode.SURVIVAL;
    private boolean online = true;
    private boolean mayFly;
    private boolean flying;

    private final Player player = (Player) Proxy.newProxyInstance(FlightAsideTest.class.getClassLoader(),
            new Class<?>[]{Player.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getGameMode" -> mode;
                case "isOnline" -> online;
                case "getAllowFlight" -> mayFly;
                case "isFlying" -> flying;
                case "setAllowFlight" -> {
                    mayFly = (boolean) args[0];
                    flying &= mayFly;
                    yield null;
                }
                case "setFlying" -> {
                    // The server refuses it with an exception, too.
                    assertTrue(mayFly || !(boolean) args[0], "flying without being allowed to");
                    flying = (boolean) args[0];
                    yield null;
                }
                default -> throw new UnsupportedOperationException(method.getName());
            });

    @Test
    void nobodySeesTheFlightInBetweenAndItComesBack() {
        mayFly = true;
        flying = true;
        FlightAside flight = new FlightAside(player);
        flight.take();
        assertFalse(mayFly);
        // A plugin that lets players fly in a region gives him that flight.
        player.setAllowFlight(true);
        flight.giveBack();
        assertTrue(mayFly);
        assertTrue(flying);
    }

    @Test
    void onTheGroundHeStaysThere() {
        mayFly = true;
        FlightAside flight = new FlightAside(player);
        flight.take();
        flight.giveBack();
        assertTrue(mayFly);
        assertFalse(flying);
    }

    @Test
    void whoMayNotFlyGetsNothing() {
        FlightAside flight = new FlightAside(player);
        flight.take();
        flight.giveBack();
        assertFalse(mayFly);
    }

    @Test
    void theFlightOfCreativeModeStays() {
        mode = GameMode.CREATIVE;
        mayFly = true;
        flying = true;
        FlightAside flight = new FlightAside(player);
        flight.take();
        assertEquals(true, mayFly && flying);
    }

    @Test
    void whoLeftTheServerIsLeftAlone() {
        mayFly = true;
        FlightAside flight = new FlightAside(player);
        flight.take();
        online = false;
        flight.giveBack();
        assertFalse(mayFly);
    }
}
