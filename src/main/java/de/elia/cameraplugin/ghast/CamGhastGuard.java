package de.elia.cameraplugin.ghast;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.camfly2.PluginPart;
import de.elia.cameraplugin.session.SessionTask;
import de.elia.cameraplugin.spot.JumpCheck;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HappyGhast;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Keeps the camera player off happy ghasts.
 *
 * <p>A happy ghast stops in mid air as long as somebody is standing on its back
 * or hovering just above it - that is what makes it boardable. The camera player
 * is invisible and is meant to leave the world the way he found it, so a ghast
 * hanging in the sky because an unseen camera came to rest on it is exactly the
 * kind of mark camera mode must not leave: the players below watch their mount
 * stop for a reason none of them can see.</p>
 *
 * <p>He is therefore lifted clear of the ghast and put back into flight. The
 * ghast has nobody on it any more and flies on, and the camera keeps the spot it
 * was looking from - only far enough above the ghast that the game stops
 * counting it as somebody waiting to board.</p>
 *
 * <p>The other two ways onto a ghast are shut elsewhere: a happy ghast is a
 * vehicle, so riding one runs into {@code onVehicleEnter} and
 * {@code onCameraMount}, and the right click that boards it into the
 * interaction lock of camera mode. What is left here is the one that needs
 * neither - simply standing on it.</p>
 */
public class CamGhastGuard implements PluginPart {
    /**
     * How far above a happy ghast a player still holds it still, as a share of
     * its height.
     *
     * <p>The ghast is given ten ticks of standing still every tick it finds a
     * player less than half its height above it: two blocks for a grown one,
     * half a block for a ghastling. That is the reach that has to be left free.
     * The check below is deliberately a little wider than the game's own:
     * standing still belongs to the ghast, and being wrong the other way round
     * would leave it hanging in the air.</p>
     */
    private static final double STILL_REACH = 0.5;
    /** How far past the sides of the ghast the same still applies. */
    private static final double SIDE_REACH = 1.0;
    /** How far below its back a camera still counts as standing on it. */
    private static final double BELOW_REACH = 0.5;
    /**
     * The same for the guest of whoever rides it, in blocks. The saddle is 0.6
     * below its back, and sinking, the ghast is always a little below the guest
     * who follows down: he is not to be put back into the saddle for that, only
     * once he is about to hold it still.
     */
    private static final double BELOW_REACH_OF_GUEST = 0.2;
    /** Put between camera and reach, so a tick of drift does not undo the lift. */
    private static final double CLEARANCE = 0.5;
    /** How far off the height of its back whoever stands on it may be, in blocks. */
    private static final double ON_BACK = 0.1;
    /** The box around the camera that is searched for ghasts, in blocks. */
    private static final double SEARCH = 8.0;
    /**
     * Ticks between two looks. Well inside the ten the ghast holds still for, so
     * it is back under way before anybody riding it notices the stop.
     */
    private static final long INTERVAL = 2L;

    private final CameraPlugin plugin;
    private final Map<UUID, SessionTask> tasks = new HashMap<>();

    public CamGhastGuard(CameraPlugin plugin) {
        this.plugin = plugin;
    }

    /** Starts watching this camera player. */
    public void startFor(Player player) {
        if (tasks.containsKey(player.getUniqueId())) {
            return;
        }
        SessionTask task = new SessionTask() {
            @Override
            public void run() {
                if (!player.isOnline()) {
                    stopFor(player);
                    return;
                }
                HappyGhast ghast = ghastHeldStill(player);
                if (ghast == null) {
                    return;
                }
                Player guide = plugin.getTour().followsClosely(player) ? plugin.getTour().guideOf(player) : null;
                if (guide != null && ghast.getPassengers().contains(guide)) {
                    // Lifted off, the tour would pull him down again to his
                    // guide in the saddle, through the reach of the ghast, and
                    // hold it there for good. The saddle itself is below it.
                    if (holdsStill(ghast, player.getLocation(), BELOW_REACH_OF_GUEST)) {
                        plugin.getTour().putNextToGuide(player);
                    }
                } else if (guide == null || plugin.getCameraPlayers().contains(guide.getUniqueId())
                        || !holdsStill(ghast, guide.getLocation())) {
                    liftOff(player, ghast);
                }
                // Otherwise his guide stands on it himself and holds it anyway.
            }
        };
        task.runTaskTimer(plugin.getSessionTicker(), player, INTERVAL, INTERVAL);
        tasks.put(player.getUniqueId(), task);
    }

    /** Stops watching him, when camera mode ends. */
    public void stopFor(Player player) {
        SessionTask task = tasks.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }
    }

    @Override
    public void onDisable() {
        for (SessionTask task : tasks.values()) {
            task.cancel();
        }
        tasks.clear();
    }

    /**
     * The happy ghast this camera is holding still, or {@code null} when he is
     * on none.
     *
     * <p>Where several are stacked the highest one is answered: lifting the
     * camera clear of that one clears it of all of them at once, instead of
     * carrying it up one ghast per look.</p>
     */
    private HappyGhast ghastHeldStill(Player player) {
        Location at = player.getLocation();
        World world = at.getWorld();
        if (world == null) {
            return null;
        }
        HappyGhast highest = null;
        for (Entity entity : world.getNearbyEntities(at, SEARCH, SEARCH, SEARCH,
                nearby -> nearby instanceof HappyGhast)) {
            HappyGhast ghast = (HappyGhast) entity;
            if (!holdsStill(ghast, at)) {
                continue;
            }
            if (highest == null
                    || ghast.getBoundingBox().getMaxY() > highest.getBoundingBox().getMaxY()) {
                highest = ghast;
            }
        }
        return highest;
    }

    /**
     * Whether only the back of a happy ghast carries this player, no block.
     *
     * <p>A happy ghast is solid while it stops, and it stops for a player
     * alone: his body put down there would sink into it as soon as the camera
     * is gone, and he after it, back in the middle of the ghast.</p>
     */
    @SuppressWarnings("deprecation")
    public static boolean carries(Player player) {
        // As the client says it, like the fall at the start of camera mode.
        if (!player.isOnGround()) {
            return false;
        }
        BoundingBox standing = player.getBoundingBox();
        for (Entity entity : player.getNearbyEntities(1.0, 1.0, 1.0)) {
            if (entity instanceof HappyGhast ghast && ghast.isAdult() && isOnBack(ghast.getBoundingBox(), standing)) {
                return !standsOnBlock(player.getWorld(), standing);
            }
        }
        return false;
    }

    /** Whether whoever has this box stands on the back of the ghast. */
    static boolean isOnBack(BoundingBox ghast, BoundingBox standing) {
        return Math.abs(standing.getMinY() - ghast.getMaxY()) <= ON_BACK
                && standing.getMaxX() > ghast.getMinX() && standing.getMinX() < ghast.getMaxX()
                && standing.getMaxZ() > ghast.getMinZ() && standing.getMinZ() < ghast.getMaxZ();
    }

    /** Whether a block is right below a corner of this box, or below its middle. */
    private static boolean standsOnBlock(World world, BoundingBox standing) {
        double y = standing.getMinY() + ON_BACK;
        double[][] spots = {{standing.getCenterX(), standing.getCenterZ()},
                {standing.getMinX(), standing.getMinZ()}, {standing.getMinX(), standing.getMaxZ()},
                {standing.getMaxX(), standing.getMinZ()}, {standing.getMaxX(), standing.getMaxZ()}};
        for (double[] spot : spots) {
            if (world.rayTraceBlocks(new Location(world, spot[0], y, spot[1]), new Vector(0, -1, 0), 2 * ON_BACK,
                    FluidCollisionMode.NEVER, true) != null) {
                return true;
            }
        }
        return false;
    }

    /** Whether a camera at this spot keeps that ghast from flying on. */
    private boolean holdsStill(HappyGhast ghast, Location camera) {
        return holdsStill(ghast, camera, BELOW_REACH);
    }

    private static boolean holdsStill(HappyGhast ghast, Location camera, double belowReach) {
        BoundingBox box = ghast.getBoundingBox();
        double feet = camera.getY();
        if (feet < box.getMaxY() - belowReach || feet > box.getMaxY() + stillReach(box)) {
            return false;
        }
        return camera.getX() >= box.getMinX() - SIDE_REACH
                && camera.getX() <= box.getMaxX() + SIDE_REACH
                && camera.getZ() >= box.getMinZ() - SIDE_REACH
                && camera.getZ() <= box.getMaxZ() + SIDE_REACH;
    }

    /** How far above its back this ghast is held still, in blocks. */
    private static double stillReach(BoundingBox ghast) {
        return ghast.getHeight() * STILL_REACH;
    }

    /**
     * Puts the camera above the ghast's reach and hands it back its flight -
     * unless there is no room for it up there: under a low ceiling it would end
     * up in the block or a storey higher. The ghast waits then for as long
     * as the camera stays.
     *
     * <p>A teleport takes the flight away from him - without it back he drops
     * straight onto the ghast he was just taken off. It is given back the way
     * the plugin does it after carrying him through a portal, see
     * {@link de.elia.cameraplugin.movement.CamMovementGuard#keepFlying(Player)}.</p>
     */
    private void liftOff(Player player, HappyGhast ghast) {
        Location to = player.getLocation();
        BoundingBox box = ghast.getBoundingBox();
        double top = box.getMaxY() + stillReach(box) + CLEARANCE;
        // The way up as well: a thin ceiling is not to be passed either.
        while (to.getY() < top) {
            to.setY(Math.min(top, to.getY() + 1.0));
            if (JumpCheck.blocked(player, to)) {
                return;
            }
        }
        // A name sitting on him would turn the teleport down.
        plugin.getNameTag().takeOffForTeleport(player);
        plugin.getTeleportGuard().teleport(player, to);
        plugin.getMovementGuard().keepFlying(player);
    }
}
