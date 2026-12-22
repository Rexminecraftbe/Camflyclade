package de.elia.cameraplugin.webmap;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.log.ConsoleLog;
import de.elia.cameraplugin.display.ChatColorRgb;
import de.elia.cameraplugin.display.NameDisplay;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.CameraPlayers;
import de.elia.cameraplugin.spot.CamSpots;
import de.elia.cameraplugin.spot.Share;
import de.elia.cameraplugin.spot.Spot;
import de.elia.cameraplugin.spot.SpotBans;
import de.elia.cameraplugin.visibility.VisibilityMode;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Camera mode on the web map of the server, {@code web-map}: BlueMap, Dynmap
 * and squaremap, whichever of them is there. Each gets up to two layers of
 * its own - each can be switched off on the page of the map -: one with a
 * pin for every public spot, one with the players in camera mode.
 *
 * <p>A click on the pin of a spot says whose it is, how often it was liked
 * and looked at, what it shows of its own and how to get there in the game -
 * where it is, the pin shows. Only public spots, {@code /cam spot share
 * <spot> all}: what is private, or shared with single players, is for them
 * alone, and the page of a map is often open to anybody on the internet, not
 * only to the players.</p>
 *
 * <p>The pins follow the spots: one that becomes public appears, one that is
 * made private, taken down or deleted is gone, one that moves moves along -
 * the round after the change, see {@link #changed()}. The likes and views on
 * them are brought up to date every {@value #ROUND_SECONDS} seconds.</p>
 *
 * <p>The maps hide a player with the invisibility of camera mode, each by a
 * setting of its own that is on as they come, and the player looks offline
 * there for as long as camera mode runs. {@code web-map.cam-players} puts a
 * pin in their place: where the body stands, or where the camera flies -
 * with the head of the player, which BlueMap has itself and the plugin makes
 * for Dynmap and squaremap from the skin, see {@link PlayerFaces}, in a
 * frame of the colour of their outline while anybody sees one. Not where
 * nobody is to see it: a
 * body with {@code body.visible: false}, a camera only some see or none
 * ({@code appearance.player-visibility} other than {@code true}), nor a
 * player the map hid before camera mode began - invisible, a spectator - or
 * a vanish plugin hides. The map's own point of each of them stays off it
 * for as long as camera mode runs, whatever the map itself is set to, so it
 * is never there twice, and never where the setting says it is not to be,
 * see {@link MapLink#hidePlayers}. The pins follow camera mode every
 * {@value #PLAYER_ROUND_TICKS} ticks, a second; the browser fetches them
 * only as often as the map is set to - Dynmap every two seconds, squaremap
 * every five, BlueMap every ten, and that one cannot be changed. While
 * nobody is in camera mode, the rounds rest, see {@link #playerTick}.</p>
 *
 * <p>A map that starts later than the plugin, or anew, gets everything as
 * soon as it is there. The plugin is not built against any of the maps, see
 * {@link Calls}: a server without them needs nothing of theirs. Should a new
 * version of a map have changed what is called, the console says so once,
 * and that map simply gets no pins of that layer until the plugin is brought
 * up to date - everything else goes on.</p>
 */
public final class CamWebMap implements Listener {

    /** How often the pins of the spots are brought up to date, in seconds: their likes and views. */
    static final long ROUND_SECONDS = 30L;

    /** How often the pins of the players in camera mode are brought up to date, in ticks. */
    static final long PLAYER_ROUND_TICKS = 20L;

    /**
     * How many rounds of the players still run after the last one left
     * camera mode: for a map that missed the one that took the pins off -
     * not ready at that moment, say. After them the rounds rest until camera
     * mode begins again.
     */
    static final int QUIET_ROUNDS = 5;

    /** What the layers of the plugin are called inside each map. */
    private static final String LAYER_ID = "camfly-spots";
    private static final String PLAYER_LAYER_ID = "camfly-players";

    /** The list of the players BlueMap hides for camera mode, see {@link HiddenPlayers}. */
    private static final String TAKEN_FILE = "playerdata/web-map-hidden.txt";

    /** The plugins of the maps, as the server knows them. */
    private static final String BLUEMAP = "BlueMap";
    private static final String DYNMAP = "dynmap";
    private static final String SQUAREMAP = "squaremap";

    /** The metadata vanish plugins put on whom they hide, which the maps read as well. */
    private static final String VANISHED = "vanished";

    private final CameraPlugin plugin;
    private final CamSettings settings;
    private final Messages messages;
    private final ConsoleLog log;
    /** The layers of the spots, one on each map that shows them right now. */
    private final List<MapLink> links = new ArrayList<>();
    /** The layers of the players in camera mode, one on each map that shows them right now. */
    private final List<MapLink> playerLinks = new ArrayList<>();
    /** Whom BlueMap hides for camera mode, kept over a crash; read anew by each start. */
    private HiddenPlayers blueMapTaken;
    /** The faces of the players in camera mode, for Dynmap and squaremap; kept over a reload. */
    private final PlayerFaces faces;
    /** Whether a map that draws the faces of the plugin shows the players: then they are loaded. */
    private boolean facesWanted;
    /**
     * The colour of the frame around the heads of the players in camera
     * mode, as {@code 0xRRGGBB}: that of their outline, while anybody sees
     * one - or {@code null}. Read by each start.
     */
    private Integer frame;
    private BukkitTask rounds;
    private BukkitTask playerRounds;
    /** Whether the plugin is linked up with the maps, between start() and stop(). */
    private boolean running;
    /** Whether a round of the spots is asked for in the next tick already. */
    private boolean queued;
    /** Whether a round of the players is asked for in the next tick already. */
    private boolean playersQueued;
    /** How many rounds of the players in a row found nobody in camera mode, up to {@link #QUIET_ROUNDS}. */
    private int quietRounds;

    public CamWebMap(CameraPlugin plugin, ConsoleLog log) {
        this.plugin = plugin;
        this.settings = plugin.getSettings();
        this.messages = plugin.getMessages();
        this.log = log;
        this.faces = new PlayerFaces(plugin, this::playersChanged, problem -> log.log(Level.WARNING, problem));
    }

    /**
     * At the start and after a reload: links up with every map that is
     * there, and puts on them what {@code web-map} asks for.
     *
     * <p>The layer of the players goes on a map as well while BlueMap still
     * hides anybody for an earlier camera mode, cut short by a crash - with
     * {@code web-map.cam-players: false} as well -: it shows them again, and
     * nothing else.</p>
     */
    public void start() {
        stop();
        blueMapTaken = new HiddenPlayers(plugin.getDataFolder().toPath().resolve(TAKEN_FILE),
                problem -> log.log(Level.WARNING, problem));
        faces.newStart();
        frame = settings.cameraMode().showsOutline() ? ChatColorRgb.of(settings.cameraMode().outlineColor()) : null;
        faces.frame(frame);
        if (!settings.webMap().spots() && !playerLayer()) {
            return;
        }
        running = true;
        quietRounds = 0;
        for (Plugin map : Bukkit.getPluginManager().getPlugins()) {
            if (map.isEnabled()) {
                link(map);
            }
        }
        if (settings.webMap().spots()) {
            rounds = Bukkit.getScheduler().runTaskTimer(plugin, this::round, ROUND_SECONDS * 20L,
                    ROUND_SECONDS * 20L);
        }
        if (settings.webMap().camPlayers() != CamPlayerPins.OFF) {
            playerRounds = Bukkit.getScheduler().runTaskTimer(plugin, this::playerTick, PLAYER_ROUND_TICKS,
                    PLAYER_ROUND_TICKS);
        }
        changed();
        playersChanged();
    }

    /** Whether the maps get the layer of the players: for the pins, or to give back what a crash left hidden. */
    private boolean playerLayer() {
        return settings.webMap().camPlayers() != CamPlayerPins.OFF || !blueMapTaken.isEmpty();
    }

    /**
     * Takes everything of the plugin off every map, at the end and before a
     * reload, and shows the players again it hid there.
     */
    public void stop() {
        running = false;
        facesWanted = false;
        if (rounds != null) {
            rounds.cancel();
            rounds = null;
        }
        if (playerRounds != null) {
            playerRounds.cancel();
            playerRounds = null;
        }
        stopAll(links, "The spots");
        stopAll(playerLinks, "The players in cam mode");
    }

    private void stopAll(List<MapLink> list, String what) {
        for (MapLink link : list) {
            try {
                link.stop();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                log.log(Level.WARNING, what + " could not be taken off " + link.plugin() + ": " + ex);
            }
        }
        list.clear();
    }

    /**
     * Something about the public spots changed - one became public or
     * private, moved, was liked, deleted, taken down -: the maps hear about
     * it in the next tick, once for everything that changes in this one.
     */
    public void changed() {
        if (queued || links.isEmpty() || !plugin.isEnabled()) {
            return;
        }
        queued = true;
        Bukkit.getScheduler().runTask(plugin, () -> {
            queued = false;
            round();
        });
    }

    /**
     * Camera mode began or ended for somebody: the maps hear about it in the
     * next tick, rather than with the next round of the players.
     */
    public void playersChanged() {
        if (playersQueued || playerLinks.isEmpty() || !plugin.isEnabled()) {
            return;
        }
        playersQueued = true;
        Bukkit.getScheduler().runTask(plugin, () -> {
            playersQueued = false;
            playerRound();
        });
    }

    /** A map that starts after the plugin, or anew, is linked up and gets the pins. */
    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        if (running && link(event.getPlugin())) {
            changed();
            playersChanged();
        }
    }

    /** A map that stops is no longer called. */
    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        String name = event.getPlugin().getName();
        links.removeIf(link -> link.plugin().equals(name));
        playerLinks.removeIf(link -> link.plugin().equals(name));
    }

    /**
     * Links up with a plugin if it is one of the maps. Each one that is
     * there gets the layers: a switch for each, which {@code web-map} had,
     * hardly ever had anything to choose, a server has one map.
     *
     * @return whether it is linked up now
     */
    private boolean link(Plugin map) {
        String name = map.getName();
        if (!name.equals(BLUEMAP) && !name.equals(DYNMAP) && !name.equals(SQUAREMAP)) {
            return false;
        }
        for (MapLink link : links) {
            if (link.plugin().equals(name)) {
                return false;
            }
        }
        for (MapLink link : playerLinks) {
            if (link.plugin().equals(name)) {
                return false;
            }
        }
        boolean hidden = settings.webMap().hidden();
        boolean linked = false;
        if (settings.webMap().spots()) {
            String layer = ChatColor.stripColor(messages.getMessage("web-map-layer"));
            MapLink link = switch (name) {
                case BLUEMAP -> new BlueMapLink(plugin, map, LAYER_ID, layer, hidden, this::changed, null, null);
                case DYNMAP -> new DynmapLink(map, LAYER_ID, layer, hidden, false, plugin.getName(), null, null);
                default -> new SquaremapLink(map, LAYER_ID, layer, hidden, null, null);
            };
            if (start(link, "The public spots")) {
                links.add(link);
                log.log(Level.INFO, "The public spots are shown on " + name + ".");
                linked = true;
            }
        }
        if (playerLayer()) {
            String layer = ChatColor.stripColor(messages.getMessage("web-map-players-layer"));
            MapLink link = switch (name) {
                case BLUEMAP -> new BlueMapLink(plugin, map, PLAYER_LAYER_ID, layer, hidden, this::playersChanged,
                        blueMapTaken, frame);
                case DYNMAP -> new DynmapLink(map, PLAYER_LAYER_ID, layer, hidden, true, plugin.getName(),
                        new HiddenPlayers(), faces);
                default -> new SquaremapLink(map, PLAYER_LAYER_ID, layer, hidden, new HiddenPlayers(), faces);
            };
            if (start(link, "The players in cam mode")) {
                playerLinks.add(link);
                // BlueMap has the heads of the players itself.
                facesWanted |= !name.equals(BLUEMAP);
                CamPlayerPins where = settings.webMap().camPlayers();
                if (where != CamPlayerPins.OFF) {
                    log.log(Level.INFO, "The players in cam mode are shown on " + name + ", at their "
                            + (where == CamPlayerPins.BODY ? "body." : "camera."));
                }
                linked = true;
            }
        }
        return linked;
    }

    /** Starts a link, or says why it could not be. */
    private boolean start(MapLink link, String what) {
        try {
            link.start();
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            broken(link, what, ex);
            return false;
        }
    }

    /** Puts the spots as they are now on every map. */
    private void round() {
        if (links.isEmpty()) {
            return;
        }
        List<MapPin> spots = collect();
        for (Iterator<MapLink> it = links.iterator(); it.hasNext(); ) {
            MapLink link = it.next();
            try {
                link.show(spots);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                it.remove();
                broken(link, "The public spots", ex);
            }
        }
    }

    /**
     * The round of the timer, left out while nobody is in camera mode and
     * the last rounds found nobody either: then there is nothing to move and
     * nothing to give back, and the maps are not asked every second whether
     * the layer is still there. The start and the end of camera mode bring a
     * round of their own, see {@link #playersChanged}, as does a map that
     * starts anew.
     */
    private void playerTick() {
        if (quietRounds >= QUIET_ROUNDS && plugin.getCameraPlayers().ids().isEmpty()) {
            return;
        }
        playerRound();
    }

    /**
     * Puts the players in camera mode as they are now on every map, and
     * keeps their own points off it.
     */
    private void playerRound() {
        if (playerLinks.isEmpty()) {
            return;
        }
        Map<UUID, String> camPlayers = new LinkedHashMap<>();
        List<MapPin> pins = collectPlayers(camPlayers);
        quietRounds = camPlayers.isEmpty() ? Math.min(quietRounds + 1, QUIET_ROUNDS) : 0;
        for (Iterator<MapLink> it = playerLinks.iterator(); it.hasNext(); ) {
            MapLink link = it.next();
            try {
                link.hidePlayers(camPlayers);
                link.show(pins);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                it.remove();
                broken(link, "The players in cam mode", ex);
            }
        }
    }

    /** Says once that a map could not be given a layer, and why; it gets none of it from now on. */
    private void broken(MapLink link, String what, Throwable reason) {
        log.log(Level.WARNING, what + " cannot be shown on " + link.plugin()
                + " - its version may not fit this one of CamFly. It gets none until /cam reload: " + reason);
    }

    /**
     * The public spots as the maps show them: none while sharing is off or
     * the admin page keeps everybody from looking at public spots, and only
     * those liked at least {@code web-map.min-likes} times, looked at at
     * least {@code web-map.min-views} times and lying in a world that is
     * there.
     */
    private List<MapPin> collect() {
        CamSpots spots = plugin.getSpots();
        SpotBans.Ban everybody = plugin.getSpotModeration().everybodyBan();
        if (!settings.spots().sharing()
                || everybody != null && everybody.stage(SpotBans.Kind.PUBLIC) == SpotBans.Stage.NO_LOOK) {
            return List.of();
        }
        List<MapPin> list = new ArrayList<>();
        for (Share share : spots.publicSpots()) {
            Spot spot = share.getSpot();
            if (share.likes() < settings.webMap().minLikes()
                    || spots.views(share.getOwner(), spot) < settings.webMap().minViews()
                    || Bukkit.getWorld(spot.world()) == null) {
                continue;
            }
            String label = ChatColor.stripColor(fill(messages.getMessage("web-map-label"), share, spots, false));
            list.add(MapPin.spot("camfly-" + share.getOwner() + "-" + idPart(spot.key()), spot.world(),
                    spot.x(), spot.y(), spot.z(), label, detail(share, spots)));
        }
        return list;
    }

    /**
     * The pins of the players in camera mode, after
     * {@code web-map.cam-players}, and into {@code camPlayers} every player
     * in camera mode the maps are to keep their own point of off them - with
     * or without a pin of the plugin.
     */
    private List<MapPin> collectPlayers(Map<UUID, String> camPlayers) {
        CamPlayerPins where = settings.webMap().camPlayers();
        if (where == CamPlayerPins.OFF) {
            return List.of();
        }
        CameraPlayers cameraPlayers = plugin.getCameraPlayers();
        List<MapPin> list = new ArrayList<>();
        for (UUID id : cameraPlayers.ids()) {
            Player player = Bukkit.getPlayer(id);
            CameraData data = cameraPlayers.get(id);
            if (player == null || data == null) {
                continue;
            }
            camPlayers.put(id, player.getName());
            MapPin pin = pinOf(player, data, where);
            if (pin != null) {
                list.add(pin);
                if (facesWanted) {
                    faces.ask(player);
                }
            }
        }
        List<UUID> pinned = new ArrayList<>();
        for (MapPin pin : list) {
            pinned.add(pin.player());
        }
        faces.keepOnly(pinned);
        return list;
    }

    /**
     * The pin of one player in camera mode, or {@code null} where none is to
     * be: see the head of this class.
     *
     * <p>A camera stands on the middle of its block, a body where it is: the
     * pins change only when the camera has flown into another block, and the
     * maps are not handed something new in every round.</p>
     */
    private MapPin pinOf(Player player, CameraData data, CamPlayerPins where) {
        if (hiddenBefore(data) || vanished(player)) {
            return null;
        }
        Location at;
        MapPin.Kind kind;
        if (where == CamPlayerPins.BODY) {
            LivingEntity body = data.getBody();
            if (!settings.body().visible() || body == null || !body.isValid()) {
                return null;
            }
            at = body.getLocation();
            kind = MapPin.Kind.BODY;
        } else {
            if (settings.cameraMode().visibilityMode() != VisibilityMode.ALL) {
                return null;
            }
            Location camera = player.getLocation();
            at = new Location(camera.getWorld(), camera.getBlockX() + 0.5, camera.getBlockY(),
                    camera.getBlockZ() + 0.5);
            kind = MapPin.Kind.CAMERA;
        }
        if (at.getWorld() == null) {
            return null;
        }
        String name = player.getName();
        String label = strip(messages.getMessage(kind == MapPin.Kind.BODY ? "web-map-player-body"
                : "web-map-player-camera").replace("{player}", name));
        String detail = strip(messages.getMessage("web-map-player-detail").replace("{player}", html(name)));
        return new MapPin("camfly-player-" + player.getUniqueId(), at.getWorld().getName(), at.getX(), at.getY(),
                at.getZ(), label, detail, kind, player.getUniqueId(), nameColor(kind, name));
    }

    /**
     * The colour of the name on the map: the one the name over the body or
     * over the camera has in the game - by default yellow over the body and
     * that of the outline over the camera, or the colour code at the start
     * of its {@code name-format} -, see {@link NameDisplay#colorOf}.
     */
    private Integer nameColor(MapPin.Kind kind, String name) {
        boolean body = kind == MapPin.Kind.BODY;
        String format = messages.getMessage(body ? "armorstand.name-format" : "player.name-format")
                .replace("{player}", name);
        return ChatColorRgb.ofCodes(NameDisplay.colorOf(format,
                body ? settings.body().nameStyle() : settings.cameraMode().nameStyle()));
    }

    /**
     * Whether the maps hid the player before camera mode began, and so are to
     * go on doing it: invisible, or a spectator - as the maps come, they hide
     * both. Read from what camera mode paused and changed at its start.
     */
    private static boolean hiddenBefore(CameraData data) {
        if (data.getOriginalGameMode() == GameMode.SPECTATOR) {
            return true;
        }
        for (PotionEffect effect : data.getPausedEffects()) {
            if (PotionEffectType.INVISIBILITY.equals(effect.getType())) {
                return true;
            }
        }
        return false;
    }

    /** Whether a vanish plugin hides the player: the metadata they put on whom they hide, which the maps read as well. */
    private static boolean vanished(Player player) {
        for (MetadataValue value : player.getMetadata(VANISHED)) {
            if (value.asBoolean()) {
                return true;
            }
        }
        return false;
    }

    /** What a click on a pin shows, as HTML: {@code web-map-detail} with its parts. */
    private String detail(Share share, CamSpots spots) {
        String look = spots.describe(share.getSpot().look());
        String text = fill(messages.getMessage("web-map-detail"), share, spots, true)
                .replace("{look}", look.isEmpty() ? ""
                        : text("web-map-detail-look", share, spots).replace("{look}", html(strip(look))))
                .replace("{jump}", jump(share, spots));
        return strip(text);
    }

    /**
     * How to get there in the game, {@code {jump}}: the command while
     * {@code menu.access} lets the commands through, else the way through the
     * menu.
     */
    private String jump(Share share, CamSpots spots) {
        return text(settings.menu().access().allowsCommands() ? "web-map-jump-command" : "web-map-jump-menu",
                share, spots);
    }

    /** A part of {@code web-map-detail}, filled in. */
    private String text(String key, Share share, CamSpots spots) {
        return fill(messages.getMessage(key), share, spots, true);
    }

    /**
     * Fills in what a text of the map says about a spot. In the HTML of a
     * click the names are written so that no sign in them counts as HTML:
     * the name of a spot may have any sign. {@code {command}} is the jump.
     */
    private String fill(String text, Share share, CamSpots spots, boolean asHtml) {
        Spot spot = share.getSpot();
        String owner = asHtml ? html(share.getOwnerName()) : share.getOwnerName();
        String name = asHtml ? html(spot.name()) : spot.name();
        return text.replace("{spot}", name)
                .replace("{owner}", owner)
                .replace("{likes}", String.valueOf(share.likes()))
                .replace("{views}", String.valueOf(spots.views(share.getOwner(), spot)))
                .replace("{x}", String.valueOf(Location.locToBlock(spot.x())))
                .replace("{y}", String.valueOf(Location.locToBlock(spot.y())))
                .replace("{z}", String.valueOf(Location.locToBlock(spot.z())))
                .replace("{world}", asHtml ? html(spot.world()) : spot.world())
                .replace("{command}", "/cam spot " + (asHtml ? html(share.label()) : share.label()));
    }

    /**
     * The key of a spot as a part of the id of its pin: letters a to z,
     * digits, {@code _} and {@code -} stay, any other sign - a space, an
     * umlaut - is written as {@code .} and its number in hex and {@code .}:
     * squaremap takes no other signs in an id, and no two keys come out the
     * same. A key of a name without such signs stays as it was.
     */
    static String idPart(String key) {
        StringBuilder out = new StringBuilder(key.length());
        key.codePoints().forEach(c -> {
            if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-') {
                out.appendCodePoint(c);
            } else {
                out.append('.').append(Integer.toHexString(c)).append('.');
            }
        });
        return out.toString();
    }

    /** A text of the language file without its colours: a web page has none of those. */
    private static String strip(String text) {
        String stripped = ChatColor.stripColor(text);
        return stripped == null ? "" : stripped;
    }

    /** Writes a text so that no sign in it counts as HTML. */
    static String html(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            switch (c) {
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '&' -> out.append("&amp;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    /**
     * The address of a spot on the web map for the button of
     * {@code /cam spot list}, from {@code web-map.link}, or {@code null}
     * while there is none.
     */
    public String linkTo(Spot spot) {
        String link = settings.webMap().link();
        if (!settings.webMap().spots() || link.isEmpty()) {
            return null;
        }
        return address(link, spot.world(), Location.locToBlock(spot.x()), Location.locToBlock(spot.y()),
                Location.locToBlock(spot.z()));
    }

    /**
     * {@code web-map.link} with its placeholders filled in, or {@code null}
     * when that is no address a client can open: the server refuses to send a
     * button with one, and with it the whole line of the list.
     */
    static String address(String link, String world, int x, int y, int z) {
        String address = link.replace("{world}", URLEncoder.encode(world, StandardCharsets.UTF_8).replace("+", "%20"))
                .replace("{x}", String.valueOf(x))
                .replace("{y}", String.valueOf(y))
                .replace("{z}", String.valueOf(z));
        try {
            String scheme = new URI(address).getScheme();
            return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme) ? address : null;
        } catch (URISyntaxException ex) {
            return null;
        }
    }
}
