package de.elia.cameraplugin.webmap;

import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A layer of the plugin on Dynmap, as a marker set of its own: a marker for
 * each pin, and its text on a click - with the camera icon for a spot and a
 * camera, with the walking man for a body. A player in camera mode has
 * the face of the skin instead where there is one, see {@link PlayerFaces},
 * and the name beside it at all times, as Dynmap shows its own players, in
 * the colour of the name in the game; a spot has its name only on hovering,
 * where there may be many.
 *
 * <p>Checked against {@code us.dynmap:DynmapCoreAPI} and {@code dynmap-api}
 * 3.8; the plugin itself is the {@code DynmapAPI}:</p>
 * <ul>
 *   <li>{@code markerAPIInitialized()}, {@code getMarkerAPI()}</li>
 *   <li>{@code MarkerAPI.getMarkerSet(String)},
 *       {@code createMarkerSet(String id, String label, Set icons, boolean persistent)},
 *       {@code getMarkerIcon(String)}, {@code getMarkerIcons()},
 *       {@code createMarkerIcon(String id, String label, InputStream png)} - Dynmap
 *       keeps such an icon over a restart, and draws it as big as the picture,
 *       32 pixels for a face</li>
 *   <li>{@code MarkerIcon.getMarkerIconID()}, {@code setMarkerIconImage(InputStream)},
 *       {@code deleteIcon()}</li>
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
 * starts. The icons of the faces are kept by Dynmap; each goes once its
 * player leaves the layer, and whatever a crash left of them goes with the
 * first round. Dynmap wants to be called on the main thread, which is where
 * this runs.</p>
 */
final class DynmapLink implements MapLink {

    /** The icon of a spot and of a camera, one Dynmap brings along. */
    private static final String ICON = "camera";
    /** The icon of a body, one Dynmap brings along as well. */
    private static final String BODY_ICON = "walk";
    /** What Dynmap shows when it is missing. */
    private static final String FALLBACK_ICON = "default";
    /** The start of the id of the icon of a face, the id of the player coming after it. */
    private static final String FACE_ICON = "camfly_face_";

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
    /** The faces of the players; {@code null} for a layer without players. */
    private final PlayerFaces faces;
    /** The face the icon of each player shows: the icons of faces this layer put into Dynmap. */
    private final Map<UUID, PlayerFaces.Face> faceIcons = new HashMap<>();
    /** The faces shown last time. */
    private Map<UUID, PlayerFaces.Face> lastFaces = Map.of();
    /** Whether the icons of faces a crash may have left are gone. */
    private boolean swept;

    /**
     * @param namesShown whether the names stand beside the icons at all
     *                   times; otherwise as Dynmap is set to, by default on
     *                   hovering
     * @param owner      the name of this plugin
     * @param taken      the players this layer takes off Dynmap, or
     *                   {@code null} for a layer that hides nobody
     * @param faces      the faces of the players, or {@code null} for a
     *                   layer without players
     */
    DynmapLink(Plugin map, String setId, String layer, boolean hidden, boolean namesShown, String owner,
               HiddenPlayers taken, PlayerFaces faces) {
        this.map = map;
        this.setId = setId;
        this.layer = layer;
        this.hidden = hidden;
        this.namesShown = namesShown;
        this.owner = owner;
        this.taken = taken;
        this.faces = faces;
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
        Map<UUID, PlayerFaces.Face> facesNow = faces == null ? Map.of() : faces.of(pins);
        if (pins.equals(last) && set != null && set == shownSet && facesNow.equals(lastFaces)) {
            return;
        }
        if (faces != null && !swept) {
            removeFaceIcons(api, Set.of());
            swept = true;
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
            PlayerFaces.Face face = pin.player() == null ? null : facesNow.get(pin.player());
            Object icon = face == null ? null : faceIcon(api, pin.player(), face, pin.label());
            if (icon == null) {
                icon = icon(api, pin.kind() == MapPin.Kind.BODY ? BODY_ICON : ICON);
            }
            // A name with a colour of its own goes to Dynmap as HTML, plain
            // text otherwise - Dynmap writes it white on dark.
            boolean coloured = pin.color() != null;
            String label = coloured ? "<span style=\"color:" + BlueMapLink.hex(pin.color()) + "\">"
                    + CamWebMap.html(pin.label()) + "</span>" : pin.label();
            Object marker = Calls.call(set, "createMarker", pin.id(), label, coloured, pin.world(),
                    pin.x(), pin.y(), pin.z(), icon, Boolean.FALSE);
            if (marker != null) {
                Calls.call(marker, "setDescription", pin.detail());
            }
        }
        if (faces != null) {
            removeFaceIcons(api, facesNow.keySet());
        }
        shownSet = set;
        last = List.copyOf(pins);
        lastFaces = facesNow;
    }

    /**
     * The icon of a player's face, put into Dynmap or brought up to date
     * there, or {@code null} where Dynmap takes none.
     */
    private Object faceIcon(Object api, UUID player, PlayerFaces.Face face, String label)
            throws ReflectiveOperationException {
        String id = faceIconId(player);
        Object icon = Calls.call(api, "getMarkerIcon", id);
        if (icon == null) {
            icon = Calls.call(api, "createMarkerIcon", id, label, face.png());
        } else if (faceIcons.get(player) != face) {
            Calls.call(icon, "setMarkerIconImage", face.png());
        }
        if (icon != null) {
            faceIcons.put(player, face);
        }
        return icon;
    }

    /** The id of the icon of a player's face: Dynmap takes letters, digits, {@code .} and {@code _} only. */
    private static String faceIconId(UUID player) {
        return FACE_ICON + player.toString().replace("-", "");
    }

    /** Takes the icons of faces out of Dynmap, all but those of these players. */
    private void removeFaceIcons(Object api, Set<UUID> keep) throws ReflectiveOperationException {
        Set<String> kept = new HashSet<>();
        for (UUID player : keep) {
            kept.add(faceIconId(player));
        }
        Object icons = Calls.call(api, "getMarkerIcons");
        if (icons instanceof Collection<?> all) {
            for (Object icon : new ArrayList<>(all)) {
                Object id = Calls.call(icon, "getMarkerIconID");
                if (id instanceof String text && text.startsWith(FACE_ICON) && !kept.contains(text)) {
                    Calls.call(icon, "deleteIcon");
                }
            }
        }
        faceIcons.keySet().retainAll(keep);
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
        if (api != null && faces != null) {
            removeFaceIcons(api, Set.of());
        }
        if (taken != null && map.isEnabled()) {
            for (UUID id : taken.ids()) {
                giveBack(id);
            }
        }
        shownSet = null;
        last = null;
        faceIcons.clear();
        lastFaces = Map.of();
        swept = false;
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
