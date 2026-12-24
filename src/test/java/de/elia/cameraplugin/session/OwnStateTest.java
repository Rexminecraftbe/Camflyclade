package de.elia.cameraplugin.session;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    /** The plugin of the regions hears of the way home as well, see {@link OwnState}. */
    private final OwnState own = new OwnState((camera, data) -> goTo(this.home),
            (camera, data) -> goTo(this.away), Player::setGameMode);

    // What a plugin with regions keeps: WorldGuard with game-mode, its ExtraFlags with fly.

    /** A region with a game mode, or with a word on the flight there. */
    private record Region(GameMode mode, Boolean fly) {
    }

    private static final Region CREATIVE = new Region(GameMode.CREATIVE, null);
    private static final Region ADVENTURE = new Region(GameMode.ADVENTURE, null);
    private static final Region FLIGHT = new Region(null, true);
    private static final Region NO_FLIGHT = new Region(null, false);

    /** The region his body stands in, or {@code null}. */
    private Region home;
    /** The region his camera is in, or {@code null}. */
    private Region away;
    /** The region the plugin has him in, or {@code null}. */
    private Region region;
    /** What he had before the region, as the plugin notes it. */
    private GameMode modeOutside;
    private Boolean flightOutside;

    /** What the plugin does as he crosses a border, by the bytecode of WorldGuard 7.0.22. */
    private void goTo(Region to) {
        if (to == region) {
            return;
        }
        GameMode gives = to == null ? null : to.mode();
        if (gives != null) {
            if (mode != gives) {
                modeOutside = modeOutside == null ? mode : modeOutside;
                player.setGameMode(gives);
            } else if (modeOutside == null) {
                // That of the server.
                modeOutside = GameMode.SURVIVAL;
            }
        } else if (modeOutside != null) {
            player.setGameMode(modeOutside);
            modeOutside = null;
        }
        Boolean flies = to == null ? null : to.fly();
        if (flies != null) {
            flightOutside = flightOutside == null ? mayFly : flightOutside;
            player.setAllowFlight(flies);
        } else if (flightOutside != null) {
            player.setAllowFlight(flightOutside);
            flightOutside = null;
        }
        region = to;
    }

    /** He starts camera mode as himself, in the region his body stands in. */
    private CameraData start(GameMode outside, boolean flies, Region at) {
        mode = outside;
        mayFly = flies || outside == GameMode.CREATIVE;
        flying = false;
        region = null;
        home = at;
        away = at;
        goTo(at);
        CameraData data = new CameraData(null, null, null, null, mode, mayFly, false, false, null, null);
        mode = CAMERA;
        fly();
        return data;
    }

    /** As CamMovementGuard holds it, every tick. */
    private void fly() {
        mayFly = true;
        flying = true;
    }

    private void cameraTo(Region to) {
        away = to;
        goTo(to);
        fly();
    }

    private OwnState.Rights carriedTo(CameraData data, Region to) {
        own.ahead(player, data);
        goTo(to);
        return own.leave(player, data);
    }

    /** What he has out there once he has left the region the teleport took him to. */
    private OwnState.Rights outside() {
        goTo(null);
        return OwnState.Rights.of(player);
    }

    private static OwnState.Rights with(GameMode mode, boolean mayFly) {
        return new OwnState.Rights(mode, mayFly, false);
    }

    @Test
    void outOfACreativeZoneHeIsNotInCreativeModeAtHome() {
        assertEquals(with(GameMode.SURVIVAL, false),
                carriedTo(start(GameMode.SURVIVAL, false, CREATIVE), null));
        // Nor when the camera had left the zone before.
        CameraData left = start(GameMode.SURVIVAL, false, CREATIVE);
        cameraTo(null);
        assertEquals(with(GameMode.SURVIVAL, false), carriedTo(left, null));
        // Nor in an adventure spawn, and out of it neither.
        CameraData toSpawn = start(GameMode.SURVIVAL, false, CREATIVE);
        cameraTo(null);
        assertEquals(with(GameMode.ADVENTURE, false), carriedTo(toSpawn, ADVENTURE));
        assertEquals(with(GameMode.SURVIVAL, false), outside());
    }

    @Test
    void outOfAnAdventureSpawnHeCanDigAgain() {
        assertEquals(with(GameMode.SURVIVAL, false),
                carriedTo(start(GameMode.SURVIVAL, false, ADVENTURE), null));
    }

    @Test
    void intoACreativeZoneHeGetsItsModeAndHisOwnBackOutside() {
        OwnState.Rights at = carriedTo(start(GameMode.SURVIVAL, false, null), CREATIVE);
        assertEquals(with(GameMode.CREATIVE, true), at);
        assertEquals(with(GameMode.SURVIVAL, false), outside());
        // The camera in there already.
        CameraData data = start(GameMode.SURVIVAL, false, null);
        cameraTo(CREATIVE);
        assertEquals(with(GameMode.CREATIVE, true), carriedTo(data, CREATIVE));
        assertEquals(with(GameMode.SURVIVAL, false), outside());
    }

    @Test
    void aZoneOnlyTheCameraFlewIntoLeavesNothingWithHim() {
        CameraData data = start(GameMode.SURVIVAL, false, null);
        cameraTo(CREATIVE);
        assertEquals(with(GameMode.SURVIVAL, false), carriedTo(data, null));
        // And from there into an adventure spawn.
        data = start(GameMode.SURVIVAL, false, null);
        cameraTo(CREATIVE);
        assertEquals(with(GameMode.ADVENTURE, false), carriedTo(data, ADVENTURE));
        assertEquals(with(GameMode.SURVIVAL, false), outside());
    }

    @Test
    void aZoneWithTheGameModeOfTheCameraDoesNotTakeHisOwn() {
        CameraData left = start(GameMode.CREATIVE, false, null);
        cameraTo(ADVENTURE);
        cameraTo(null);
        assertEquals(with(GameMode.CREATIVE, true), carriedTo(left, null));
        CameraData inside = start(GameMode.CREATIVE, false, null);
        cameraTo(ADVENTURE);
        assertEquals(with(GameMode.CREATIVE, true), carriedTo(inside, null));
    }

    @Test
    void theFlightOfARegionStaysThere() {
        CameraData inside = start(GameMode.SURVIVAL, false, FLIGHT);
        assertEquals(with(GameMode.SURVIVAL, false), carriedTo(inside, null));
        CameraData left = start(GameMode.SURVIVAL, false, FLIGHT);
        cameraTo(null);
        assertEquals(with(GameMode.SURVIVAL, false), carriedTo(left, null));
        // Into one, where he may.
        assertEquals(with(GameMode.SURVIVAL, true), carriedTo(start(GameMode.SURVIVAL, false, null), FLIGHT));
        assertEquals(with(GameMode.SURVIVAL, false), outside());
    }

    @Test
    void aRegionWhereNobodyFliesTakesAndGivesNothing() {
        for (boolean flies : new boolean[]{true, false}) {
            CameraData inside = start(GameMode.SURVIVAL, flies, null);
            cameraTo(NO_FLIGHT);
            assertEquals(with(GameMode.SURVIVAL, flies), carriedTo(inside, null));
            CameraData left = start(GameMode.SURVIVAL, flies, null);
            cameraTo(NO_FLIGHT);
            cameraTo(null);
            assertEquals(with(GameMode.SURVIVAL, flies), carriedTo(left, null));
        }
    }

    @Test
    void hisOwnFlightComesAlong() {
        start(GameMode.SURVIVAL, true, null);
        CameraData data = new CameraData(null, null, null, null, GameMode.SURVIVAL, true, true, false, null, null);
        assertEquals(new OwnState.Rights(GameMode.SURVIVAL, true, true), carriedTo(data, null));
    }

    @Test
    void aTeleportCalledOffLeavesTheCameraAsItWas() {
        CameraData data = start(GameMode.SURVIVAL, false, null);
        own.ahead(player, data);
        assertEquals(with(GameMode.SURVIVAL, false), OwnState.Rights.of(player));
        // Another one in the middle of it, called off as well.
        own.ahead(player, data);
        own.stay(player, data);
        own.stay(player, data);
        assertEquals(new OwnState.Rights(CAMERA, true, true), OwnState.Rights.of(player));
    }

    @Test
    void norDoesThePluginOfTheRegionsHaveItAtTheBody() {
        CameraData data = start(GameMode.SURVIVAL, false, ADVENTURE);
        cameraTo(CREATIVE);
        own.ahead(player, data);
        assertEquals(ADVENTURE, region);
        own.stay(player, data);
        assertEquals(CREATIVE, region);
        assertEquals(new OwnState.Rights(GameMode.CREATIVE, true, true), OwnState.Rights.of(player));
        // Out of there it is as before, and so is he when he is carried off then.
        cameraTo(null);
        assertEquals(GameMode.SURVIVAL, mode);
        assertEquals(with(GameMode.SURVIVAL, false), carriedTo(data, null));
    }
}
