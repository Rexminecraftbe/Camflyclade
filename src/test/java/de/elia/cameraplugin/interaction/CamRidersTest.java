package de.elia.cameraplugin.interaction;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link CamInteractionGuard}: who gets off a player who starts camera mode,
 * and what of another plugin stays on him.
 */
class CamRidersTest {

    /** Who got off, in the order they did. */
    private final List<String> gotOff = new ArrayList<>();

    /** An entity with these on it, which takes itself off whatever carries it. */
    private <T extends Entity> T entity(Class<T> type, String name, Entity... carried) {
        return type.cast(Proxy.newProxyInstance(CamRidersTest.class.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getPassengers" -> List.of(carried);
                    case "leaveVehicle" -> gotOff.add(name);
                    default -> throw new UnsupportedOperationException(method.getName());
                }));
    }

    @Test
    void whoeverSitsOnHimGetsOff() {
        CamInteractionGuard.takeOffRiders(entity(Player.class, "carrier", entity(Player.class, "rider")));
        assertEquals(List.of("rider"), gotOff);
    }

    @Test
    void aSeatInBetweenAndATowerOfPlayersHideNobody() {
        Player top = entity(Player.class, "top");
        Entity seat = entity(TextDisplay.class, "seat", entity(Player.class, "middle", top));
        CamInteractionGuard.takeOffRiders(entity(Player.class, "carrier", seat));
        assertEquals(List.of("top", "middle"), gotOff);
    }

    @Test
    void theSignOfAnotherPluginStays() {
        CamInteractionGuard.takeOffRiders(entity(Player.class, "carrier", entity(TextDisplay.class, "sign")));
        assertEquals(List.of(), gotOff);
    }
}
