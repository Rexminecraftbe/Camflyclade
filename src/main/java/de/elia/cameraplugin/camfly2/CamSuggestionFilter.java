package de.elia.cameraplugin.camfly2;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandSendEvent;

import java.util.Locale;

/** Keeps the namespaced form of {@code /cam} out of the command suggestions. */
public final class CamSuggestionFilter implements Listener {

    private final CameraPlugin plugin;

    public CamSuggestionFilter(CameraPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void filterCommandSuggestions(PlayerCommandSendEvent event) {
        // Remove the namespaced variant of our command from the suggestion list
        // so only "/cam" is shown when tab completing. Using the plugin name
        // ensures this works even if the plugin is renamed.
        String namespaced = plugin.getName().toLowerCase(Locale.ROOT) + ":cam";
        event.getCommands().removeIf(cmd -> cmd.equalsIgnoreCase(namespaced));
    }
}
