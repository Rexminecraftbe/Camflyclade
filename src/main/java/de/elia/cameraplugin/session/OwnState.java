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
 * <p>So a teleport that ends camera mode goes the way it would have gone
 * without it. Before any other plugin looks at it, they hear that the camera is
 * back at the body - whatever a region gave or took when it flew in or out is
 * settled by that -, and there he is himself again, see {@link #ahead}. From
 * there the teleport takes him on, and what he has after all of them have
 * looked is what he comes out with, see {@link #leave}. Should one of them call
 * it off, they hear the same way back, see {@link #stay}.</p>
 */
public final class OwnState {

    /** What a player may do. */
    public record Rights(GameMode mode, boolean mayFly, boolean flying) {

        static Rights of(Player player) {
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
     * @param data   his camera mode
     * @param camera what the camera had before it
     * @param atBody what the others left it when they heard it was back
     */
    private record Teleport(CameraData data, Rights camera, Rights atBody) {
    }

    /** Tells the other plugins that the camera of a player is back at his body. */
    private final BiConsumer<Player, CameraData> home;
    /** Tells them that it is where it was again. */
    private final BiConsumer<Player, CameraData> away;
    /** Changes the game mode of a player, see {@link FlightAside#changeGameMode}. */
    private final BiConsumer<Player, GameMode> change;
    private final Map<UUID, Teleport> teleports = new HashMap<>();

    public OwnState(BiConsumer<Player, CameraData> home, BiConsumer<Player, CameraData> away,
                    BiConsumer<Player, GameMode> change) {
        this.home = home;
        this.away = away;
        this.change = change;
    }

    /** A teleport that ends camera mode, should nobody call it off, is about to go round the other plugins. */
    public void ahead(Player player, CameraData data) {
        Teleport around = teleports.get(player.getUniqueId());
        if (around != null && around.data() == data) {
            // One plugin teleports him in the middle of the teleport of
            // another: he is himself already.
            return;
        }
        Rights camera = Rights.of(player);
        Teleport teleport = new Teleport(data, camera, camera);
        teleports.put(player.getUniqueId(), teleport);
        // The flight of the camera first, as when it goes home, see CameraMode.
        player.setFlying(false);
        player.setAllowFlight(false);
        home.accept(player, data);
        // Not if a plugin teleported him elsewhere as it heard of it.
        if (teleports.replace(player.getUniqueId(), teleport, new Teleport(data, camera, Rights.of(player)))) {
            give(player, Rights.atStart(data));
        }
    }

    /**
     * The teleport was called off: camera mode goes on. The others hear that
     * the camera has left the body again, or the next step it may not take
     * would be sent back to there, by a plugin that knows it at the body.
     */
    public void stay(Player player, CameraData data) {
        Teleport teleport = teleports.remove(player.getUniqueId());
        if (teleport == null || teleport.data() != data) {
            return;
        }
        give(player, teleport.atBody());
        away.accept(player, data);
        give(player, teleport.camera());
    }

    /** The teleport is certain and ends camera mode: what he comes out with. */
    Rights leave(Player player, CameraData data) {
        // Where the teleport was called off at first, say, or went elsewhere.
        ahead(player, data);
        teleports.remove(player.getUniqueId());
        return Rights.of(player);
    }

    private void give(Player player, Rights rights) {
        if (player.getGameMode() != rights.mode()) {
            change.accept(player, rights.mode());
        }
        player.setAllowFlight(rights.mayFly());
        player.setFlying(rights.flying());
    }

    /** Forgets a player who left the server. */
    public void forget(UUID playerId) {
        teleports.remove(playerId);
    }
}
