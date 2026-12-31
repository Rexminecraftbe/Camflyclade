package de.elia.cameraplugin.scoreboard;

import de.elia.cameraplugin.session.CameraPlayers;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.vehicle.VehicleEntityCollisionEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Keeps players, mobs and vehicles off the bodies where the team
 * {@code cam_body} does not.
 *
 * <p>Paper can be told that only players belong to a team:
 * {@code scoreboards.allow-non-player-entities-on-scoreboards} in its
 * settings of a world, {@code false} on a server that has brought its files
 * along from the versions it was the default of. The scoreboard still takes
 * the body in, but the game no longer finds its team, and the first cow that
 * brushed against it ended the flight.</p>
 *
 * <p>Paper then asks before anything pushes anything, and that is listened
 * to only on such a server and only while there is a body: with a listener,
 * the server fires the event for every two animals of a herd.</p>
 */
final class BodyPushGuard implements Listener {

    /** Paper's event for two entities that push each other, looked up at runtime: Spigot has neither it nor the setting. */
    private static final String PAPER_EVENT = "io.papermc.paper.event.entity.EntityCollideWithEntityEvent";
    /** The two of them, on Paper's event. */
    private static final String PAPER_ENTITIES = "getEntities";

    private final JavaPlugin plugin;
    private final CameraPlayers cameraPlayers;
    private boolean listening;

    BodyPushGuard(JavaPlugin plugin, CameraPlayers cameraPlayers) {
        this.plugin = plugin;
        this.cameraPlayers = cameraPlayers;
    }

    /** Takes over for the team this body has just been put into, where the server does not find it. */
    void watch(Entity body) {
        if (listening || !plugin.isEnabled() || findsTeam(body)) {
            return;
        }
        listening = true;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        registerPaperEvent();
    }

    /** No body is to be kept from being pushed any more. */
    void rest() {
        if (listening) {
            listening = false;
            HandlerList.unregisterAll(this);
        }
    }

    /** Whether the game itself finds the team of this entity. What cannot be asked, does. */
    private static boolean findsTeam(Entity entity) {
        try {
            Object handle = entity.getClass().getMethod("getHandle").invoke(entity);
            return handle.getClass().getMethod("getTeam").invoke(handle) != null;
        } catch (ReflectiveOperationException ex) {
            return true;
        }
    }

    private void registerPaperEvent() {
        Class<? extends Event> pushEvent;
        Method entities;
        try {
            pushEvent = Class.forName(PAPER_EVENT).asSubclass(Event.class);
            entities = pushEvent.getMethod(PAPER_ENTITIES);
        } catch (ClassNotFoundException | NoSuchMethodException | ClassCastException ex) {
            return;
        }
        plugin.getServer().getPluginManager().registerEvent(pushEvent, this, EventPriority.LOWEST,
                (listener, event) -> {
                    try {
                        for (Object entity : (List<?>) entities.invoke(event)) {
                            if (isHeld((Entity) entity)) {
                                ((Cancellable) event).setCancelled(true);
                            }
                        }
                    } catch (ReflectiveOperationException ex) {
                        throw new EventException(ex);
                    }
                }, plugin, true);
    }

    /** A minecart neither takes a body along nor pushes it. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onVehicleCollision(VehicleEntityCollisionEvent event) {
        if (isHeld(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** A boat takes on board whatever it touches, without asking for a push first. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onMount(EntityMountEvent event) {
        if (event.getMount() instanceof Boat && isHeld(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    private boolean isHeld(Entity entity) {
        return cameraPlayers.getBodyOrHitboxOwner(entity) != null;
    }
}
