package de.elia.cameraplugin.session;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * The game mode and the flight a player has as himself, where a teleport takes
 * him out of camera mode.
 *
 * <p>Other plugins give both to whoever comes into a region or onto a plot,
 * and take them back where it ends: WorldGuard with {@code game-mode}, its
 * ExtraFlags and PlotSquared with {@code fly}. They note down what he had
 * before, at the moment he crosses the border. At the end of camera mode he
 * is back at his body, where what he had at the start is still right. Carried
 * off by {@code /home}, though, he kept it at the far end: set out in a
 * creative zone he was in creative mode at home, for good, and from a plot he
 * may fly on he flew on everywhere. Carried into such a zone, the plugin took
 * the game mode of the camera for his own and left him in it when he walked
 * out again.</p>
 *
 * <p>So a teleport that ends camera mode finds him as himself before any other
 * plugin looks at it, see {@link #ahead}, and what he has after all of them is
 * what he comes out with, see {@link #leave}. What a region gave or took when
 * the camera flew across its border before is noted down as it happens, see
 * {@link #crossed}.</p>
 */
public final class OwnState {

    /** What a player may do. */
    public record Rights(GameMode mode, boolean mayFly, boolean flying) {

        public static Rights of(Player player) {
            return new Rights(player.getGameMode(), player.getAllowFlight(), player.isFlying());
        }

        /** What he had when camera mode started. */
        static Rights atStart(CameraData data) {
            return new Rights(data.getOriginalGameMode(), data.getOriginalAllowFlight(), data.getOriginalFlying());
        }
    }

    /**
     * A teleport under way.
     *
     * @param camera   what the camera had before it
     * @param shown    whether he was made himself for it
     * @param ofRegion whether the game mode of the camera was one a region gave it
     */
    private record Teleport(CameraData data, Rights camera, boolean shown, boolean ofRegion) {
    }

    /** Changes the game mode of a player, see {@link FlightAside#changeGameMode}. */
    private final BiConsumer<Player, GameMode> change;
    private final Map<UUID, Teleport> teleports = new HashMap<>();

    public OwnState(BiConsumer<Player, GameMode> change) {
        this.change = change;
    }

    /**
     * A teleport of a camera player is about to go round the other plugins.
     *
     * @param leaves whether it ends camera mode, should nobody call it off
     */
    public void ahead(Player player, CameraData data, boolean leaves) {
        Teleport around = teleports.get(player.getUniqueId());
        // One plugin teleports him in the middle of the teleport of another:
        // he is himself already.
        Rights camera = around != null && around.data() == data && around.shown() ? around.camera()
                : Rights.of(player);
        boolean ofRegion = camera.mode() == data.getRegionGameMode();
        teleports.put(player.getUniqueId(), new Teleport(data, camera, leaves, ofRegion));
        if (leaves) {
            give(player, data, ofRegion ? camera.mode() : data.getOriginalGameMode());
        }
    }

    /** The teleport is over and he is still in camera mode: it goes on as the camera. */
    public void stay(Player player, CameraData data) {
        Teleport teleport = teleports.remove(player.getUniqueId());
        if (teleport == null || teleport.data() != data) {
            return;
        }
        if (!teleport.shown()) {
            crossed(player, data, teleport.camera());
            return;
        }
        if (player.getGameMode() != teleport.camera().mode()) {
            change.accept(player, teleport.camera().mode());
        }
        player.setAllowFlight(true);
        player.setFlying(true);
    }

    /** The teleport is certain and ends camera mode: what he comes out with. */
    Rights leave(Player player, CameraData data) {
        Teleport teleport = teleports.get(player.getUniqueId());
        if (teleport == null || teleport.data() != data || !teleport.shown()) {
            ahead(player, data, true);
            teleport = teleports.get(player.getUniqueId());
        }
        teleports.remove(player.getUniqueId());
        if (teleport.ofRegion() && player.getGameMode() == data.getCameraGameMode()) {
            // Out of a region the camera had flown into: the plugin gave him
            // back what he came in with, the game mode of the camera.
            give(player, data, data.getOriginalGameMode());
        }
        Rights own = Rights.of(player);
        // The same with the flight of the camera, out of a region where
        // nobody flies.
        boolean ofCamera = data.isFlightTaken() && !data.getOriginalAllowFlight() && !alwaysFlies(own.mode());
        return ofCamera ? new Rights(own.mode(), false, false) : own;
    }

    /** Forgets a player who left the server. */
    public void forget(UUID playerId) {
        teleports.remove(playerId);
    }

    /**
     * Notes down what a region gave the camera or took from it, after a step
     * or a teleport that camera mode goes on after.
     *
     * @param before what the camera had before it
     */
    public static void crossed(Player player, CameraData data, Rights before) {
        GameMode now = player.getGameMode();
        if (now != before.mode()) {
            // Its own one again: it was in the region only as the camera.
            data.setRegionGameMode(now == data.getCameraGameMode() ? null : now);
        } else if (before.mayFly() && !player.getAllowFlight()) {
            data.setFlightTaken();
        }
    }

    private void give(Player player, CameraData data, GameMode mode) {
        // The flight first, see CameraMode: a plugin may keep up whoever flies
        // while his game mode changes.
        player.setFlying(false);
        player.setAllowFlight(false);
        if (player.getGameMode() != mode) {
            change.accept(player, mode);
        }
        boolean mayFly = mayFly(data, mode);
        player.setAllowFlight(mayFly);
        player.setFlying(mayFly && data.getOriginalFlying());
    }

    /** Whether he may fly as himself in this game mode. */
    private static boolean mayFly(CameraData data, GameMode mode) {
        if (mode != data.getOriginalGameMode()) {
            // What he had at the start went with the game mode.
            return alwaysFlies(mode);
        }
        return data.getOriginalAllowFlight() && (!data.isFlightTaken() || alwaysFlies(mode));
    }

    private static boolean alwaysFlies(GameMode mode) {
        return mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR;
    }
}
