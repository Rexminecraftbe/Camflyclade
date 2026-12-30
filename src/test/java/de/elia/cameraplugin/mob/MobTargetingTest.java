package de.elia.cameraplugin.mob;

import de.elia.cameraplugin.session.CameraPlayers;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * When it is day to a drowned, which then leaves everybody alone who is not in
 * the water, and to whom an experience orb flies past a camera.
 */
class MobTargetingTest {

    /** The metadata a vanish plugin puts on whom it hides. */
    private static final MetadataValue TRUE = (MetadataValue) Proxy.newProxyInstance(
            MobTargetingTest.class.getClassLoader(), new Class<?>[]{MetadataValue.class}, (proxy, method, args) -> true);

    private final CameraPlayers cameras = new CameraPlayers();
    private final MobTargeting targeting = new MobTargeting(null, null, null, cameras, null);
    private final List<Player> players = new ArrayList<>();
    /** Whom a vanish plugin hides. */
    private final Set<UUID> vanished = new HashSet<>();
    private final World world = (World) Proxy.newProxyInstance(MobTargetingTest.class.getClassLoader(),
            new Class<?>[]{World.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getPlayers" -> players;
                case "equals" -> proxy == args[0];
                case "hashCode" -> 1;
                default -> throw new UnsupportedOperationException(method.getName());
            });

    /** An entity of this world, so many blocks east of the orb of the tests. */
    private <T extends Entity> T entity(Class<T> type, double x, GameMode mode, boolean dead) {
        UUID id = UUID.randomUUID();
        return type.cast(Proxy.newProxyInstance(MobTargetingTest.class.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getWorld" -> world;
                    case "getLocation" -> new Location(world, x, 64, 0);
                    case "getUniqueId" -> id;
                    case "getGameMode" -> mode;
                    case "isDead" -> dead;
                    case "getMetadata" -> vanished.contains(id) ? List.of(TRUE) : List.of();
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> id.hashCode();
                    case "toString" -> "player at " + x;
                    default -> throw new UnsupportedOperationException(method.getName());
                }));
    }

    private Player player(double x, GameMode mode, boolean dead) {
        Player player = entity(Player.class, x, mode, dead);
        players.add(player);
        return player;
    }

    private Player camera(double x) {
        Player camera = player(x, GameMode.ADVENTURE, false);
        cameras.put(camera.getUniqueId(), null);
        return camera;
    }

    private Player nextFor(Player camera) {
        return targeting.nextNearest(entity(ExperienceOrb.class, 0, null, false), camera);
    }

    @Test
    void anOrbFliesPastTheCameraToTheNextPlayer() {
        Player camera = camera(2);
        player(7, GameMode.SURVIVAL, false);
        Player next = player(5, GameMode.SURVIVAL, false);
        assertSame(next, nextFor(camera));
    }

    @Test
    void neitherToAnotherCameraNorToASpectatorOrTheDead() {
        Player camera = camera(2);
        camera(3);
        player(4, GameMode.SPECTATOR, false);
        player(5, GameMode.SURVIVAL, true);
        assertNull(nextFor(camera));
    }

    /** The vanish plugin turns down whoever picks him - and has seen only the camera picked. */
    @Test
    void norToOneAVanishPluginHides() {
        Player camera = camera(2);
        vanished.add(player(4, GameMode.SURVIVAL, false).getUniqueId());
        assertNull(nextFor(camera));
        Player next = player(5, GameMode.SURVIVAL, false);
        assertSame(next, nextFor(camera));
    }

    @Test
    void norToSomebodyOutOfItsReachOrPassedOverByTheGame() {
        Player camera = camera(2);
        player(8, GameMode.SURVIVAL, false);
        player(1, GameMode.SURVIVAL, false);
        assertNull(nextFor(camera));
    }

    @Test
    void clearDayIsBrightUntilTheTimeToSleep() {
        assertTrue(MobTargeting.isBrightOutside(0L, false, false));
        assertTrue(MobTargeting.isBrightOutside(12_541L, false, false));
        assertFalse(MobTargeting.isBrightOutside(12_542L, false, false));
        assertFalse(MobTargeting.isBrightOutside(23_459L, false, false));
        assertTrue(MobTargeting.isBrightOutside(23_460L, false, false));
    }

    @Test
    void rainShortensTheDayAndAThunderstormTakesIt() {
        assertTrue(MobTargeting.isBrightOutside(12_009L, true, false));
        assertFalse(MobTargeting.isBrightOutside(12_010L, true, false));
        assertFalse(MobTargeting.isBrightOutside(23_991L, true, false));
        assertFalse(MobTargeting.isBrightOutside(6_000L, true, true));
        // Thunder announced for later, while no rain falls, is no storm yet.
        assertTrue(MobTargeting.isBrightOutside(6_000L, false, true));
    }
}
