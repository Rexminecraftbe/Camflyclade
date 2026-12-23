package de.elia.cameraplugin.webmap;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A layer of the plugin on BlueMap, as a marker set of its own on every map
 * of a world: a point of interest for each spot, with its text on a click. A
 * pin of camera mode looks like the points BlueMap draws its own players
 * with: the head of the player, and the name above it at all times, in the
 * colour of the name in the game - with a frame in the colour of the
 * outline of camera mode, see {@link #playerHtml}.
 *
 * <p>Checked against {@code de.bluecolored:bluemap-api} 2.8.2:</p>
 * <ul>
 *   <li>{@code BlueMapAPI.onEnable(Consumer)}, {@code unregisterListener(Consumer)},
 *       {@code getInstance()} - BlueMap is ready only some time after its plugin
 *       starts, and starts anew with {@code /bluemap reload}, which forgets every
 *       marker set a plugin put there. The hook asks for the pins again each
 *       time.</li>
 *   <li>{@code BlueMapAPI.getWorld(Object)} with the world of the server,
 *       {@code BlueMapWorld.getMaps()}, {@code BlueMapMap.getMarkerSets()}</li>
 *   <li>{@code new MarkerSet(String label, boolean toggleable, boolean defaultHidden)},
 *       {@code MarkerSet.getMarkers()}</li>
 *   <li>{@code POIMarker.builder()}, and on the builder {@code label(String)},
 *       {@code position(double, double, double)}, {@code detail(String)},
 *       {@code build()}</li>
 *   <li>{@code HtmlMarker.builder()}, and on the builder {@code label(String)},
 *       {@code position(double, double, double)}, {@code html(String)},
 *       {@code anchor(int, int)}, {@code build()}</li>
 *   <li>{@code BlueMapMap.getAssetStorage()}, {@code AssetStorage.assetExists(String)},
 *       {@code getAssetUrl(String)} - the head of a player is the asset
 *       {@code playerheads/<uuid>.png} of each map, 48 pixels square, which
 *       BlueMap writes when the player joins</li>
 *   <li>{@code BlueMapAPI.getWebApp()}, {@code WebApp.getPlayerVisibility(UUID)},
 *       {@code setPlayerVisibility(UUID, boolean)} - BlueMap keeps whom it
 *       hides in its own file, over a restart, see {@link HiddenPlayers}</li>
 * </ul>
 *
 * <p>A new marker set takes the place of the old one in one go, so the web
 * page never catches the set half filled. BlueMap reads it from threads of
 * its own; the maps of its interface are made for that.</p>
 */
final class BlueMapLink implements MapLink {

    private static final String API = "de.bluecolored.bluemap.api.BlueMapAPI";
    private static final String MARKER_SET = "de.bluecolored.bluemap.api.markers.MarkerSet";
    private static final String POI_MARKER = "de.bluecolored.bluemap.api.markers.POIMarker";
    private static final String HTML_MARKER = "de.bluecolored.bluemap.api.markers.HtmlMarker";
    /** How BlueMap names the head of a player among the assets of a map, the id coming after it. */
    private static final String HEAD = "playerheads/";
    /** The head BlueMap shows for a player it has none of, part of its web page. */
    static final String NO_HEAD = "assets/steve.png";
    /** How big BlueMap draws the head of a player close up, in pixels; the middle of it stands on the spot. */
    private static final int HEAD_SIZE = 32;
    /**
     * How wide the see-through edge around the face is in a head of BlueMap,
     * in pixels as drawn: 4 of its 48, what the second layer of the skin
     * reaches over the face - {@code steve.png} has it as well. At 32 pixels
     * a little under 3, rounded to whole pixels, as browsers place an outline
     * on whole pixels.
     */
    private static final int EDGE = Math.round(HEAD_SIZE * 4 / 48f);

    private final Plugin map;
    private final String setId;
    private final String layer;
    private final boolean hidden;
    /** The hook BlueMap calls each time it is ready, see {@link #start()}. */
    private final Consumer<Object> onEnable;
    /** The marker set put on each map last time, by the id of the map, to see whether it is still there. */
    private final Map<String, Object> shown = new HashMap<>();
    /** The pins shown last time. */
    private List<MapPin> last;
    /** The players taken off BlueMap; {@code null} for a layer that hides nobody. */
    private final HiddenPlayers taken;
    /** The colour of the frame around the heads as {@code 0xRRGGBB}, or {@code null} for none. */
    private final Integer frame;
    /**
     * The icon of each player's head on each map, by the id of the map and
     * the player, found once while the player is on the layer: whether
     * there is a head is asked of the storage of BlueMap, which may be a
     * database. Empty for no head.
     */
    private final Map<String, String> heads = new HashMap<>();

    /**
     * @param owner  this plugin, which the hook hands its work to
     * @param map    the plugin of BlueMap
     * @param again  asks this plugin to show the pins again, on the main thread
     * @param taken  the players this layer took off BlueMap, or {@code null}
     *               for a layer that hides nobody
     * @param frame  the colour of the frame around the heads of the players
     *               as {@code 0xRRGGBB}, or {@code null} for none
     */
    BlueMapLink(Plugin owner, Plugin map, String setId, String layer, boolean hidden, Runnable again,
                HiddenPlayers taken, Integer frame) {
        this.map = map;
        this.setId = setId;
        this.layer = layer;
        this.hidden = hidden;
        this.taken = taken;
        this.frame = frame;
        // BlueMap calls it on a thread of its own: the pins are read on the
        // main thread.
        this.onEnable = api -> {
            if (owner.isEnabled()) {
                Bukkit.getScheduler().runTask(owner, again);
            }
        };
    }

    @Override
    public String plugin() {
        return map.getName();
    }

    private Class<?> api() throws ClassNotFoundException {
        return Calls.load(map.getClass().getClassLoader(), API);
    }

    @Override
    public void start() throws ReflectiveOperationException {
        // Called at once when BlueMap is ready already, otherwise once it is.
        Calls.callStatic(api(), "onEnable", onEnable);
    }

    @Override
    public void show(List<MapPin> pins) throws ReflectiveOperationException {
        Object api = instance();
        if (api == null) {
            // Not ready yet: the hook of start() comes once it is.
            return;
        }
        if (pins.equals(last) && stillThere(api)) {
            return;
        }
        ClassLoader loader = map.getClass().getClassLoader();
        Class<?> markerSetType = Calls.load(loader, MARKER_SET);
        Class<?> poiType = Calls.load(loader, POI_MARKER);
        Class<?> htmlType = Calls.load(loader, HTML_MARKER);
        Map<String, Object> now = new HashMap<>();
        Map<String, String> headsNow = new HashMap<>();
        for (World world : Bukkit.getWorlds()) {
            List<MapPin> here = new ArrayList<>();
            for (MapPin pin : pins) {
                if (pin.world().equals(world.getName())) {
                    here.add(pin);
                }
            }
            for (Object blueMap : mapsOf(api, world)) {
                Map<String, Object> sets = markerSets(blueMap);
                if (here.isEmpty()) {
                    sets.remove(setId);
                    continue;
                }
                String mapId = (String) Calls.call(blueMap, "getId");
                Object set = Calls.create(markerSetType, layer, Boolean.TRUE, hidden);
                Map<String, Object> markers = markersOf(set);
                for (MapPin pin : here) {
                    Object builder;
                    if (pin.player() == null) {
                        builder = Calls.callStatic(poiType, "builder");
                        Calls.call(builder, "detail", pin.detail());
                    } else {
                        String key = mapId + "/" + pin.player();
                        String head = heads.containsKey(key) ? heads.get(key) : head(blueMap, pin.player());
                        headsNow.put(key, head);
                        builder = Calls.callStatic(htmlType, "builder");
                        Calls.call(builder, "html", playerHtml(head, pin.label(), frame, pin.color()));
                        Calls.call(builder, "anchor", HEAD_SIZE / 2, HEAD_SIZE / 2);
                    }
                    Calls.call(builder, "label", pin.label());
                    Calls.call(builder, "position", pin.x(), pin.y(), pin.z());
                    markers.put(pin.id(), Calls.call(builder, "build"));
                }
                sets.put(setId, set);
                now.put(mapId, set);
            }
        }
        shown.clear();
        shown.putAll(now);
        heads.clear();
        heads.putAll(headsNow);
        last = List.copyOf(pins);
    }

    /**
     * A pin of camera mode as BlueMap draws its own players close up (the
     * class {@code bm-marker-player} in its {@code markers.scss}): the head
     * 32 pixels square, and above it the name, white in a dark box - always
     * there, where the text of a point of interest only comes on hovering.
     * The look is written into the pin and not borrowed from the classes of
     * BlueMap, which a new version of it may rename. Unlike its own players,
     * the pin keeps its size and name when the map is zoomed out. A frame
     * goes around the face, as thick as the one of the faces for the other
     * maps, see {@link PlayerFaces#framed}: on the see-through edge BlueMap
     * leaves around the face in its heads, right against the face, see
     * {@link #EDGE} - outside the head it would stand off the face by that
     * edge. What of the second layer of the skin reaches out beyond the frame
     * is cut off.
     *
     * @param head  where the head is, or empty for the one BlueMap shows
     *              without one
     * @param name  the text above the head, plain
     * @param frame the colour of the frame as {@code 0xRRGGBB}, or
     *              {@code null} for none
     * @param color the colour of the name as {@code 0xRRGGBB}, as in the
     *              game, or {@code null} for the white of BlueMap's own
     */
    static String playerHtml(String head, String name, Integer frame, Integer color) {
        String size = HEAD_SIZE + "px";
        String outline = frame == null ? ""
                : ";outline:" + PlayerFaces.FRAME + "px solid " + hex(frame) + ";outline-offset:-" + EDGE + "px"
                + ";clip-path:inset(" + (EDGE - PlayerFaces.FRAME) + "px)";
        return "<div style=\"position:relative;width:" + size + ";height:" + size
                + ";filter:drop-shadow(1px 1px 3px #0008)\">"
                + "<img src=\"" + CamWebMap.html(head.isEmpty() ? NO_HEAD : head) + "\" alt=\"\" draggable=\"false\""
                + " style=\"display:block;width:" + size + ";height:" + size + ";image-rendering:pixelated" + outline
                + "\">"
                + "<div style=\"position:absolute;top:-0.5em;left:50%;transform:translate(-50%,-100%);"
                + "padding:0.25em;background-color:#0008;color:" + (color == null ? "#fff" : hex(color))
                + ";white-space:nowrap\">"
                + CamWebMap.html(name) + "</div></div>";
    }

    /** A colour for CSS, {@code #rrggbb}. */
    static String hex(int rgb) {
        return String.format("#%06x", rgb & 0xFFFFFF);
    }

    /**
     * The address of a player's head on one map, or empty where BlueMap has
     * none - it downloads the skin when the player joins, which an offline
     * server, say, does not let it.
     */
    private static String head(Object blueMap, UUID player) throws ReflectiveOperationException {
        Object storage = Calls.call(blueMap, "getAssetStorage");
        if (storage == null) {
            return "";
        }
        String name = HEAD + player + ".png";
        try {
            if (!Boolean.TRUE.equals(Calls.call(storage, "assetExists", name))) {
                return "";
            }
        } catch (InvocationTargetException storageFailed) {
            // The storage could not say - a database that does not answer.
            return "";
        }
        Object address = Calls.call(storage, "getAssetUrl", name);
        return address instanceof String text ? text : "";
    }

    @Override
    public void hidePlayers(Map<UUID, String> players) throws ReflectiveOperationException {
        Object api = taken == null ? null : instance();
        Object webApp = api == null ? null : Calls.call(api, "getWebApp");
        if (webApp == null) {
            // Not ready yet, or no web app on this server: the hook of start()
            // comes once BlueMap is.
            return;
        }
        for (Map.Entry<UUID, String> player : players.entrySet()) {
            UUID id = player.getKey();
            boolean visible = Boolean.TRUE.equals(Calls.call(webApp, "getPlayerVisibility", id));
            if (taken.contains(id)) {
                // Taken already - and still off, unless BlueMap lost its file.
                if (visible) {
                    Calls.call(webApp, "setPlayerVisibility", id, Boolean.FALSE);
                }
            } else if (visible) {
                // Into the list first: a crash right after finds it there.
                taken.add(id, player.getValue());
                Calls.call(webApp, "setPlayerVisibility", id, Boolean.FALSE);
            }
        }
        for (UUID id : taken.ids()) {
            if (!players.containsKey(id)) {
                giveBack(webApp, id);
            }
        }
    }

    /** Shows a player again whom this layer took off BlueMap, and only then crosses the player off the list. */
    private void giveBack(Object webApp, UUID id) throws ReflectiveOperationException {
        Calls.call(webApp, "setPlayerVisibility", id, Boolean.TRUE);
        taken.remove(id);
    }

    /**
     * Whether the marker sets put there last time are all still on their maps,
     * not after a reload of BlueMap - and whether every map of a world with
     * pins has one, not when it is new.
     */
    private boolean stillThere(Object api) throws ReflectiveOperationException {
        for (World world : Bukkit.getWorlds()) {
            boolean pinned = MapPin.anyIn(last, world.getName());
            for (Object blueMap : mapsOf(api, world)) {
                Object ours = shown.get((String) Calls.call(blueMap, "getId"));
                if (ours == null ? pinned : markerSets(blueMap).get(setId) != ours) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public void stop() throws ReflectiveOperationException {
        Calls.callStatic(api(), "unregisterListener", onEnable);
        Object api = instance();
        if (api != null) {
            for (World world : Bukkit.getWorlds()) {
                for (Object blueMap : mapsOf(api, world)) {
                    markerSets(blueMap).remove(setId);
                }
            }
            Object webApp = taken == null ? null : Calls.call(api, "getWebApp");
            if (webApp != null) {
                for (UUID id : taken.ids()) {
                    giveBack(webApp, id);
                }
            }
        }
        shown.clear();
        heads.clear();
        last = null;
    }

    /** BlueMap while it is ready, or {@code null}. */
    private Object instance() throws ReflectiveOperationException {
        Object instance = Calls.callStatic(api(), "getInstance");
        return instance instanceof Optional<?> optional ? optional.orElse(null) : null;
    }

    /** The maps BlueMap renders of a world of the server; none for a world it leaves out. */
    private static List<Object> mapsOf(Object api, World world) throws ReflectiveOperationException {
        Object found = Calls.call(api, "getWorld", world);
        if (!(found instanceof Optional<?> optional) || optional.isEmpty()) {
            return List.of();
        }
        Object maps = Calls.call(optional.get(), "getMaps");
        return maps instanceof Iterable<?> iterable ? copy(iterable) : List.of();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> markerSets(Object blueMap) throws ReflectiveOperationException {
        return (Map<String, Object>) Calls.call(blueMap, "getMarkerSets");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> markersOf(Object set) throws ReflectiveOperationException {
        return (Map<String, Object>) Calls.call(set, "getMarkers");
    }

    private static List<Object> copy(Iterable<?> items) {
        List<Object> list = new ArrayList<>();
        for (Object item : items) {
            list.add(item);
        }
        return list;
    }
}
