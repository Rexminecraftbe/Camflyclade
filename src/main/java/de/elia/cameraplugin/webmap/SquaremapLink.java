package de.elia.cameraplugin.webmap;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A layer of the plugin on squaremap, in every world it renders: an icon
 * for each pin, with its name on hovering and its text on a click. A spot,
 * a camera and a body each have an icon of their own, a round pin in a
 * colour of its own; a player in camera mode has the face of the skin
 * instead where there is one, see {@link PlayerFaces}.
 *
 * <p>Checked against {@code xyz.jpenilla:squaremap-api} 1.4.3:</p>
 * <ul>
 *   <li>{@code SquaremapProvider.get()}, {@code Squaremap.getWorldIfEnabled(WorldIdentifier)},
 *       {@code Squaremap.iconRegistry()}, {@code BukkitAdapter.worldIdentifier(World)}</li>
 *   <li>{@code MapWorld.layerRegistry()}, and on a registry {@code register(Key, T)},
 *       {@code unregister(Key)}, {@code hasEntry(Key)}, {@code get(Key)}</li>
 *   <li>{@code Key.of(String)} - letters, digits, {@code .}, {@code _} and
 *       {@code -} only -, {@code Point.of(double, double)}</li>
 *   <li>{@code SimpleLayerProvider.builder(String)}, and on the builder
 *       {@code showControls(boolean)}, {@code defaultHidden(boolean)}, {@code build()};
 *       {@code SimpleLayerProvider.addMarker(Key, Marker)}</li>
 *   <li>{@code Marker.icon(Point, Key, int)}, {@code Marker.markerOptions(MarkerOptions)},
 *       {@code MarkerOptions.builder()}, {@code hoverTooltip(String)},
 *       {@code clickTooltip(String)}, {@code build()}</li>
 *   <li>{@code Squaremap.playerManager()}, {@code PlayerManager.hidden(UUID)},
 *       {@code hide(UUID, boolean persistent)}, {@code show(UUID, boolean persistent)} -
 *       not persistent, so squaremap forgets it at a restart, as the plugin
 *       does</li>
 * </ul>
 *
 * <p>The layer is handed to squaremap ready made, and squaremap reads it
 * from threads of its own. {@code /squaremap reload} forgets it; the next
 * round of the plugin finds it gone and puts it there again.</p>
 *
 * <p>A layer whose last pin is gone stays, empty, in a world it had pins
 * in: the page of squaremap brings up to date only the layers it still
 * finds, and one that is gone it takes off only when it is loaded anew -
 * until then the last pins would stay on it.</p>
 */
final class SquaremapLink implements MapLink {

    private static final String PROVIDER = "xyz.jpenilla.squaremap.api.SquaremapProvider";
    private static final String ADAPTER = "xyz.jpenilla.squaremap.api.BukkitAdapter";
    private static final String KEY = "xyz.jpenilla.squaremap.api.Key";
    private static final String POINT = "xyz.jpenilla.squaremap.api.Point";
    private static final String LAYER = "xyz.jpenilla.squaremap.api.SimpleLayerProvider";
    private static final String MARKER = "xyz.jpenilla.squaremap.api.marker.Marker";
    private static final String OPTIONS = "xyz.jpenilla.squaremap.api.marker.MarkerOptions";

    /** How big an icon is on the map, in pixels. */
    private static final int ICON_SIZE = 16;

    /** The colour of the pin of each kind: a spot blue, a camera red like the light of one that records, a body yellow like its name. */
    private static final Map<MapPin.Kind, Color> COLORS = Map.of(
            MapPin.Kind.SPOT, new Color(0x3F, 0xB7, 0xD9),
            MapPin.Kind.CAMERA, new Color(0xE0, 0x4A, 0x3A),
            MapPin.Kind.BODY, new Color(0xF2, 0xC7, 0x44));

    private final Plugin map;
    private final String layerKey;
    /** The start of the key of each icon of the layer, the kind coming after it. */
    private final String iconBase;
    private final String layer;
    private final boolean hidden;
    /** The layer put into each world last time, by the name of the world, to see whether it is still there. */
    private final Map<String, Object> shown = new HashMap<>();
    /** The worlds the layer had pins in since the start: there it stays once they are gone, see the head of the class. */
    private final Set<String> used = new HashSet<>();
    /** The pins shown last time. */
    private List<MapPin> last;
    /** The players this layer took off squaremap; {@code null} for a layer that hides nobody. */
    private final HiddenPlayers taken;
    /** The faces of the players; {@code null} for a layer without players. */
    private final PlayerFaces faces;
    /** The face each player's icon shows: the icons of faces this layer handed squaremap. */
    private final Map<UUID, PlayerFaces.Face> faceIcons = new HashMap<>();
    /** The faces shown last time. */
    private Map<UUID, PlayerFaces.Face> lastFaces = Map.of();

    /**
     * @param taken the players this layer takes off squaremap, or {@code null}
     *              for a layer that hides nobody
     * @param faces the faces of the players, or {@code null} for a layer
     *              without players
     */
    SquaremapLink(Plugin map, String id, String layer, boolean hidden, HiddenPlayers taken, PlayerFaces faces) {
        this.map = map;
        // squaremap takes no ":" in a key.
        String base = id.replace(':', '_');
        this.layerKey = base;
        this.iconBase = base + "_";
        this.layer = layer;
        this.hidden = hidden;
        this.taken = taken;
        this.faces = faces;
    }

    /** The key of the icon of a kind of pin, e.g. {@code camfly-spots_spot}. */
    private String iconKey(MapPin.Kind kind) {
        return iconBase + kind.name().toLowerCase(Locale.ROOT);
    }

    /** The key of the icon of a player's face, e.g. {@code camfly-players_face_<id without dashes>}. */
    private String faceKey(UUID player) {
        return iconBase + "face_" + player.toString().replace("-", "");
    }

    @Override
    public String plugin() {
        return map.getName();
    }

    private Class<?> type(String name) throws ClassNotFoundException {
        return Calls.load(map.getClass().getClassLoader(), name);
    }

    private Object key(String key) throws ReflectiveOperationException {
        return Calls.callStatic(type(KEY), "of", key);
    }

    @Override
    public void show(List<MapPin> pins) throws ReflectiveOperationException {
        if (!map.isEnabled()) {
            return;
        }
        Object squaremap = Calls.callStatic(type(PROVIDER), "get");
        Map<UUID, PlayerFaces.Face> facesNow = faces == null ? Map.of() : faces.of(pins);
        if (pins.equals(last) && facesNow.equals(lastFaces) && stillThere(squaremap)) {
            return;
        }
        Object registry = Calls.call(squaremap, "iconRegistry");
        Map<String, String> icons = new HashMap<>();
        for (MapPin pin : pins) {
            PlayerFaces.Face face = pin.player() == null ? null : facesNow.get(pin.player());
            if (face != null) {
                registerFace(registry, pin.player(), face);
                icons.put(pin.id(), faceKey(pin.player()));
            } else {
                registerIcon(registry, iconKey(pin.kind()), COLORS.get(pin.kind()));
                icons.put(pin.id(), iconKey(pin.kind()));
            }
        }
        removeFaces(registry, facesNow.keySet());
        Object layerId = key(layerKey);
        Map<String, Object> now = new HashMap<>();
        for (World world : Bukkit.getWorlds()) {
            Object layers = layerRegistry(squaremap, world);
            if (layers == null) {
                continue;
            }
            List<MapPin> here = new ArrayList<>();
            for (MapPin pin : pins) {
                if (pin.world().equals(world.getName())) {
                    here.add(pin);
                }
            }
            if (Boolean.TRUE.equals(Calls.call(layers, "hasEntry", layerId))) {
                Calls.call(layers, "unregister", layerId);
            }
            if (here.isEmpty() && !used.contains(world.getName())) {
                continue;
            }
            if (!here.isEmpty()) {
                used.add(world.getName());
            }
            Object builder = Calls.callStatic(type(LAYER), "builder", layer);
            Calls.call(builder, "showControls", Boolean.TRUE);
            Calls.call(builder, "defaultHidden", hidden);
            Object provider = Calls.call(builder, "build");
            for (MapPin pin : here) {
                Object point = Calls.callStatic(type(POINT), "of", pin.x(), pin.z());
                Object marker = Calls.callStatic(type(MARKER), "icon", point, key(icons.get(pin.id())), ICON_SIZE);
                Object options = Calls.callStatic(type(OPTIONS), "builder");
                Calls.call(options, "hoverTooltip", escape(pin.label()));
                Calls.call(options, "clickTooltip", pin.detail());
                Calls.call(marker, "markerOptions", Calls.call(options, "build"));
                Calls.call(provider, "addMarker", key(pin.id().replace(':', '_')), marker);
            }
            Calls.call(layers, "register", layerId, provider);
            now.put(world.getName(), provider);
        }
        shown.clear();
        shown.putAll(now);
        last = List.copyOf(pins);
        lastFaces = facesNow;
    }

    /** Hands squaremap the face of a player, or the new one when the skin changed. */
    private void registerFace(Object icons, UUID player, PlayerFaces.Face face) throws ReflectiveOperationException {
        Object id = key(faceKey(player));
        boolean there = Boolean.TRUE.equals(Calls.call(icons, "hasEntry", id));
        if (there && faceIcons.get(player) == face) {
            return;
        }
        if (there) {
            Calls.call(icons, "unregister", id);
        }
        Calls.call(icons, "register", id, face.image());
        faceIcons.put(player, face);
    }

    /** Takes the faces of all players but these out of squaremap. */
    private void removeFaces(Object icons, Set<UUID> keep) throws ReflectiveOperationException {
        for (UUID player : List.copyOf(faceIcons.keySet())) {
            if (keep.contains(player)) {
                continue;
            }
            Object id = key(faceKey(player));
            if (Boolean.TRUE.equals(Calls.call(icons, "hasEntry", id))) {
                Calls.call(icons, "unregister", id);
            }
            faceIcons.remove(player);
        }
    }

    @Override
    public void hidePlayers(Map<UUID, String> players) throws ReflectiveOperationException {
        if (taken == null || !map.isEnabled()) {
            return;
        }
        Object manager = Calls.call(Calls.callStatic(type(PROVIDER), "get"), "playerManager");
        if (manager == null) {
            return;
        }
        for (Map.Entry<UUID, String> player : players.entrySet()) {
            UUID id = player.getKey();
            // Asked each time: squaremap forgets it at a restart. Whom it hid
            // for a reason of its own stays its business.
            if (!Boolean.TRUE.equals(Calls.call(manager, "hidden", id))) {
                taken.add(id, player.getValue());
                Calls.call(manager, "hide", id, Boolean.FALSE);
            }
        }
        for (UUID id : taken.ids()) {
            if (!players.containsKey(id)) {
                Calls.call(manager, "show", id, Boolean.FALSE);
                taken.remove(id);
            }
        }
    }

    /**
     * Whether the layers put there last time are all still in their worlds,
     * not after a reload of squaremap - and whether every world with pins has
     * one, not when squaremap shows it only since.
     */
    private boolean stillThere(Object squaremap) throws ReflectiveOperationException {
        Object layerId = key(layerKey);
        for (World world : Bukkit.getWorlds()) {
            Object ours = shown.get(world.getName());
            if (ours == null && !MapPin.anyIn(last, world.getName())) {
                continue;
            }
            Object registry = layerRegistry(squaremap, world);
            if (ours == null ? registry != null
                    : registry == null || !Boolean.TRUE.equals(Calls.call(registry, "hasEntry", layerId))
                    || Calls.call(registry, "get", layerId) != ours) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void stop() throws ReflectiveOperationException {
        if (map.isEnabled()) {
            Object squaremap = Calls.callStatic(type(PROVIDER), "get");
            Object layerId = key(layerKey);
            for (World world : Bukkit.getWorlds()) {
                Object registry = layerRegistry(squaremap, world);
                if (registry != null && Boolean.TRUE.equals(Calls.call(registry, "hasEntry", layerId))) {
                    Calls.call(registry, "unregister", layerId);
                }
            }
            Object registry = Calls.call(squaremap, "iconRegistry");
            for (MapPin.Kind kind : MapPin.Kind.values()) {
                Object id = key(iconKey(kind));
                if (Boolean.TRUE.equals(Calls.call(registry, "hasEntry", id))) {
                    Calls.call(registry, "unregister", id);
                }
            }
            removeFaces(registry, Set.of());
            Object manager = taken == null ? null : Calls.call(squaremap, "playerManager");
            if (manager != null) {
                for (UUID id : taken.ids()) {
                    Calls.call(manager, "show", id, Boolean.FALSE);
                    taken.remove(id);
                }
            }
        }
        shown.clear();
        used.clear();
        last = null;
        faceIcons.clear();
        lastFaces = Map.of();
    }

    /** The layers of a world squaremap renders, or {@code null} for one it leaves out. */
    private Object layerRegistry(Object squaremap, World world) throws ReflectiveOperationException {
        Object identifier = Calls.callStatic(type(ADAPTER), "worldIdentifier", world);
        Object found = Calls.call(squaremap, "getWorldIfEnabled", identifier);
        if (!(found instanceof Optional<?> optional) || optional.isEmpty()) {
            return null;
        }
        return Calls.call(optional.get(), "layerRegistry");
    }

    /** Hands squaremap an icon of the plugin, once: a round pin in this colour. */
    private void registerIcon(Object icons, String name, Color color) throws ReflectiveOperationException {
        Object id = key(name);
        if (!Boolean.TRUE.equals(Calls.call(icons, "hasEntry", id))) {
            Calls.call(icons, "register", id, pin(color));
        }
    }

    /**
     * A round pin, drawn here rather than shipped as a file: a filled circle
     * with a dark rim and a light dot like the lens of a camera.
     */
    static BufferedImage pin(Color color) {
        BufferedImage image = new BufferedImage(ICON_SIZE, ICON_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(color);
            graphics.fillOval(1, 1, ICON_SIZE - 2, ICON_SIZE - 2);
            graphics.setColor(new Color(0x20, 0x20, 0x20));
            graphics.setStroke(new BasicStroke(1.5f));
            graphics.drawOval(1, 1, ICON_SIZE - 3, ICON_SIZE - 3);
            graphics.setColor(Color.WHITE);
            graphics.fillOval(ICON_SIZE / 2 - 3, ICON_SIZE / 2 - 3, 6, 6);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    /** The name on hovering is shown as HTML as well. */
    private static String escape(String text) {
        return CamWebMap.html(text);
    }
}
