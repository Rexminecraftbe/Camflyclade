package de.elia.cameraplugin.session;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

/**
 * The flight of a player, put aside while other plugins look at what a change
 * of his game mode left him with.
 *
 * <p>Such a change takes the flight along, and a plugin that lets players fly
 * in a region - WorldGuard ExtraFlags, with {@code fly: allow} - gives it
 * back a tick later. It notes down first whether he may fly now, as what he
 * has without the region. Camera mode gives him his flight in the same tick as
 * the change already: that of the camera, or the one he had before it, which
 * may be the one of that very region. So the plugin noted that he may fly,
 * and he flew on when he left the region, wherever he went.</p>
 *
 * <p>So the flight is {@linkplain #take() taken} right before that plugin
 * looks and {@linkplain #giveBack() given back} right after it, both in the
 * same tick: the tasks of one tick run in the order they were made, and those
 * of the other plugins are made while the game mode changes. Nobody moves in
 * between.</p>
 */
public final class FlightAside {

    private final Player player;
    private boolean taken;
    private boolean flying;

    FlightAside(Player player) {
        this.player = player;
    }

    /** Changes the game mode of a player, his flight put aside while other plugins look at it. */
    public static void changeGameMode(CameraPlugin plugin, Player player, GameMode to) {
        FlightAside flight = new FlightAside(player);
        if (!plugin.isShuttingDown()) {
            Bukkit.getScheduler().runTask(plugin, flight::take);
        }
        player.setGameMode(to);
        if (!plugin.isShuttingDown()) {
            Bukkit.getScheduler().runTask(plugin, flight::giveBack);
        }
    }

    /** Takes his flight, unless it is the one every player has in his game mode. */
    void take() {
        GameMode mode = player.getGameMode();
        if (!player.isOnline() || !player.getAllowFlight() || mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) {
            return;
        }
        taken = true;
        flying = player.isFlying();
        player.setFlying(false);
        player.setAllowFlight(false);
    }

    /** Gives back what {@link #take()} took. */
    void giveBack() {
        if (taken && player.isOnline()) {
            player.setAllowFlight(true);
            player.setFlying(flying);
        }
    }
}
