package de.elia.cameraplugin.movement;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.camfly2.PluginPart;
import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.portal.PortalKind;
import de.elia.cameraplugin.portal.PortalReturn;
import de.elia.cameraplugin.portal.PortalRules;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.CameraPlayers;
import de.elia.cameraplugin.session.ClientFrost;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPortalEnterEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Keeps the camera player where camera mode allows him to be: out of lava,
 * water and powder snow as far as their switches say, within
 * {@code camera-mode.max-distance} of his body, out of the areas
 * {@code cam-area} forbids, and only through the portals that let him.
 *
 * <p>How the distance and the areas stop the camera is up to
 * {@code camera-mode.border-mode}. Under {@code push-back} the step over the
 * border is cancelled here. Under {@code barrier} the same checks stay, but
 * {@link CamBorderWall} stops the camera in front of them: they are left for a
 * client that ignores the wall and for the few gaps it cannot close. Under
 * the old value {@code false}, which only a file the update could not change
 * still has, neither of the two holds the camera back, not even behind a
 * portal.</p>
 */
public final class CamMovementGuard implements Listener, PluginPart {

    /**
     * How long a portal is left alone after it turned a camera player away, in
     * ticks. Without it the server would try the very same trip again straight
     * away - an end portal is stepped on and not waited in, so it would ask
     * every single tick - and the player would stand in a portal that tells him
     * off without end.
     *
     * <p>The same waiting time is put on a player who is brought back, in case
     * he is set down in a portal himself: the one he set out through.</p>
     */
    private static final int PORTAL_COOLDOWN_TICKS = 100;

    /**
     * How long a message at a border waits before it comes again, in
     * seconds: at max-distance, cam-area, lava, water, powder snow and shut
     * portals - with the sound of {@code sounds.border}. The border and the
     * portal ask over and over, and the chat would fill up with the same
     * line. A setting until the seventh tidying up,
     * {@code camera-mode.warning-cooldown}, 3 by default; fixed since, and a
     * little longer, so that pushing against the border repeats less.
     */
    private static final int WARNING_SECONDS = 5;

    /**
     * How far from where it came a step sent elsewhere by another plugin may
     * end and still count as turned back, in blocks, see
     * {@link #onStepTurnedBack}. The middle of the block it came from is at
     * most one and a quarter away.
     */
    private static final double TURNED_BACK = 2.0;

    private final CameraPlugin plugin;
    private final CamSettings settings;
    private final Messages messages;
    private final CameraPlayers cameraPlayers;
    private final Map<UUID, Long> distanceMessageCooldown = new HashMap<>();
    /** Players who were just told that camera mode is not allowed where they are heading. */
    private final Map<UUID, Long> areaMessageCooldown = new HashMap<>();
    /** Players who were just told that a portal does not let them through. */
    private final Map<UUID, Long> portalMessageCooldown = new HashMap<>();
    /** Players who were just told that lava, water or powder snow does not let them in. */
    private final Map<UUID, Long> mediumMessageCooldown = new HashMap<>();
    /** The task of {@link #holdFlight()}, while it runs. */
    private BukkitTask flightTask;
    /** The step a camera player is taking right now, or {@code null}, see {@link #onStepTurnedBack}. */
    private Step step;

    /**
     * A step of a camera, as its client sent it.
     *
     * @param player whose camera it is
     * @param from   where it came from
     * @param to     where it went
     */
    private record Step(UUID player, Location from, Location to) {
    }

    public CamMovementGuard(CameraPlugin plugin) {
        this.plugin = plugin;
        this.settings = plugin.getSettings();
        this.messages = plugin.getMessages();
        this.cameraPlayers = plugin.getCameraPlayers();
    }

    /** Forgets the message cooldowns of a player who left the server. */
    public void forget(UUID playerId) {
        distanceMessageCooldown.remove(playerId);
        areaMessageCooldown.remove(playerId);
        portalMessageCooldown.remove(playerId);
        mediumMessageCooldown.remove(playerId);
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!cameraPlayers.contains(player.getUniqueId())) return;
        Location to = event.getTo();
        if (to == null) return;

        if (entersClosedMedium(player, event.getFrom(), to)) {
            event.setCancelled(true);
            return;
        }

        if (entersForbiddenArea(player, event.getFrom(), to)) {
            event.setCancelled(true);
            return;
        }

        CameraData data = cameraPlayers.get(player.getUniqueId());
        if (!settings.cameraMode().limitsDistance() || !beyondMaxDistance(data, to)) {
            return;
        }
        if (beyondMaxDistance(data, event.getFrom())) {
            // He is out there already, so stopping the step alone would nail him
            // to the spot instead of keeping him near his body - which is
            // exactly what a portal used to do to him. He is brought back.
            //
            // The step is deliberately not cancelled here: a cancelled step
            // puts the player back where he came from once this returns, and
            // that is out there - it would undo the teleport that just brought
            // him in. The server drops a step by itself when its player was
            // teleported meanwhile. Sent to the spot he belongs at, it would
            // take him there once more, as a trip by a plugin.
            warnDistanceLimit(player, "portal-return-distance", data, event.getFrom());
            if (!bringBack(player, data)) {
                event.setCancelled(true);
            }
            ClientFrost.resend(player);
            return;
        }
        event.setCancelled(true);
        warnDistanceLimit(player, "distance-limit", data, to);
    }

    /** Notes where the step of a camera goes, before anybody changes it, see {@link #onStepTurnedBack}. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onStep(PlayerMoveEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Location to = event.getTo();
        step = to == null || !cameraPlayers.contains(id) ? null : new Step(id, event.getFrom().clone(), to.clone());
    }

    /**
     * Stops a step of a camera that another plugin turned back.
     *
     * <p>A region its player may not enter stops him that way: WorldGuard,
     * with {@code entry: deny}, sends the step to the middle of the block he
     * comes from instead of calling it off. The server carries that out as a
     * teleport by a plugin, and one of those ends camera mode: he stood at the
     * edge of the region with all his things, up in the air where his camera
     * had been, his body gone. It is no trip, though, only a step that did not
     * happen - so it is called off, and the camera stays where it was, as at a
     * border of camera mode's own. A step sent further away than
     * {@value #TURNED_BACK} blocks is a trip and stays one. A plugin that
     * teleports him back itself is taken care of by {@link #turnsStepBack}.</p>
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onStepTurnedBack(PlayerMoveEvent event) {
        if (turnsStepBack(event.getPlayer(), event.getTo())) {
            event.setCancelled(true);
        }
    }

    /**
     * Whether going there only undoes the step the camera of this player is
     * taking right now: PlotSquared teleports whoever may not enter a plot
     * back in the middle of his step, instead of sending the step elsewhere.
     */
    public boolean turnsStepBack(Player player, Location to) {
        return step != null && step.player().equals(player.getUniqueId()) && turnedBack(step.from(), step.to(), to);
    }

    /**
     * Whether a step was sent back to where it came from.
     *
     * @param sent where it went, as the client of the player had it
     * @param to   where it goes now
     */
    static boolean turnedBack(Location from, Location sent, Location to) {
        return to != null && !to.equals(sent) && Objects.equals(from.getWorld(), to.getWorld())
                && from.distanceSquared(to) <= TURNED_BACK * TURNED_BACK;
    }

    /**
     * After a step of a camera player was stopped - here, by the wall, or by
     * anybody else: his client took it already, and may have counted frost
     * up in powder snow over there that the server never sees, see
     * {@link ClientFrost}. A camera on a tour, sent after the guide, runs
     * into such a stop over and over.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onStoppedStep(PlayerMoveEvent event) {
        step = null;
        if (event.isCancelled() && cameraPlayers.contains(event.getPlayer().getUniqueId())) {
            ClientFrost.resend(event.getPlayer());
        }
    }

    /**
     * Tells the player why the wall of {@code border-mode: barrier} stops the
     * camera here, with the message and the waiting time a cancelled step
     * gets under {@code push-back}.
     *
     * @param area   the forbidden biome or structure behind the wall, or
     *               {@code null}
     * @param medium the shut lava, water or powder snow the wall stands in,
     *               or {@code null}; with neither it is the distance
     */
    void warnAtWall(Player player, Location at, String area, FlightMedium medium) {
        if (medium != null) {
            warnMedium(player, medium);
            return;
        }
        if (area != null) {
            warnAreaLimit(player, area);
            return;
        }
        CameraData data = cameraPlayers.get(player.getUniqueId());
        if (data != null) {
            warnDistanceLimit(player, "distance-limit", data, at);
        }
    }

    /**
     * Tells the player that he has reached the end of his leash, at most once
     * every {@value #WARNING_SECONDS} seconds - the step is
     * stopped over and over as long as he keeps walking against the border.
     *
     * @param key   the message: the one for a step that does not go through, or
     *              the one for a player who is brought back
     * @param where the spot the distance was measured at, which decides what
     *              {@code {from}} names
     */
    private void warnDistanceLimit(Player player, String key, CameraData data, Location where) {
        if (!mayWarn(distanceMessageCooldown, player, WARNING_SECONDS)) {
            return;
        }
        settings.sounds().border().play(player);
        messages.sendMessage(player, key, "{distance}", String.valueOf(settings.cameraMode().maxDistance()),
                "{from}", distanceAnchorName(data, where));
    }

    /**
     * Whether a warning of this kind may go out to the player now. If so, the
     * next one has to wait {@code seconds}: the border and the portal ask over
     * and over, and the chat would fill up with the same line.
     *
     * <p>The sound of {@code sounds.border} goes with each warning and waits
     * just as long. It is played even when the message itself is switched
     * off.</p>
     */
    private static boolean mayWarn(Map<UUID, Long> cooldowns, Player player, int seconds) {
        long now = System.currentTimeMillis();
        if (cooldowns.getOrDefault(player.getUniqueId(), 0L) >= now) {
            return false;
        }
        cooldowns.put(player.getUniqueId(), now + TimeUnit.SECONDS.toMillis(seconds));
        return true;
    }

    /**
     * What the distance is measured from at this spot, written out for a
     * message: his body, or - in a world his body is not in - the portal he
     * came out of there.
     *
     * <p>Follows {@link #distanceAnchor(CameraData, Location)}, so the message
     * never sends a player looking for his body while he is a world away from
     * it.</p>
     */
    private String distanceAnchorName(CameraData data, Location where) {
        boolean fromPortal = !data.getBody().getWorld().equals(where.getWorld())
                && data.getPortalAnchor() != null;
        String text = messages.getMessage(fromPortal ? "distance-from-portal" : "distance-from-body");
        // Part of a sentence, not a whole one: left empty in the language
        // file, the chat would otherwise read "... blocks from !".
        if (!text.isEmpty()) {
            return text;
        }
        return fromPortal ? "the portal you came out of" : "your body";
    }

    /**
     * Whether a portal lets the camera player through, and what he finds on the
     * other side.
     *
     * <p>Two things can shut a portal: the switch of its own kind under
     * {@code portals}, and {@code cam-area} forbidding the world behind it, by
     * its dimension or by its name -
     * but only on level {@code always}, the level that keeps him out of such a place while he
     * flies, and only while {@code camera-mode.border-mode} has a border that
     * holds. A portal that is shut simply does not carry him anywhere; he keeps
     * standing where he is.</p>
     *
     * <p>Where a portal comes out cannot be asked beforehand, so a forbidden
     * biome or structure over there is found only by walking through once, see
     * {@link #afterPortal(Player, Location)}. From then on the portal is known
     * and shuts like the other two - for as long as what was found over there
     * still holds, which is looked over at every attempt.</p>
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCameraPortal(PlayerPortalEvent event) {
        Player player = event.getPlayer();
        CameraData data = cameraPlayers.get(player.getUniqueId());
        if (data == null) {
            return;
        }
        PortalKind kind = PortalKind.of(event.getCause());
        if (kind == null) {
            // An end gateway or a chorus fruit: no setting here rules over
            // those, only the distance to the body does.
            return;
        }
        boolean open = settings.getPortalRules().letsThrough(kind);
        String area = open ? forbiddenBehind(event.getFrom(), event.getTo()) : null;
        if (!open || area != null) {
            event.setCancelled(true);
            player.setPortalCooldown(PORTAL_COOLDOWN_TICKS);
            warnPortalShut(player, kind, area);
            return;
        }
        // The trip itself happens after this event, so the far side can only be
        // looked at from the next tick on.
        Location entry = event.getFrom().clone();
        Bukkit.getScheduler().runTask(plugin, () -> afterPortal(player, entry));
    }

    /**
     * What {@code cam-area} says against a trip through a portal that is open,
     * by the name of the area, or {@code null}. The world behind the portal is
     * known before the trip. A forbidden biome or structure only after it - so
     * what counts here is what an earlier trip turned up.
     */
    private String forbiddenBehind(Location from, Location to) {
        String area = forbiddenPortalWorld(to);
        return area != null ? area
                : settings.getPortalRules().forbiddenAreaBehind(from, this::forbiddenCamArea);
    }

    /**
     * The obsidian platform in the End, which the server builds anew for
     * whoever steps into the portal there, and only then asks with
     * {@link #onCameraPortal}: whatever stood on it was broken by a camera
     * that was not let through.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEndPlatform(PortalCreateEvent event) {
        if (event.getReason() == PortalCreateEvent.CreateReason.END_PLATFORM
                && event.getEntity() instanceof Player player && cameraPlayers.contains(player.getUniqueId())
                && (!settings.getPortalRules().letsThrough(PortalKind.END)
                || forbiddenBehind(player.getLocation(), new Location(event.getWorld(), 0.0, 0.0, 0.0)) != null)) {
            event.setCancelled(true);
        }
    }

    /**
     * The portal out of the End, which takes a player home like a respawn and
     * never asks with a {@link PlayerPortalEvent}: shut, he keeps standing in
     * it. Paper lets a plugin turn him away here already; elsewhere
     * {@link #onLeavingTheEnd} does it.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onEndExitEntered(EntityPortalEnterEvent event) {
        if (event.getEntity() instanceof Player player && cameraPlayers.contains(player.getUniqueId())
                && event instanceof Cancellable trip && !settings.getPortalRules().letsThrough(PortalKind.END)
                && event.getLocation().getWorld().getEnvironment() == World.Environment.THE_END
                && event.getLocation().getBlock().getType() == Material.END_PORTAL) {
            trip.setCancelled(true);
            warnPortalShut(player, PortalKind.END, null);
        }
    }

    /**
     * Where the portal out of the End takes a camera player, asked before the
     * trip as {@link #onCameraPortal} asks at the other portals: through a
     * shut one, or into a world {@code cam-area} forbids, only back to his
     * body.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onLeavingTheEnd(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        CameraData data = cameraPlayers.get(player.getUniqueId());
        if (data == null || event.getRespawnReason() != PlayerRespawnEvent.RespawnReason.END_PORTAL) {
            return;
        }
        boolean open = settings.getPortalRules().letsThrough(PortalKind.END);
        String area = open ? forbiddenPortalWorld(event.getRespawnLocation()) : null;
        if (!open || area != null) {
            event.setRespawnLocation(home(data));
            data.setPortalAnchor(null);
            data.setPortalEntry(null);
            // Back at his body, no spot shows him its time any more.
            plugin.getSpots().dropLook(player);
            warnPortalShut(player, PortalKind.END, area);
            return;
        }
        Location entry = player.getLocation();
        Bukkit.getScheduler().runTask(plugin, () -> afterPortal(player, entry));
    }

    /**
     * A portal newly built lets go of every remembered portal it stands close
     * enough to, see
     * {@link PortalRules#forgetPortalsNear(org.bukkit.World, java.util.Collection)}.
     *
     * <p>Watched in every world and not only where camera players are: the one
     * building the portal is usually not the one who will be turned away by
     * it.</p>
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPortalCreated(PortalCreateEvent event) {
        // The end platform does not count: it is set anew every time
        // somebody arrives in the End, and would throw away what was
        // remembered there on every other visit.
        if (event.getReason() == PortalCreateEvent.CreateReason.END_PLATFORM) {
            return;
        }
        settings.getPortalRules().forgetPortalsNear(event.getWorld(), event.getBlocks());
    }

    /**
     * The world a portal leads into, when {@code cam-area} does not allow
     * camera mode in it at all, by its dimension or by its name.
     *
     * <p>Only level {@code always} keeps the player out of it: {@code start} has a say over the
     * start alone and lets him fly wherever he likes afterwards, portals
     * included. So does a border that holds nobody back, see
     * {@link CamSettings#keepsOutOfAreas()}.</p>
     *
     * @return the name of the world or dimension, or {@code null} when the
     *         portal may be used
     */
    private String forbiddenPortalWorld(Location to) {
        return settings.keepsOutOfAreas() ? settings.getCamAreaRules().forbiddenWorld(to) : null;
    }

    /**
     * The world, dimension, biome or structure that keeps camera mode out of
     * this spot, gated by the same level as {@link #forbiddenPortalWorld}.
     *
     * <p>Asked at the far side of a portal twice: once when a trip comes out
     * there, and from then on every time that portal is stepped into again -
     * an area that has been taken apart in the meantime is not to hold the
     * portal shut, see
     * {@link PortalRules#forbiddenAreaBehind(Location, PortalRules.AreaCheck)}.</p>
     *
     * @return the name of the area, or {@code null} when camera mode is allowed
     *         there
     */
    private String forbiddenCamArea(Location where) {
        return settings.keepsOutOfAreas() ? settings.getCamAreaRules().forbiddenArea(where) : null;
    }

    /**
     * Tells the player why the portal did not take him along: the portal itself
     * is shut, or camera mode is not allowed in what lies behind it.
     *
     * <p>He keeps standing in the portal, which asks again and again, so the
     * message waits {@value #WARNING_SECONDS} seconds before it is sent
     * a second time.</p>
     *
     * @param area the forbidden dimension behind the portal, or the biome or
     *             structure an earlier trip through it came out in, or
     *             {@code null} when the portal is shut on its own
     */
    private void warnPortalShut(Player player, PortalKind kind, String area) {
        if (!mayWarn(portalMessageCooldown, player, WARNING_SECONDS)) {
            return;
        }
        settings.sounds().border().play(player);
        if (area != null) {
            messages.sendMessage(player, "cam-area-limit", "{area}", area);
        } else {
            messages.sendMessage(player, "portal-blocked", "{portal}",
                    messages.getName("portal-names", kind.getConfigName(), kind.getConfigName()));
        }
    }

    /**
     * What the camera player finds on the far side of a portal, one tick after
     * the trip.
     *
     * <p>His body stays where it was, so the far side decides what
     * {@code camera-mode.max-distance} is measured from: in another world it is
     * the portal he came out of, and once he is back in the world of his body
     * that body counts again. Whoever comes out too far away from it is brought
     * back, and so is whoever comes out in a biome or a structure camera mode is
     * not allowed in - a portal is not asked beforehand where it comes out. The
     * second kind is written down, together with the spot the trip came out at,
     * so that the same portal turns the next camera player away instead of
     * sending him over first - and so that the note can be checked against the
     * world later on instead of being believed.</p>
     *
     * @param entry where he stepped into the portal, the spot he is brought back
     *              to under {@code portals.return-to: portal}
     */
    private void afterPortal(Player player, Location entry) {
        CameraData data = cameraPlayers.get(player.getUniqueId());
        if (data == null || !player.isOnline()) {
            return;
        }
        Location arrival = player.getLocation();
        boolean withBody = data.getBody().getWorld().equals(arrival.getWorld());
        data.setPortalAnchor(withBody ? null : arrival.clone());
        if (!withBody && data.getPortalEntry() == null) {
            // The first portal of the trip is the one he is brought back to,
            // not whichever he went through last: that one is in the world he
            // is being taken out of.
            data.setPortalEntry(entry);
        }
        String area = forbiddenCamArea(arrival);
        if (area != null) {
            // Now it is known where this portal comes out. Without this the
            // player would be sent over and straight back again on every
            // trip through it.
            settings.getPortalRules().rememberForbiddenArea(entry, area, arrival);
            settings.sounds().border().play(player);
            messages.sendMessage(player, "portal-return-area", "{area}", area);
            bringBack(player, data);
            return;
        }
        if (settings.cameraMode().limitsDistance() && beyondMaxDistance(data, arrival)) {
            settings.sounds().border().play(player);
            messages.sendMessage(player, "portal-return-distance", "{distance}",
                    String.valueOf(settings.cameraMode().maxDistance()), "{from}", distanceAnchorName(data, arrival));
            bringBack(player, data);
            return;
        }
        if (withBody) {
            // He is home, the trip is over: the next one gets a starting portal
            // of its own.
            data.setPortalEntry(null);
        }
    }

    /**
     * Puts a player back where camera mode holds him: at his body, or at the
     * portal he set out through, see {@code portals.return-to}.
     *
     * <p>The portal is only taken when it is a spot he would be allowed to stand
     * in anyway - in the world of his body and inside the distance to it -
     * otherwise he would be brought back to a place he would be brought back
     * from again. Without a portal to go back to it is the body, which is always
     * there.</p>
     *
     * @return whether the server carried the teleport out
     */
    private boolean bringBack(Player player, CameraData data) {
        Location entry = data.getPortalEntry();
        Location target = returnTarget(data, entry);
        boolean moved = putDown(player, data, target);
        if (moved && target != entry) {
            // Back at his body, no spot shows him its time any more.
            plugin.getSpots().dropLook(player);
        }
        return moved;
    }

    /**
     * Takes the camera back to its body and lets camera mode run on, for
     * {@code /cam back}: from wherever it is, a world away included. He keeps
     * looking the way he looked, only the spot changes - the same spot he
     * started from.
     *
     * @return whether the server carried the teleport out
     */
    public boolean returnToBody(Player player, CameraData data) {
        return returnHome(player, data);
    }

    /**
     * Takes the camera back to its body and lets camera mode run on, for a
     * signal that is lost under {@code signal.lost: back}. He keeps looking
     * the way he looked.
     *
     * @return whether the server carried the teleport out
     */
    public boolean returnHome(Player player, CameraData data) {
        Location target = home(data);
        Location at = player.getLocation();
        target.setYaw(at.getYaw());
        target.setPitch(at.getPitch());
        return putDown(player, data, target);
    }

    /**
     * Where the camera is held from in the world of its body: the body - the
     * distance, the signal and the wall go out from there.
     */
    public Location home(CameraData data) {
        return data.getBody().getLocation();
    }

    /**
     * Where the signal goes out from in the world of the body: the eyes of the
     * body. Those of the entity that takes its hits: under a low ceiling that
     * one lies the way the player did, while an armour stand has its head in
     * the block.
     */
    public Location homeEyes(Player player, CameraData data) {
        return data.getDamageTarget().getEyeLocation();
    }

    /**
     * Puts the camera down at a spot of {@code /cam spot}, where
     * {@code /cam resume} goes on, or next to the guide of
     * {@code /cam follow}, as camera mode's own teleport, and lets camera
     * mode run on. Whether it may go there is for the caller to say
     * beforehand: the same as where it may fly. The guide may be in the world
     * a portal took the guest to, see {@link #putDown}.
     *
     * @return whether the server carried the teleport out
     */
    public boolean jumpTo(Player player, CameraData data, Location target) {
        return putDown(player, data, target);
    }

    /**
     * Whether this spot lies further from the body than
     * {@code camera-mode.max-distance} lets the camera fly, under
     * {@code max-distance-mode: fixed} with a border that holds - for a spot
     * of {@code /cam spot} in the world of the body.
     */
    public boolean beyondFlightDistance(CameraData data, Location location) {
        return settings.cameraMode().limitsDistance() && beyondMaxDistance(data, location);
    }

    /**
     * Teleports the camera to a spot camera mode holds it at, as camera mode's
     * own teleport, and keeps it flying there.
     *
     * @return whether the server carried the teleport out
     */
    private boolean putDown(Player player, CameraData data, Location target) {
        // A name sitting on him would turn the teleport down.
        plugin.getNameTag().takeOffForTeleport(player);
        boolean moved = plugin.getTeleportGuard().teleport(player, target);
        if (moved && (target.getWorld() == null || target.getWorld().equals(data.getBody().getWorld()))) {
            // Back in the world of his body: whatever he was measured against
            // over there is done with. Not so for a guest of /cam follow put
            // down after his guide in the world a portal took him to - the
            // portal he came out of is still what holds him there, and the
            // one he set out through still the way back. Without them he
            // would count as lost out there and be sent home at the next step.
            data.setPortalAnchor(null);
            data.setPortalEntry(null);
        }
        // He may well have been set down in the portal he set out through.
        player.setPortalCooldown(PORTAL_COOLDOWN_TICKS);
        keepFlying(player);
        return moved;
    }

    /** Where {@link #bringBack(Player, CameraData)} puts the player down. */
    private Location returnTarget(CameraData data, Location entry) {
        if (settings.getPortalRules().getReturnTo() == PortalReturn.PORTAL && entry != null
                && entry.getWorld().equals(data.getBody().getWorld())
                && (!settings.cameraMode().limitsDistance() || !beyondMaxDistance(data, entry))) {
            return entry;
        }
        return home(data);
    }

    /**
     * Keeps the player in the air after he was teleported, which takes flight
     * away from him. Done once more a tick later: the client is sent its own
     * flight state along with the teleport and would otherwise let him drop.
     *
     * <p>Also used by {@link de.elia.cameraplugin.ghast.CamGhastGuard} after it
     * has lifted the camera off a happy ghast.</p>
     */
    public void keepFlying(Player player) {
        player.setAllowFlight(true);
        player.setFlying(true);
        new BukkitRunnable() {
            @Override
            public void run() {
                if (player.isOnline() && cameraPlayers.contains(player.getUniqueId())) {
                    player.setAllowFlight(true);
                    player.setFlying(true);
                }
            }
        }.runTaskLater(plugin, 1L);
    }

    /**
     * Gives the camera players their flight back every tick, should anything
     * have taken it, see {@link #holdFlight()}.
     */
    public void startHoldingFlight() {
        stopHoldingFlight();
        flightTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::holdFlight, 1L, 1L);
    }

    /** Stops {@link #startHoldingFlight()}, when the plugin is switched off. */
    public void stopHoldingFlight() {
        if (flightTask != null) {
            flightTask.cancel();
            flightTask = null;
        }
    }

    /** Holds the flight of the cameras from the start of the plugin on, see {@link #startHoldingFlight()}. */
    @Override
    public void start() {
        startHoldingFlight();
    }

    /** Stops holding the flight when the plugin is switched off, see {@link #stopHoldingFlight()}. */
    @Override
    public void onDisable() {
        stopHoldingFlight();
    }

    /**
     * Gives every camera player whose flight something else has taken the
     * flight back, and keeps the camera in the air.
     *
     * <p>Camera mode lets the player fly, and nothing in it takes that away
     * again before the end. Other things do: {@code /gamemode}, or any plugin
     * changing the game mode, takes the flight along with the mode, and
     * world plugins set the game mode or the flight of a world on whoever
     * comes into it, or reset the flight on a change of world - through a
     * portal, say. That alone only lets the camera drop. But where it is then
     * held up in the air - at the border of {@code max-distance} over the
     * void, on a wall only its client has or by steps that are turned back -
     * the server sees a player who may not fly and does not fall, and after
     * four seconds throws the player off with "Flying is not enabled on this
     * server", on every server with {@code allow-flight=false}, the default
     * of {@code server.properties}.</p>
     *
     * <p>Asked every tick: a camera that has lost its flight drops at
     * once.</p>
     */
    private void holdFlight() {
        for (UUID id : cameraPlayers.ids()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && !player.getAllowFlight()) {
                player.setAllowFlight(true);
                player.setFlying(true);
            }
        }
    }

    /**
     * Whether this spot lies further from the body than
     * {@code camera-mode.max-distance} allows.
     *
     * <p>Measured from the body, or, while the player is in a world his body is
     * not in, from the portal he came out of there: his body cannot be reached
     * from that world, so the portal takes its place. A player in a world
     * neither of the two is in - one that something else carried him into - has
     * nothing left to measure against and counts as too far away, which brings
     * him back to his body.</p>
     */
    private boolean beyondMaxDistance(CameraData data, Location location) {
        Location anchor = distanceAnchor(data, location);
        double max = settings.cameraMode().maxDistance();
        return anchor == null || location.distanceSquared(anchor) > max * max;
    }

    /**
     * What the distance to the body is measured from in the world of this spot,
     * or {@code null} when nothing there can be measured against. The wall of
     * {@link CamBorderWall} stands around the same spot, and the action bar
     * of {@code action-bar.display: distance} points to it.
     */
    public Location distanceAnchor(CameraData data, Location location) {
        Location home = home(data);
        if (home.getWorld().equals(location.getWorld())) {
            return home;
        }
        Location portal = data.getPortalAnchor();
        return portal != null && portal.getWorld().equals(location.getWorld()) ? portal : null;
    }

    /**
     * Whether this step would carry the camera into lava, water or powder snow
     * while its switch under {@code camera-mode} is off, see
     * {@link FlightMedium}.
     *
     * <p>The step is simply cancelled, the way {@code cam-area} and
     * {@code camera-mode.max-distance} stop it at their border: the camera
     * stays at the edge, and camera mode goes on. Only a block the body is not
     * in already counts, so a camera the water has run over can still get out
     * of it, but no further in. Under {@code border-mode: barrier} the edge is
     * a wall of {@code border-block-lava}, {@code -water} or
     * {@code -powder-snow} as well, see {@link CamBorderWall}, and this check
     * only stays behind it - under {@code push-back} and {@code false} it is
     * all there is, as the switch of the medium asks for a border whatever
     * the mode.</p>
     *
     * <p>The warning waits as long as the one at the distance border,
     * {@value #WARNING_SECONDS} seconds: the step is stopped again
     * and again as long as the player keeps pushing against the edge.</p>
     */
    private boolean entersClosedMedium(Player player, Location from, Location to) {
        FlightMedium medium = FlightMedium.reachedInto(player, settings, from, to);
        if (medium == null) {
            return false;
        }
        warnMedium(player, medium);
        return true;
    }

    /**
     * Tells the player which of lava, water and powder snow keeps the camera
     * out, at most once every {@value #WARNING_SECONDS} seconds.
     */
    private void warnMedium(Player player, FlightMedium medium) {
        if (mayWarn(mediumMessageCooldown, player, WARNING_SECONDS)) {
            settings.sounds().border().play(player);
            messages.sendMessage(player, medium.getFlightMessage());
        }
    }

    /**
     * Whether this step would carry the player into an area camera mode is not
     * allowed in, which only level {@code always} keeps him out of.
     *
     * <p>He is stopped at the border and not sent back to his body: the step is
     * simply cancelled, the same way {@code camera-mode.max-distance} does it.
     * Whoever already stands in such an area - because the rule only came later,
     * say - may keep moving until he is out of it, otherwise he would sit there
     * stuck.</p>
     *
     * <p>Only a step that leaves the block is looked at. Looking around fires
     * this event as well, and the biome of a spot does not change from that.</p>
     */
    private boolean entersForbiddenArea(Player player, Location from, Location to) {
        if (!settings.keepsOutOfAreas()
                || (from.getBlockX() == to.getBlockX()
                    && from.getBlockY() == to.getBlockY()
                    && from.getBlockZ() == to.getBlockZ()
                    && from.getWorld().equals(to.getWorld()))) {
            return false;
        }
        String area = settings.getCamAreaRules().forbiddenArea(to);
        if (area == null || settings.getCamAreaRules().forbiddenArea(from) != null) {
            return false;
        }
        warnAreaLimit(player, area);
        return true;
    }

    /**
     * Tells the player which area camera mode is not allowed in, at most once
     * every {@value #WARNING_SECONDS} seconds.
     */
    private void warnAreaLimit(Player player, String area) {
        if (mayWarn(areaMessageCooldown, player, WARNING_SECONDS)) {
            settings.sounds().border().play(player);
            messages.sendMessage(player, "cam-area-limit", "{area}", area);
        }
    }
}
