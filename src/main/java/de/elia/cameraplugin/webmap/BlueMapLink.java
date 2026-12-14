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
 * of a world: a point of interest for each pin, with its text on a click. A
 * pin of camera mode shows the head of its player, the picture BlueMap
 * draws its own player points with, where it has one.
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
 *       {@code icon(String, int, int)}, {@code build()}</li>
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
    /** How BlueMap names the head of a player among the assets of a map, the id coming after it. */
    private static final String HEAD = "playerheads/";
    /** Half the size of a head: the middle of it stands on the spot. */
    private static final int HEAD_ANCHOR = 24;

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
     */
    BlueMapLink(Plugin owner, Plugin map, String setId, String layer, boolean hidden, Runnable again,
                HiddenPlayers taken) {
        this.map = map;
        this.setId = setId;
        this.layer = layer;
        this.hidden = hidden;
        this.taken = taken;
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
                    Object builder = Calls.callStatic(poiType, "builder");
                    Calls.call(builder, "label", pin.label());
                    Calls.call(builder, "position", pin.x(), pin.y(), pin.z());
                    Calls.call(builder, "detail", pin.detail());
                    if (pin.player() != null) {
                        String key = mapId + "/" + pin.player();
                        String head = heads.containsKey(key) ? heads.get(key) : head(blueMap, pin.player());
                        headsNow.put(key, head);
                        if (!head.isEmpty()) {
                            Calls.call(builder, "icon", head, HEAD_ANCHOR, HEAD_ANCHOR);
                        }
                    }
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
     * The address of a player's head on one map, or empty where BlueMap has
     * none - it downloads the skin when the player joins, which an offline
     * server, say, does not let it. Without a head the pin shows the icon
     * BlueMap gives a point of interest.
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

    /** Whether the marker sets put there last time are all still on their maps: not after a reload of BlueMap. */
    private boolean stillThere(Object api) throws ReflectiveOperationException {
        for (World world : Bukkit.getWorlds()) {
            for (Object blueMap : mapsOf(api, world)) {
                Object ours = shown.get((String) Calls.call(blueMap, "getId"));
                if (ours != null && markerSets(blueMap).get(setId) != ours) {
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
