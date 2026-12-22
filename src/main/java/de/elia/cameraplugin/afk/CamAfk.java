package de.elia.cameraplugin.afk;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.camfly2.PluginPart;
import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.EndReason;
import de.elia.cameraplugin.session.SessionTask;
import de.elia.cameraplugin.timelimit.CamTimeLimit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ends camera mode once the camera has stood still for a while, with
 * {@code afk.end: true}: nobody leaves a body standing around for hours, and
 * no battery runs empty while nobody flies.
 *
 * <p>Still means the player does nothing at all: he does not fly, does not
 * look around and does not turn the mouse wheel. A step the border turns
 * away counts as doing something - he is at the keys, only the camera cannot
 * go there. {@code warning-seconds} before the end of the while, he is
 * warned with the sound and the line of {@code end-warning} - once, and
 * again only after he has done something in between.</p>
 *
 * <p>What he does is noted for the statistics as well, whether camera mode
 * ends or not: with {@code afk.seconds} more than 0, time he does nothing
 * does not count there after so many seconds, see
 * {@link CameraData#noteActive}.</p>
 */
public final class CamAfk implements Listener, PluginPart {

    /** Ticks between two looks at how long a camera has stood still. */
    private static final long INTERVAL = 20L;

    private final CameraPlugin plugin;
    private final CamSettings settings;
    private final Messages messages;
    /** When each camera player last did something, as {@link System#currentTimeMillis()} counts. */
    private final Map<UUID, Long> lastActive = new HashMap<>();
    private final Map<UUID, SessionTask> tasks = new HashMap<>();

    public CamAfk(CameraPlugin plugin) {
        this.plugin = plugin;
        this.settings = plugin.getSettings();
        this.messages = plugin.getMessages();
    }

    /** Starts the clock for a player who has just entered camera mode. */
    public void startFor(Player player) {
        stopFor(player);
        AfkSettings afk = settings.afk();
        if (!afk.endsCamMode()) {
            return;
        }
        UUID id = player.getUniqueId();
        lastActive.put(id, System.currentTimeMillis());
        long limit = afk.millis();
        int warning = afk.warningSeconds();
        long warnAt = limit - warning * 1000L;
        SessionTask task = new SessionTask() {
            /** Whether he has been warned since he last did something. */
            private boolean warned;

            @Override
            public void run() {
                Long active = lastActive.get(id);
                if (!player.isOnline() || !plugin.isInCameraMode(player) || active == null) {
                    stopFor(player);
                    return;
                }
                long still = System.currentTimeMillis() - active;
                double left = (limit - still) / 1000.0;
                if (still < warnAt) {
                    warned = false;
                } else if (warning > 0 && !warned && left > 0.0) {
                    warned = true;
                    plugin.getEndWarning().warn(player, left, "end-warning-afk");
                }
                if (left <= 0.0) {
                    plugin.exitCameraMode(player, EndReason.AFK);
                    messages.sendMessage(player, "afk-ended",
                            "{time}", CamTimeLimit.formatDuration(afk.seconds()));
                }
            }
        };
        task.runTaskTimer(plugin.getSessionTicker(), player, INTERVAL, INTERVAL);
        tasks.put(id, task);
    }

    /** Stops the clock of a player leaving camera mode. */
    public void stopFor(Player player) {
        UUID id = player.getUniqueId();
        lastActive.remove(id);
        SessionTask task = tasks.remove(id);
        if (task != null) {
            task.cancel();
        }
    }

    /**
     * A step or a look around. Also one that something turned away, the
     * border say: the player was at the keys all the same.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ()
                && from.getYaw() == to.getYaw() && from.getPitch() == to.getPitch())) {
            return;
        }
        noteActive(event.getPlayer());
    }

    /** A turn of the mouse wheel, which changes the speed and is cancelled for that. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onSlotChange(PlayerItemHeldEvent event) {
        noteActive(event.getPlayer());
    }

    /** He did something, or a tour took him along: his time without doing anything starts anew. */
    public void noteActive(Player player) {
        long now = System.currentTimeMillis();
        lastActive.computeIfPresent(player.getUniqueId(), (id, last) -> now);
        CameraData data = plugin.getCameraPlayers().get(player.getUniqueId());
        if (data != null) {
            data.noteActive(now, settings.afk().millis());
        }
    }

    /** Stops every clock, when the plugin is switched off. */
    @Override
    public void onDisable() {
        for (SessionTask task : tasks.values()) {
            task.cancel();
        }
        tasks.clear();
        lastActive.clear();
    }
}
