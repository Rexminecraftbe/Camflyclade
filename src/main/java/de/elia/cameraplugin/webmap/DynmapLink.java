package de.elia.cameraplugin.webmap;

import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A layer of the plugin on Dynmap, as a marker set of its own: a marker for
 * each pin, and its text on a click - with the camera icon for a spot and a
 * camera, with the walking man for a body. The players in camera mode have
 * their name beside the icon at all times, as Dynmap shows its own players;
 * a spot has it only on hovering, where there may be many.
 *
 * <p>Checked against {@code us.dynmap:DynmapCoreAPI} and {@code dynmap-api}
 * 3.8; the plugin itself is the {@code DynmapAPI}:</p>
 * <ul>
 *   <li>{@code markerAPIInitialized()}, {@code getMarkerAPI()}</li>
 *   <li>{@code MarkerAPI.getMarkerSet(String)},
 *       {@code createMarkerSet(String id, String label, Set icons, boolean persistent)},
 *       {@code getMarkerIcon(String)}</li>
 *   <li>{@code MarkerSet.setMarkerSetLabel(String)}, {@code setHideByDefault(boolean)},
 *       {@code setLabelShow(Boolean)}, {@code getMarkers()}, {@code deleteMarkerSet()},
 *       {@code createMarker(String id, String label, boolean markup, String world,
 *       double x, double y, double z, MarkerIcon icon, boolean persistent)}</li>
 *   <li>{@code Marker.setDescription(String)}, {@code deleteMarker()}</li>
 *   <li>{@code assertPlayerInvisibility(String player, boolean invisible, String plugin)} -
 *       kept apart for each plugin and in memory only, so it is taken back
 *       without touching what anything else asked of Dynmap</li>
 * </ul>
 *
 * <p>The set is not kept by Dynmap - it is not persistent -, so it is gone
 * after a restart of Dynmap, and the plugin puts it there again when Dynmap
 * starts. Dynmap wants to be called on the main thread, which is where this
 * runs.</p>
 */
final class DynmapLink implements MapLink {

    /** The icon of a spot and of a camera, one Dynmap brings along. */
    private static final String ICON = "camera";
    /** The icon of a body, one Dynmap brings along as well. */
    private static final String BODY_ICON = "walk";
    /** What Dynmap shows when it is missing. */
    private static final String FALLBACK_ICON = "default";

    private final Plugin map;
    private final String setId;
    private final String layer;
    private final boolean hidden;
    /** Whether the names stand beside the icons at all times, not only on hovering. */
    private final boolean namesShown;
    /** The marker set filled last time, to see whether it is still there. */
    private Object shownSet;
    /** The pins shown last time. */
    private List<MapPin> last;
    /** What Dynmap knows this plugin by when it is asked to hide a player. */
    private final String owner;
    /** The players this layer took off Dynmap; {@code null} for a layer that hides nobody. */
    private final HiddenPlayers taken;

    /**
     * @param namesShown whether the names stand beside the icons at all
     *                   times; otherwise as Dynmap is set to, by default on
     *                   hovering
     * @param owner      the name of this plugin
     * @param taken      the players this layer takes off Dynmap, or
     *                   {@code null} for a layer that hides nobody
     */
    DynmapLink(Plugin map, String setId, String layer, boolean hidden, boolean namesShown, String owner,
               HiddenPlayers taken) {
        this.map = map;
        this.setId = setId;
        this.layer = layer;
        this.hidden = hidden;
        this.namesShown = namesShown;
        this.owner = owner;
        this.taken = taken;
    }

    @Override
    public String plugin() {
        return map.getName();
    }

    @Override
    public void show(List<MapPin> pins) throws ReflectiveOperationException {
        Object api = markerApi();
        if (api == null) {
            return;
        }
        Object set = Calls.call(api, "getMarkerSet", setId);
        if (pins.equals(last) && set != null && set == shownSet) {
            return;
        }
        if (set == null) {
            set = Calls.call(api, "createMarkerSet", setId, layer, null, Boolean.FALSE);
            if (set == null) {
                return;
            }
        }
        Calls.call(set, "setMarkerSetLabel", layer);
        Calls.call(set, "setHideByDefault", hidden);
        if (namesShown) {
            Calls.call(set, "setLabelShow", Boolean.TRUE);
        }
        Object markers = Calls.call(set, "getMarkers");
        if (markers instanceof Collection<?> old) {
            for (Object marker : new ArrayList<>(old)) {
                Calls.call(marker, "deleteMarker");
            }
        }
        for (MapPin pin : pins) {
            Object icon = icon(api, pin.kind() == MapPin.Kind.BODY ? BODY_ICON : ICON);
            Object marker = Calls.call(set, "createMarker", pin.id(), pin.label(), Boolean.FALSE, pin.world(),
                    pin.x(), pin.y(), pin.z(), icon, Boolean.FALSE);
            if (marker != null) {
                Calls.call(marker, "setDescription", pin.detail());
            }
        }
        shownSet = set;
        last = List.copyOf(pins);
    }

    @Override
    public void hidePlayers(Map<UUID, String> players) throws ReflectiveOperationException {
        if (taken == null || !map.isEnabled()) {
            return;
        }
        for (Map.Entry<UUID, String> player : players.entrySet()) {
            if (!taken.contains(player.getKey())) {
                Calls.call(map, "assertPlayerInvisibility", player.getValue(), Boolean.TRUE, owner);
                taken.add(player.getKey(), player.getValue());
            }
        }
        for (UUID id : taken.ids()) {
            if (!players.containsKey(id)) {
                giveBack(id);
            }
        }
    }

    /** Takes back what this layer asked of Dynmap for a player: whatever else hides the player stays. */
    private void giveBack(UUID id) throws ReflectiveOperationException {
        Calls.call(map, "assertPlayerInvisibility", taken.name(id), Boolean.FALSE, owner);
        taken.remove(id);
    }

    @Override
    public void stop() throws ReflectiveOperationException {
        Object api = markerApi();
        Object set = api == null ? null : Calls.call(api, "getMarkerSet", setId);
        if (set != null) {
            Calls.call(set, "deleteMarkerSet");
        }
        if (taken != null && map.isEnabled()) {
            for (UUID id : taken.ids()) {
                giveBack(id);
            }
        }
        shownSet = null;
        last = null;
    }

    /** The markers of Dynmap, once they are ready, or {@code null}. */
    private Object markerApi() throws ReflectiveOperationException {
        if (!map.isEnabled() || !Boolean.TRUE.equals(Calls.call(map, "markerAPIInitialized"))) {
            return null;
        }
        return Calls.call(map, "getMarkerAPI");
    }

    /** An icon Dynmap brings along, or its default one where it lacks it. */
    private static Object icon(Object api, String name) throws ReflectiveOperationException {
        Object icon = Calls.call(api, "getMarkerIcon", name);
        return icon != null ? icon : Calls.call(api, "getMarkerIcon", FALLBACK_ICON);
    }
}
