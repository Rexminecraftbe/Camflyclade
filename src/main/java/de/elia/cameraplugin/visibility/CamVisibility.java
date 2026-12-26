package de.elia.cameraplugin.visibility;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.CameraPlayers;
import de.elia.cameraplugin.session.SessionTask;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.UUID;

/**
 * Who sees a camera player, after {@code appearance.player-visibility}.
 */
public final class CamVisibility {

    /** The metadata vanish plugins put on whom they hide, which the web maps read as well. */
    private static final String VANISHED = "vanished";

    private final CameraPlugin plugin;
    private final CamSettings settings;
    private final CameraPlayers cameraPlayers;

    public CamVisibility(CameraPlugin plugin, CamSettings settings, CameraPlayers cameraPlayers) {
        this.plugin = plugin;
        this.settings = settings;
        this.cameraPlayers = cameraPlayers;
    }

    /** Whether a vanish plugin hides the player: as the metadata such plugins put on him say. */
    public static boolean vanished(Player player) {
        for (MetadataValue value : player.getMetadata(VANISHED)) {
            if (value.asBoolean()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether the camera player is turned invisible. Mode NONE takes him away
     * from everybody and the effect is the only thing left that still does so,
     * so there it is applied even when the option is switched off.
     */
    public boolean needsInvisibility() {
        return settings.cameraMode().invisible()
                || settings.cameraMode().visibilityMode() == VisibilityMode.NONE;
    }

    /**
     * Keeps the camera player invisible while his camera mode runs, where
     * {@link #needsInvisibility()} says so: the effect comes back in the next
     * tick, before anybody sees him, when somebody takes it off him - with
     * {@code /effect clear}, or a {@code /heal} that takes his effects along.
     */
    public void keepInvisible(Player player) {
        if (!needsInvisibility()) {
            return;
        }
        turnInvisible(player);
        CameraData data = cameraPlayers.get(player.getUniqueId());
        new SessionTask() {
            @Override
            public void run() {
                if (!player.isOnline() || cameraPlayers.get(player.getUniqueId()) != data) {
                    cancel();
                    return;
                }
                turnInvisible(player);
            }
        }.runTaskTimer(plugin.getSessionTicker(), player, 1L, 1L);
    }

    private static void turnInvisible(Player player) {
        if (!player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, Integer.MAX_VALUE, 0, false, false));
        }
    }

    /**
     * Puts one viewer on the right side of the camera player.
     *
     * <p>Mode NONE leans on the invisibility instead of hiding the player from
     * the client: {@code hidePlayer} would take him out of the tab list as well,
     * and he is supposed to stay in there. What that costs is worn equipment -
     * the camera head keeps being drawn on an invisible player.</p>
     *
     * <p>A viewer in photo mode is left alone: it keeps every player out of
     * his picture, camera players as well, and hands him back to this when it
     * ends, see {@link de.elia.cameraplugin.photo.CamPhotoMode}. So is a
     * camera player {@code anti-scouting} hides from the viewer, being too
     * far away, see {@link de.elia.cameraplugin.scout.CamScoutGuard}, and one
     * a tour hides from him with {@code hidePlayer}, see
     * {@link de.elia.cameraplugin.tour.CamTour#hidesPlayer}.</p>
     *
     * <p>While the plugin is being switched off, nobody is hidden: camera
     * mode ends for everybody then, one after the other, and Bukkit turns
     * {@code hidePlayer} down for a plugin that is not enabled. Showing goes
     * on.</p>
     */
    public void applyVisibility(Player camPlayer, Player viewer) {
        if (camPlayer.equals(viewer)) return;
        if (plugin.getPhotoMode().hidesPlayersFrom(viewer)) return;
        if (plugin.getScoutGuard().hides(viewer, camPlayer)) return;
        if (plugin.getTour().hidesPlayer(viewer, camPlayer)) return;
        switch (settings.cameraMode().visibilityMode()) {
            case CAM -> {
                if (cameraPlayers.contains(viewer.getUniqueId())) {
                    viewer.showPlayer(plugin, camPlayer);
                } else if (plugin.isEnabled()) {
                    viewer.hidePlayer(plugin, camPlayer);
                }
            }
            // ALL shows him with the outline, NONE leans on the invisibility -
            // either way the entity stays where it is.
            case ALL, NONE -> viewer.showPlayer(plugin, camPlayer);
        }
    }

    public void updateVisibilityForAll() {
        for (UUID camId : cameraPlayers.ids()) {
            Player cam = Bukkit.getPlayer(camId);
            if (cam == null) continue;
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                applyVisibility(cam, viewer);
            }
        }
    }
}
