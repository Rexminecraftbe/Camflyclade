package de.elia.cameraplugin.teleport;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tells {@link CamTeleportGuard} where a teleport of EssentialsX is headed.
 *
 * <p>The teleport the server sees does not say it: EssentialsX looks for safe
 * ground first, and from a camera in the air that is down below it - its
 * {@code /tpa} brought a player to where the camera looked, and camera mode
 * ran on. Before it looks, it says in an event of its own where it is asked to
 * go.</p>
 *
 * <p>{@code /tpahere} goes to where the player stood when he asked, and in
 * camera mode that was his camera. The request goes to his body instead, also
 * when camera mode has ended by the time it is accepted.</p>
 *
 * <p>Everything by reflection, as in {@link EssentialsBack}.</p>
 */
final class EssentialsTeleports {

    private static final String TELEPORT = "net.ess3.api.events.teleport.PreTeleportEvent";
    private static final String REQUEST = "net.ess3.api.events.TPARequestEvent";
    private static final String ANSWER = "net.essentialsx.api.v2.events.TeleportRequestResponseEvent";

    private final Plugin plugin;
    private final CamTeleportGuard guard;
    /**
     * Where the bodies stood of those who asked from camera mode, by who is to
     * come to them, and by who asked.
     */
    private final Map<UUID, Map<UUID, Location>> asked = new HashMap<>();
    /** Whom somebody who said yes to such a request is on his way to. */
    private final Map<UUID, Host> hosts = new HashMap<>();

    /** Who asked from camera mode, and where his body stood. */
    private record Host(UUID player, Location body) {
    }

    /** What is done with one of the events. */
    private interface Handler {
        void on(Event event) throws ReflectiveOperationException;
    }

    EssentialsTeleports(Plugin plugin, CamTeleportGuard guard) {
        this.plugin = plugin;
        this.guard = guard;
    }

    /** Listens to EssentialsX, where it is on the server - loaded, if not started yet. */
    void register() {
        Plugin essentials = Bukkit.getPluginManager().getPlugin("Essentials");
        if (essentials == null) {
            return;
        }
        ClassLoader loader = essentials.getClass().getClassLoader();
        listen(loader, TELEPORT, this::onTeleport);
        listen(loader, REQUEST, this::onRequest);
        listen(loader, ANSWER, this::onAnswer);
    }

    /** Forgets what is noted down for a player who left. */
    void forget(UUID player) {
        asked.remove(player);
        hosts.remove(player);
    }

    private void listen(ClassLoader loader, String name, Handler handler) {
        Class<? extends Event> type;
        try {
            type = Class.forName(name, true, loader).asSubclass(Event.class);
        } catch (ClassNotFoundException | ClassCastException | LinkageError ex) {
            return; // another version, or another plugin that goes by its name
        }
        plugin.getServer().getPluginManager().registerEvent(type, new Listener() {
        }, EventPriority.MONITOR, (listener, event) -> {
            if (!type.isInstance(event)) {
                return;
            }
            try {
                handler.on(event);
            } catch (NoSuchMethodException ex) {
                // Another version: its teleports go as they did.
            } catch (ReflectiveOperationException ex) {
                throw new EventException(ex);
            }
        }, plugin, true);
    }

    private void onTeleport(Event event) throws ReflectiveOperationException {
        Player traveller = playerOf(event, "getTeleportee");
        Location target;
        try {
            target = (Location) read(read(event, "getTarget"), "getLocation");
        } catch (InvocationTargetException ex) {
            // Whom he was to go to has left while he waited for the teleport:
            // EssentialsX itself finds out right after this.
            return;
        }
        if (traveller == null || target == null) {
            return;
        }
        Host host = hosts.remove(traveller.getUniqueId());
        guard.headFor(traveller, target, (TeleportCause) read(event, "getTeleportCause"),
                host != null && host.body().equals(target) ? host.player() : null);
    }

    private void onRequest(Event event) throws ReflectiveOperationException {
        Player asking = (Player) read(read(event, "getRequester"), "getPlayer");
        Player target = playerOf(event, "getTarget");
        if (asking == null || target == null) {
            return;
        }
        // One request for each who asks: the new one takes the place of the old.
        Location body = (boolean) read(event, "isTeleportHere") ? guard.bodyOf(asking) : null;
        Map<UUID, Location> bodies = asked.computeIfAbsent(target.getUniqueId(), id -> new HashMap<>());
        if (body == null) {
            bodies.remove(asking.getUniqueId());
        } else {
            bodies.put(asking.getUniqueId(), body);
        }
    }

    private void onAnswer(Event event) throws ReflectiveOperationException {
        Player answering = playerOf(event, "getRequestee");
        Player asking = playerOf(event, "getRequester");
        if (answering == null || asking == null) {
            return;
        }
        Location body = asked.getOrDefault(answering.getUniqueId(), Map.of()).get(asking.getUniqueId());
        if (body == null) {
            return;
        }
        asked.get(answering.getUniqueId()).remove(asking.getUniqueId());
        if (!(boolean) read(event, "isAccept") || !guard.endsCamMode(TeleportCause.COMMAND)) {
            return;
        }
        Object request = read(event, "getTpaRequest");
        request.getClass().getMethod("setLocation", Location.class).invoke(request, body.clone());
        hosts.put(answering.getUniqueId(), new Host(asking.getUniqueId(), body));
    }

    /** The player behind one of the users the event names, or {@code null}. */
    private static Player playerOf(Event event, String user) throws ReflectiveOperationException {
        return (Player) read(read(event, user), "getBase");
    }

    /** What the method without parameters gives back, or {@code null} for {@code null}. */
    private static Object read(Object from, String method) throws ReflectiveOperationException {
        if (from == null) {
            return null;
        }
        Method getter = from.getClass().getMethod(method);
        return getter.invoke(from);
    }
}
