package de.elia.cameraplugin.teleport;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.CameraPlayers;
import de.elia.cameraplugin.session.EndReason;
import de.elia.cameraplugin.session.OwnState;
import de.elia.cameraplugin.visibility.CamVisibility;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ends camera mode when a command, another plugin or an ender pearl teleports
 * somebody, as far as {@code teleports.command}, {@code teleports.plugin} and
 * {@code teleports.ender-pearl} say: the camera player himself, or a player
 * who would come out right where a camera flies.
 *
 * <p>Without it a camera player taken away by {@code /tpa} or {@code /tp}
 * stayed in camera mode at the far end, his body and his things left behind,
 * and a player fetched by {@code /tpahere} from a camera player came out where
 * the camera hung in the air. Now the one arrives out of camera mode, with his
 * things, and the other arrives at the body, where the camera player stands
 * again by then.</p>
 *
 * <p>An ender pearl cannot be thrown in camera mode, but one thrown before
 * still lands - in a stasis chamber, say, that a friend sets off. It used to
 * carry only the camera along, which the distance limit then mostly sent back
 * to the body, and the pearl was spent all the same. Now it carries the
 * player, the way it would without camera mode.</p>
 *
 * <p>Camera mode's own teleports - back to the body, back from behind a
 * portal, off a happy ghast - go through {@link #teleport(Player, Location)}
 * and are left alone.</p>
 */
public final class CamTeleportGuard implements Listener {

    /**
     * How close to a spot a teleport has to come out to count as landing
     * there, in blocks. A teleport plugin sends a player to the other one's
     * own position, so the two are the same spot; this only leaves room for
     * rounding.
     */
    private static final double SAME_SPOT = 0.1;
    /**
     * How long after EssentialsX said where a teleport is headed it may still
     * come, in milliseconds: it loads the chunks there first.
     */
    private static final long HEADED_MILLIS = 10_000L;

    private final CameraPlugin plugin;
    private final CamSettings settings;
    private final Messages messages;
    private final CameraPlayers cameraPlayers;
    /** The players camera mode is teleporting itself right now. */
    private final Set<UUID> ownTeleports = new HashSet<>();
    /**
     * The players camera mode is taking back to their body right now, at its
     * end, with where the body stands. See {@link #teleportHome}.
     */
    private final Map<UUID, Location> homeTeleports = new HashMap<>();
    /**
     * Whose camera a teleport under way comes out at, by the player being
     * teleported: found while the teleport can still be sent elsewhere, and
     * ended once it is certain to happen, see {@link #onTeleportDecided}.
     */
    private final Map<UUID, UUID> arrivals = new HashMap<>();
    /** The way the others are only being told of right now, or {@code null}, see {@link #announce}. */
    private PlayerTeleportEvent announced;
    /** Who is on his way to a camera by EssentialsX, see {@link #headFor}. */
    private final Map<UUID, Headed> headed = new HashMap<>();
    private final EssentialsTeleports essentials;

    /** Whose camera a teleport is headed for, by what, and until when it counts. */
    private record Headed(UUID camera, TeleportCause cause, long until) {
    }

    public CamTeleportGuard(CameraPlugin plugin) {
        this.plugin = plugin;
        this.settings = plugin.getSettings();
        this.messages = plugin.getMessages();
        this.cameraPlayers = plugin.getCameraPlayers();
        this.essentials = new EssentialsTeleports(plugin, this);
    }

    /** Listens to what EssentialsX says about its teleports, where it is on the server. */
    public void watchEssentials() {
        essentials.register();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        headed.remove(id);
        essentials.forget(id);
        plugin.getOwnState().forget(id);
    }

    /**
     * Before any other plugin looks at the teleport of a camera player: one
     * that ends camera mode finds him as himself, see {@link OwnState}.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onTeleportAhead(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        CameraData data = cameraPlayers.get(player.getUniqueId());
        if (data != null && endsCamMode(event) && !staysPut(event)) {
            plugin.getOwnState().ahead(player, data);
            Location body = data.getBody().getLocation();
            if (body.getWorld().equals(event.getFrom().getWorld())) {
                // Who looks at what lies between here and there finds him on
                // his way from the body as well. Never from another world: the
                // server goes by this one to tell whether he changes it.
                event.setFrom(body);
            }
        }
    }

    /**
     * Tells the other plugins that the camera of a player is back at his body,
     * as they hear it at the end of camera mode, or has left it again, without
     * moving him: the teleport under way takes him on from where he is, see
     * {@link OwnState}.
     */
    public void announce(Player player, Location from, Location to) {
        UUID id = player.getUniqueId();
        ownTeleports.add(id);
        homeTeleports.put(id, to);
        announced = new PlayerTeleportEvent(player, from, to, TeleportCause.UNKNOWN);
        try {
            Bukkit.getPluginManager().callEvent(announced);
        } finally {
            announced = null;
            homeTeleports.remove(id);
            ownTeleports.remove(id);
        }
    }

    /**
     * Teleports a player on camera mode's own behalf, a teleport this guard
     * lets through untouched.
     *
     * <p>Where only a camera moves, or goes back to its body, it is not one by
     * a plugin to the others: he makes no trip. EssentialsX has nobody hurt a
     * player for some seconds after a trip, and the hit on his body that ended
     * camera mode would do nothing to him.</p>
     *
     * @return whether the server carried it out
     */
    public boolean teleport(Player player, Location to) {
        UUID id = player.getUniqueId();
        boolean trip = !cameraPlayers.contains(id) && !homeTeleports.containsKey(id);
        ownTeleports.add(id);
        try {
            return player.teleport(to, trip ? TeleportCause.PLUGIN : TeleportCause.UNKNOWN);
        } finally {
            ownTeleports.remove(id);
        }
    }

    /**
     * Takes a player back to his body at the end of camera mode - a teleport
     * no other plugin turns down, see {@link #keepHomeTeleport}.
     *
     * @return whether the server carried it out
     */
    public boolean teleportHome(Player player, Location body) {
        UUID id = player.getUniqueId();
        homeTeleports.put(id, body);
        try {
            if (teleport(player, body)) {
                return true;
            }
            // With something on him - the sign of another plugin over his
            // head, say - the server takes nobody into another world, and
            // Spigot takes him nowhere: without it, then.
            return !player.getPassengers().isEmpty() && player.eject() && teleport(player, body);
        } finally {
            homeTeleports.remove(id);
        }
    }

    /**
     * Lets the way back to the body through, whatever another plugin said
     * about it.
     *
     * <p>To the server it is a teleport like any other, and a plugin that
     * stops teleports - one against fleeing a fight, say, which turns down
     * every teleport by a plugin while its player is in one - turned it down.
     * Camera mode ended all the same: the player stood with all his things
     * where his camera had been, up to {@code max-distance} away, out of the
     * fight. It is no trip, though: his body is where he has been standing the
     * whole time, the camera only looked around. Last of all who may still
     * change the teleport, it is let through again, to the body.</p>
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void keepHomeTeleport(PlayerTeleportEvent event) {
        Location body = homeTeleports.get(event.getPlayer().getUniqueId());
        if (body != null) {
            event.setCancelled(false);
            event.setTo(body);
        }
    }

    /**
     * Sends a teleport that would come out at a camera to the body of its
     * player instead. Done here, while the teleport can still be sent
     * elsewhere; camera mode itself only ends once nobody can call the
     * teleport off any more.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        Location to = event.getTo();
        if (to == null || !endsCamMode(event)) {
            return;
        }
        Player camera = cameraAt(player, to);
        if (camera == null) {
            camera = headedFor(player, event.getCause());
        }
        if (camera == null) {
            return;
        }
        CameraData data = cameraPlayers.get(camera.getUniqueId());
        Location body = data.getBody().getLocation();
        // Looking the way the teleport meant him to.
        body.setYaw(to.getYaw());
        body.setPitch(to.getPitch());
        event.setTo(body);
        // One a vanish plugin hides comes to look, not to meet him: told of
        // it, and thrown out of camera mode, he would know who is there.
        if (!CamVisibility.vanished(player)) {
            arrivals.put(player.getUniqueId(), camera.getUniqueId());
        }
    }

    /**
     * Ends camera mode once the teleport is certain: for the player being
     * teleported, and for the one whose camera he was headed for.
     *
     * <p>The teleported camera player is not put back at his body first, the
     * teleport under way takes him on from where he is. A teleport that
     * another plugin calls off leaves both in camera mode, as if it had
     * never been asked for.</p>
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onTeleportDecided(PlayerTeleportEvent event) {
        if (event == announced) {
            // His spot for /back is a matter of the teleport itself.
            return;
        }
        Player player = event.getPlayer();
        UUID cameraId = arrivals.remove(player.getUniqueId());
        CameraData data = cameraPlayers.get(player.getUniqueId());
        boolean ends = !event.isCancelled() && endsCamMode(event);
        boolean leaves = ends && data != null && !staysPut(event);
        if (data != null) {
            keepBackSpot(player, data, leaves);
            if (!leaves) {
                plugin.getOwnState().stay(player, data);
                if (event.isCancelled()) {
                    // Called off, the server puts him where he set out from.
                    event.setFrom(player.getLocation());
                }
            }
        }
        if (!ends) {
            return;
        }
        if (leaves) {
            messages.sendMessage(player, "teleport-ended");
            plugin.exitCameraModeForTeleport(player);
            // With his own flight back, not that of his camera.
            plugin.getEssentialsBack().noteFlight(player);
        }
        if (cameraId == null || !cameraPlayers.contains(cameraId)) {
            return;
        }
        Player camera = Bukkit.getPlayer(cameraId);
        if (camera != null) {
            messages.sendMessage(camera, "teleport-arrival-ended", "{player}", player.getName());
            plugin.exitCameraMode(camera, EndReason.TELEPORT);
        }
    }

    /**
     * Puts right where {@code /back} of EssentialsX takes a camera player,
     * should this teleport have made it the spot of his camera: to his body,
     * where he really was, when he leaves by it, and to where it took him
     * before camera mode when only his camera moves. See
     * {@link EssentialsBack}.
     */
    private void keepBackSpot(Player player, CameraData data, boolean leaves) {
        EssentialsBack back = plugin.getEssentialsBack();
        Location noted = back.spotOf(player);
        Location before = data.getBackSpotAtStart();
        if (noted != null && !noted.equals(before)) {
            back.set(player, leaves || before == null ? data.getBody().getLocation() : before);
        }
    }

    /**
     * Whether this teleport is one that ends camera mode: by a command or by
     * another plugin, as the config file has it, and not one of camera mode's
     * own - nor one that only turns a step of the camera back, at the edge of
     * a plot he may not enter, say.
     */
    private boolean endsCamMode(PlayerTeleportEvent event) {
        return !ownTeleports.contains(event.getPlayer().getUniqueId()) && endsCamMode(event.getCause())
                && !plugin.getMovementGuard().turnsStepBack(event.getPlayer(), event.getTo());
    }

    boolean endsCamMode(TeleportCause cause) {
        return settings.teleportEndsCamMode(cause);
    }

    /** Where the body of a camera player stands, or {@code null} for anybody else. */
    Location bodyOf(Player player) {
        CameraData data = cameraPlayers.get(player.getUniqueId());
        return data == null ? null : data.getBody().getLocation();
    }

    /**
     * Notes down that a teleport about to come is headed for a camera, however
     * far from it the server sees it come out, see {@link EssentialsTeleports}.
     *
     * @param target where it is asked to go
     * @param host   who asked him from camera mode to come, or {@code null}
     */
    void headFor(Player traveller, Location target, TeleportCause cause, UUID host) {
        Player camera = cameraAt(traveller, target);
        UUID id = camera != null ? camera.getUniqueId() : host;
        if (id == null) {
            headed.remove(traveller.getUniqueId());
        } else {
            headed.put(traveller.getUniqueId(), new Headed(id, cause, System.currentTimeMillis() + HEADED_MILLIS));
        }
    }

    /** Whose camera he is on his way to, see {@link #headFor}, or {@code null}. */
    private Player headedFor(Player traveller, TeleportCause cause) {
        Headed to = headed.get(traveller.getUniqueId());
        if (to == null || to.cause() != cause) {
            return null;
        }
        headed.remove(traveller.getUniqueId());
        return to.until() >= System.currentTimeMillis() && cameraPlayers.contains(to.camera())
                ? Bukkit.getPlayer(to.camera()) : null;
    }

    /**
     * Whether the teleport leaves the player where he is. Some plugins
     * teleport a player onto his own spot, to turn his head; that carries the
     * camera nowhere, and ending camera mode there would drop him out of the
     * air.
     */
    private static boolean staysPut(PlayerTeleportEvent event) {
        Location to = event.getTo();
        // Not where the event says he sets out from, see onTeleportAhead.
        return to != null && sameSpot(event.getPlayer().getLocation(), to);
    }

    /**
     * The camera player this teleport would come out at, or {@code null}. The
     * player being teleported is never his own camera, and a guest of
     * {@code /cam follow} is passed over where his guide is: his camera is put
     * right there, and whoever goes there goes to the guide. Of several - put
     * down at the same viewpoint, each is at the very same place - it is the
     * one that looks the way the teleport does: a teleport to a player takes
     * over where he looks.
     */
    private Player cameraAt(Player traveller, Location to) {
        Player found = null;
        double least = Double.MAX_VALUE;
        for (UUID id : cameraPlayers.ids()) {
            if (id.equals(traveller.getUniqueId())) {
                continue;
            }
            Player camera = Bukkit.getPlayer(id);
            if (camera == null || !sameSpot(camera.getLocation(), to)) {
                continue;
            }
            Player guide = plugin.getTour().guideOf(camera);
            double turned = turned(camera.getLocation(), to);
            if ((guide == null || !sameSpot(guide.getLocation(), to)) && turned < least) {
                found = camera;
                least = turned;
            }
        }
        return found;
    }

    /** How far apart two places look, in degrees: the way round, the shorter one, and up or down. */
    static double turned(Location a, Location b) {
        return Math.abs(Math.IEEEremainder(a.getYaw() - b.getYaw(), 360.0)) + Math.abs(a.getPitch() - b.getPitch());
    }

    private static boolean sameSpot(Location a, Location b) {
        return a.getWorld() != null && a.getWorld().equals(b.getWorld())
                && a.distanceSquared(b) <= SAME_SPOT * SAME_SPOT;
    }
}
