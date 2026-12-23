package de.elia.cameraplugin.interaction;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

import java.util.UUID;
import java.util.function.Predicate;

/**
 * Keeps the signs of EssentialsX - {@code [Heal]}, {@code [Kit]},
 * {@code [Buy]} - out of reach of the camera.
 *
 * <p>EssentialsX serves a sign whether the click on it is cancelled or not,
 * and before {@link CamInteractionGuard} gets to it. It asks in an event of
 * its own first, and that one is cancelled here.</p>
 *
 * <p>By reflection, the plugin is not there on every server.</p>
 */
public final class EssentialsSigns {

    private static final String INTERACT = "net.ess3.api.events.SignInteractEvent";

    private EssentialsSigns() {
    }

    /**
     * Listens to EssentialsX, where it is on the server - loaded, if not
     * started yet.
     *
     * @param inCameraMode whether the player with this id is in camera mode
     */
    public static void watch(Plugin plugin, Predicate<UUID> inCameraMode) {
        Plugin essentials = Bukkit.getPluginManager().getPlugin("Essentials");
        if (essentials == null) {
            return;
        }
        Class<? extends Event> type;
        try {
            type = Class.forName(INTERACT, true, essentials.getClass().getClassLoader()).asSubclass(Event.class);
        } catch (ClassNotFoundException | ClassCastException | LinkageError ex) {
            return; // another version, or another plugin that goes by its name
        }
        plugin.getServer().getPluginManager().registerEvent(type, new Listener() {
        }, EventPriority.LOWEST, (listener, event) -> {
            if (!type.isInstance(event)) {
                return;
            }
            try {
                Object user = event.getClass().getMethod("getUser").invoke(event);
                if (user.getClass().getMethod("getBase").invoke(user) instanceof Player player
                        && inCameraMode.test(player.getUniqueId())) {
                    ((Cancellable) event).setCancelled(true);
                }
            } catch (NoSuchMethodException ex) {
                // Another version: its signs work as they did.
            } catch (ReflectiveOperationException ex) {
                throw new EventException(ex);
            }
        }, plugin, true);
    }
}
