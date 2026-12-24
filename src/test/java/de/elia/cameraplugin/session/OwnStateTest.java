package de.elia.cameraplugin.session;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link OwnState}: with which game mode and flight a player comes out of
 * camera mode where a teleport carries him off, past a plugin that gives both
 * to whoever stands in a region - and what is his once he has left it.
 */
class OwnStateTest {

    private static final GameMode CAMERA = GameMode.ADVENTURE;

    private final UUID id = UUID.randomUUID();
    private GameMode mode = CAMERA;
    private boolean mayFly = true;
    private boolean flying = true;

    private final Player player = (Player) Proxy.newProxyInstance(OwnStateTest.class.getClassLoader(),
            new Class<?>[]{Player.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getUniqueId" -> id;
                case "getGameMode" -> mode;
                case "getAllowFlight" -> mayFly;
                case "isFlying" -> flying;
                case "setGameMode" -> {
                    mode = (GameMode) args[0];
                    mayFly = mode == GameMode.CREATIVE;
                    flying &= mayFly;
                    yield null;
                }
                case "setAllowFlight" -> {
                    mayFly = (boolean) args[0];
                    flying &= mayFly;
                    yield null;
                }
                case "setFlying" -> {
                    assertTrue(mayFly || !(boolean) args[0], "flying without being allowed to");
                    flying = (boolean) args[0];
                    yield null;
                }
                default -> throw new UnsupportedOperationException(method.getName());
            });

    private final OwnState own = new OwnState(Player::setGameMode);

    /** What he had before the region, as the plugin of a region with a game mode notes it, or {@code null}. */
    private GameMode modeOutside;

    private void intoRegion(GameMode of) {
        if (mode != of) {
            modeOutside = modeOutside == null ? mode : modeOutside;
            player.setGameMode(of);
        }
    }

    private void outOfRegion() {
        if (modeOutside != null) {
            player.setGameMode(modeOutside);
            modeOutside = null;
        }
    }

    /** The camera takes a step, and something happens to it at a border there. */
    private void step(CameraData data, Runnable atTheBorder) {
        OwnState.Rights before = OwnState.Rights.of(player);
        atTheBorder.run();
        OwnState.crossed(player, data, before);
        // As CamMovementGuard holds it, every tick.
        player.setAllowFlight(true);
        player.setFlying(true);
    }

    private void asCamera() {
        mode = CAMERA;
        mayFly = true;
        flying = true;
    }

    private OwnState.Rights carriedOff(CameraData data, Runnable pastTheOthers) {
        own.ahead(player, data, true);
        pastTheOthers.run();
        return own.leave(player, data);
    }

    private static CameraData startedWith(GameMode mode, boolean mayFly) {
        CameraData data = new CameraData(null, null, null, null, mode, mayFly, false, false, null, null);
        data.setCameraGameMode(CAMERA);
        return data;
    }

    @Test
    void outOfACreativeZoneHeIsNotInCreativeModeAtHome() {
        modeOutside = GameMode.SURVIVAL;
        OwnState.Rights at = carriedOff(startedWith(GameMode.CREATIVE, true), this::outOfRegion);
        assertEquals(new OwnState.Rights(GameMode.SURVIVAL, false, false), at);
    }

    @Test
    void norWhenTheCameraHadLeftTheZoneBefore() {
        modeOutside = GameMode.SURVIVAL;
        CameraData data = startedWith(GameMode.CREATIVE, true);
        step(data, this::outOfRegion);
        assertEquals(new OwnState.Rights(GameMode.SURVIVAL, false, false), carriedOff(data, () -> { }));
    }

    @Test
    void outOfAnAdventureSpawnHeCanDigAgain() {
        modeOutside = GameMode.SURVIVAL;
        assertEquals(GameMode.SURVIVAL,
                carriedOff(startedWith(GameMode.ADVENTURE, false), this::outOfRegion).mode());
    }

    @Test
    void intoACreativeZoneHeGetsItsModeAndHisOwnBackOutside() {
        OwnState.Rights at = carriedOff(startedWith(GameMode.SURVIVAL, false),
                () -> intoRegion(GameMode.CREATIVE));
        assertEquals(GameMode.CREATIVE, at.mode());
        assertTrue(at.mayFly());
        assertEquals(GameMode.SURVIVAL, modeOutside);
    }

    @Test
    void aZoneOnlyTheCameraFlewIntoLeavesNothingWithHim() {
        CameraData data = startedWith(GameMode.SURVIVAL, false);
        step(data, () -> intoRegion(GameMode.CREATIVE));
        assertEquals(new OwnState.Rights(GameMode.SURVIVAL, false, false), carriedOff(data, this::outOfRegion));
        // And out of it again on its own.
        step(data, () -> intoRegion(GameMode.CREATIVE));
        step(data, this::outOfRegion);
        assertEquals(GameMode.SURVIVAL, carriedOff(data, () -> { }).mode());
    }

    @Test
    void theFlightOfARegionStaysThere() {
        CameraData inside = startedWith(GameMode.SURVIVAL, true);
        assertFalse(carriedOff(inside, () -> player.setAllowFlight(false)).mayFly());
        asCamera();
        CameraData left = startedWith(GameMode.SURVIVAL, true);
        step(left, () -> player.setAllowFlight(false));
        assertFalse(carriedOff(left, () -> { }).mayFly());
        asCamera();
        // Into one, where he may.
        assertTrue(carriedOff(startedWith(GameMode.SURVIVAL, false), () -> player.setAllowFlight(true)).mayFly());
    }

    @Test
    void outOfARegionWhereNobodyFliesHeDoesNotGetTheFlightOfTheCamera() {
        CameraData data = startedWith(GameMode.SURVIVAL, false);
        step(data, () -> player.setAllowFlight(false));
        // The plugin gives back what it took: that of the camera.
        assertFalse(carriedOff(data, () -> player.setAllowFlight(true)).mayFly());
    }

    @Test
    void hisOwnFlightComesAlong() {
        CameraData data = new CameraData(null, null, null, null, GameMode.SURVIVAL, true, true, false, null, null);
        data.setCameraGameMode(CAMERA);
        assertEquals(new OwnState.Rights(GameMode.SURVIVAL, true, true), carriedOff(data, () -> { }));
    }

    @Test
    void aTeleportCalledOffLeavesTheCameraAsItWas() {
        CameraData data = startedWith(GameMode.SURVIVAL, false);
        own.ahead(player, data, true);
        assertEquals(new OwnState.Rights(GameMode.SURVIVAL, false, false), OwnState.Rights.of(player));
        // Another one in the middle of it, called off as well.
        own.ahead(player, data, true);
        own.stay(player, data);
        own.stay(player, data);
        assertEquals(new OwnState.Rights(CAMERA, true, true), OwnState.Rights.of(player));
    }
}
