package de.elia.cameraplugin.tour;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * Where players sit who steer what they ride.
 *
 * <p>With every step the client of such a player sends for his animal, the
 * server puts him to its feet as well, and back into the saddle only later in
 * the same tick, once the tasks of the plugins are through. To those he stood
 * down there all the time: inside a happy ghast, four blocks high, his name
 * was in its belly and so was the camera of a guest. A passenger is where he
 * sits.</p>
 *
 * <p>So his place in the saddle is noted down whenever he is seen in it, and
 * goes with the animal from there. Until then he sits where the game seats
 * most riders: {@value #RIDER_SINKS} blocks below the top of the animal.</p>
 */
final class Saddles {

    /** How deep a player sits in what carries him, in blocks. */
    static final double RIDER_SINKS = 0.6;

    /** How many half blocks a chair may be in the ground, that of a stair with the step behind it. */
    private static final int CHAIR_HALVES = 3;

    /** The place of a rider on his animal, seen from its feet while it looks south. */
    private record Saddle(UUID animal, Vector place) {
    }

    private final Map<UUID, Saddle> saddles = new HashMap<>();
    /** Whether a player would be stuck in a block at a spot. */
    private final BiPredicate<Player, Location> blocked;

    Saddles(BiPredicate<Player, Location> blocked) {
        this.blocked = blocked;
    }

    /** Where this player is, in the saddle of what he steers. */
    Location placeOf(Player player) {
        Location at = player.getLocation();
        Entity animal = player.getVehicle();
        if (animal == null) {
            saddles.remove(player.getUniqueId());
            return at;
        }
        Location feet = animal.getLocation();
        double turn = Math.toRadians(feet.getYaw());
        Vector place = at.toVector().subtract(feet.toVector());
        if (!place.isZero()) {
            saddles.put(player.getUniqueId(), new Saddle(animal.getUniqueId(), place.rotateAroundY(turn)));
            return at;
        }
        Saddle saddle = saddles.get(player.getUniqueId());
        if (saddle == null || !saddle.animal().equals(animal.getUniqueId())) {
            return at.add(0.0, Math.max(0.0, animal.getHeight() - RIDER_SINKS), 0.0);
        }
        return at.add(saddle.place().clone().rotateAroundY(-turn));
    }

    /**
     * Where a camera goes that is to see what this player sees: where he is,
     * but not below what carries him. A boat seats him lower than it floats,
     * and a minecart lower than it rolls: on ice, on land or on rails he sits
     * in the ground, where no camera may be put. On a chair of a plugin what
     * carries him is in the ground itself, so out of there it goes up to the
     * next half block that is free.
     */
    Location cameraAt(Player player) {
        Location at = placeOf(player);
        Entity carrier = player.getVehicle();
        if (carrier != null) {
            at.setY(Math.max(at.getY(), carrier.getLocation().getY()));
            Location up = at.clone();
            for (int halves = 0; halves <= CHAIR_HALVES; halves++) {
                if (!blocked.test(player, up)) {
                    return up;
                }
                up.setY((Math.floor(at.getY() * 2.0) + halves + 1) / 2.0);
            }
        }
        return at;
    }

    /** Forgets a player who left the server. */
    void forget(UUID playerId) {
        saddles.remove(playerId);
    }
}
