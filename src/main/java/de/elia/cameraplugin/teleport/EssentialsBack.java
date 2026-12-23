package de.elia.cameraplugin.teleport;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.function.Supplier;

/**
 * Where {@code /back} of EssentialsX takes a player: the spot it noted down
 * for him last, before a teleport or at his death. It writes down where he
 * is, and in camera mode that is his camera - {@code /spawn} and
 * {@code /back} took him for real to where only his camera had been.
 *
 * <p>Everything by reflection: the plugin is not needed, neither here nor to
 * build, and without it there is no such spot.</p>
 */
public final class EssentialsBack {

    private final Supplier<Object> essentials;

    public EssentialsBack() {
        this(() -> Bukkit.getPluginManager().getPlugin("Essentials"));
    }

    EssentialsBack(Supplier<Object> essentials) {
        this.essentials = essentials;
    }

    /** The spot noted down for a player, or {@code null} for none. */
    public Location spotOf(Player player) {
        try {
            Object user = userOf(player);
            return user == null ? null : (Location) user.getClass().getMethod("getLastLocation").invoke(user);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            return null; // another version, or not ready yet: nothing to put right
        }
    }

    /** Notes down another spot for him. */
    public void set(Player player, Location spot) {
        try {
            Object user = userOf(player);
            if (user != null) {
                user.getClass().getMethod("setLastLocation", Location.class).invoke(user, spot);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            // As above: its own spot stays.
        }
    }

    /**
     * Notes down the flight he has now for the world he is being teleported
     * to. Ahead of a teleport into another world it writes down that of whoever
     * may fly, and gives it to him over there - and a camera player was still
     * flying his camera then. Nothing is noted down that was not before.
     */
    public void noteFlight(Player player) {
        try {
            Object user = userOf(player);
            if (user == null) {
                return;
            }
            int tick = Math.abs((int) user.getClass().getMethod("getFlightTick").invoke(user));
            if (tick > 1) {
                // The tick it was in, negative for one who may fly and does not.
                user.getClass().getMethod("setFlightTick", int.class)
                        .invoke(user, !player.getAllowFlight() ? -1 : player.isFlying() ? tick : -tick);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            // As above: he keeps what it gives him.
        }
    }

    private Object userOf(Player player) throws ReflectiveOperationException {
        Object plugin = essentials.get();
        return plugin == null ? null : plugin.getClass().getMethod("getUser", Player.class).invoke(plugin, player);
    }
}
