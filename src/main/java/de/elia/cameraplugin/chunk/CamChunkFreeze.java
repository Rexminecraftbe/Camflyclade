package de.elia.cameraplugin.chunk;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.camfly2.PluginPart;
import de.elia.cameraplugin.log.ConsoleLog;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * No new chunks in camera mode, {@code camera-mode.chunk-loading: start}: the
 * camera sees the world only as far as it was loaded when camera mode
 * started - the way the world of a dead player in hardcore used to stop at
 * what was loaded at the moment of death. Beyond it there is nothing but sky, and the
 * camera flies into it.
 *
 * <p>The server goes on loading the world around the camera as always; it is
 * only not sent on. A filter in the connection of the camera player holds
 * back every chunk outside the area of the start, every order to throw a
 * chunk away, and every move of the middle of the chunks the client keeps,
 * see {@link FrozenView} and {@link ChunkHook}. The client draws nothing,
 * mobs and players included, where it has no chunk, so nothing more needs
 * hiding. Flying works there as anywhere else.</p>
 *
 * <p>A jump of camera mode's own - to a spot of {@code /cam spot}, where
 * {@code /cam resume} goes on, after the guide of {@code /cam follow}, and the
 * way back to the body - moves the area to where the camera lands; at the
 * body that is the area of the start again. In another world the area is
 * wherever the camera comes out, once that world has been sent, behind a
 * portal as well. A teleport by anybody else in the same world, which camera
 * mode lets go on, moves nothing.</p>
 *
 * <p>Whatever the filter held back, the server takes the client to have. So
 * after a jump the chunks of the new area that the client lacks are sent
 * again, and when camera mode ends all of them, and whatever the client kept
 * beyond the server's view is thrown out of it, see {@link #finish}. Until
 * then the filter stays in the line and keeps count. The server sends a chunk
 * again to everybody who sees it; that is why it is done a few at a time.</p>
 *
 * <p>Only on Paper, where the internals go by the names this looks for, and
 * not for players of Bedrock, whose chunks Geyser hands on by rules of its
 * own. When the internals are not there - an update renamed one, say -, the
 * console says so and the camera loads the world as without this setting.
 * Nothing else of the plugin depends on it.</p>
 */
public final class CamChunkFreeze implements PluginPart {

    /**
     * Ticks after a jump, a trip into another world and the end of camera
     * mode until the server has sent what it sends for the new spot: what
     * the client then still lacks is sent again.
     */
    private static final long SETTLE_TICKS = 3L;

    /** How many chunks are sent again in one tick, for everybody together. */
    private static final int RESENDS_PER_TICK = 32;

    /** Paper's per-player distance the world is sent within, and the chunks it takes a client to have. */
    private static final String SEND_DISTANCE = "getSendViewDistance";
    private static final String SENT_CHUNKS = "getSentChunkKeys";

    private final CameraPlugin plugin;
    private final ConsoleLog log;

    /** The internals, or {@code null} while the setting is off or they are not there. */
    private ChunkHook hook;
    /** Paper's {@code Player#getSendViewDistance()}, or {@code null} on Spigot. */
    private Method sendDistance;
    /** Paper's {@code Player#getSentChunkKeys()}, or {@code null} on Spigot. */
    private Method sentChunks;
    /** Whether a connection that could not be reached has been reported since the last load, which is said once. */
    private boolean unreachableSaid;
    /** Whether {@link #noteDistanceBeyond} has spoken since the last load. */
    private boolean distanceNoted;

    /** The frozen cameras, by their players. */
    private final Map<UUID, Frozen> frozen = new HashMap<>();
    /** Cameras whose mode ended, until the last chunks they lack are sent again, see {@link #finish}. */
    private final Map<UUID, Frozen> ending = new HashMap<>();
    /** The chunks to send again, by player, the nearest first. */
    private final LinkedHashMap<UUID, List<Resend>> resends = new LinkedHashMap<>();
    private BukkitTask ticker;
    /** Ticks counted by {@link #tick()}. */
    private long now;

    /** One frozen camera. */
    private static final class Frozen {
        final FrozenView view;
        final ChunkHook hook;
        final ChunkHook.Hooked hooked;
        /** The area before a jump under way, to go back to when the teleport fails. */
        ChunkArea before;
        /** When the chunks the client lacks are looked for next, or 0. */
        long settleAt;
        /** When camera mode has ended: when the middle is sent, and when the filter comes out. */
        long centerAt;
        long finishAt;

        Frozen(FrozenView view, ChunkHook hook, ChunkHook.Hooked hooked) {
            this.view = view;
            this.hook = hook;
            this.hooked = hooked;
        }
    }

    /** A chunk to send again. */
    private record Resend(UUID world, int x, int z) {
    }

    public CamChunkFreeze(CameraPlugin plugin, ConsoleLog log) {
        this.plugin = plugin;
        this.log = log;
    }

    /**
     * At the start and after a reload: looks the internals up, when the
     * setting wants them. Where they are not there, the console says so once
     * and cameras load the world as they always did.
     */
    @Override
    public void load() {
        hook = null;
        unreachableSaid = false;
        distanceNoted = false;
        sendDistance = paperMethod(SEND_DISTANCE);
        sentChunks = paperMethod(SENT_CHUNKS);
        if (!plugin.getSettings().cameraMode().freezesChunks()) {
            return;
        }
        try {
            hook = ChunkHook.load();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            log.log(Level.WARNING, "camera-mode.chunk-loading: start does not work on this server"
                    + (isPaper() ? "" : " - it needs Paper") + ", cameras load the world as usual. Everything"
                    + " else of CamFly works as before. What is missing: " + ex);
        }
    }

    /**
     * A border of {@code max-distance} further out than the world reaches
     * around the start: the camera may fly where it only finds sky. Allowed,
     * but maybe not meant, so the console says it once, at the first camera
     * that could.
     */
    private void noteDistanceBeyond(ChunkArea area) {
        double distance = plugin.getSettings().cameraMode().maxDistance();
        int reach = (area.radius() + 1) * 16;
        if (distanceNoted || !plugin.getSettings().cameraMode().limitsDistance() || distance <= reach) {
            return;
        }
        distanceNoted = true;
        log.log(Level.INFO, "camera-mode.chunk-loading: start - cameras may fly " + (long) distance
                + " blocks from their body (max-distance), but the world they are sent only reaches about " + reach
                + " blocks around where they start. Beyond that there is only sky. This is only said once.");
    }

    @Override
    public void start() {
        if (ticker == null) {
            ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        }
    }

    /**
     * Camera mode ended for everybody before this: what is still counting
     * is settled right away, the server will not tick for it any more.
     */
    @Override
    public void onDisable() {
        for (Map.Entry<UUID, Frozen> entry : new ArrayList<>(frozen.entrySet())) {
            ending.put(entry.getKey(), entry.getValue());
            entry.getValue().view.track();
        }
        frozen.clear();
        for (Map.Entry<UUID, Frozen> entry : ending.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            Frozen camera = entry.getValue();
            if (player != null && player.isOnline()) {
                centerOn(player, camera);
                finish(player, camera);
            } else {
                camera.hook.uninstall(camera.hooked);
            }
        }
        ending.clear();
        for (Map.Entry<UUID, List<Resend>> entry : resends.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            for (Resend resend : entry.getValue()) {
                resend(player, resend);
            }
        }
        resends.clear();
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
    }

    // ------------------------------------------------------------ start and end

    /**
     * Freezes the world of a camera that has just started, where it stands:
     * the client keeps what it has and gets nothing new from outside.
     */
    public void startFor(Player player) {
        guarded(() -> start(player));
    }

    private void start(Player player) {
        UUID id = player.getUniqueId();
        ChunkHook internals = hook;
        if (internals == null || frozen.containsKey(id) || plugin.getBedrock().isBedrock(player)) {
            return;
        }
        ChunkArea area = areaAround(player, player.getLocation());
        noteDistanceBeyond(area);
        Frozen camera = ending.remove(id);
        if (camera != null && camera.hook == internals) {
            // Started again before the last flight was settled: the filter
            // is still in the line and knows what the client has.
            camera = new Frozen(camera.view, camera.hook, camera.hooked);
            freeze(camera, area);
            frozen.put(id, camera);
            return;
        }
        if (camera != null) {
            camera.hook.uninstall(camera.hooked);
        }
        Collection<Long> has = sentKeys(player);
        FrozenView view = new FrozenView(area, has != null ? has : chunksOf(area));
        try {
            frozen.put(id, new Frozen(view, internals, internals.install(player, view)));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            if (!unreachableSaid) {
                unreachableSaid = true;
                log.log(Level.WARNING, "camera-mode.chunk-loading: the connection of " + player.getName()
                        + " could not be reached, the camera loads the world as usual. This is only said once: "
                        + ex);
            }
        }
    }

    /**
     * Camera mode ends: from now on everything comes through again. The
     * filter stays a few ticks longer to see what the server sends for where
     * the player stands now, see {@link #finish}.
     */
    public void stopFor(Player player) {
        guarded(() -> stop(player));
    }

    private void stop(Player player) {
        Frozen camera = frozen.remove(player.getUniqueId());
        if (camera == null) {
            return;
        }
        camera.view.track();
        if (plugin.isShuttingDown() || !plugin.isEnabled()) {
            centerOn(player, camera);
            finish(player, camera);
            return;
        }
        camera.centerAt = now + 1;
        camera.finishAt = now + 1 + SETTLE_TICKS;
        ending.put(player.getUniqueId(), camera);
    }

    // ------------------------------------------------------------ jumps

    /**
     * Before camera mode's own teleport: the area goes where the camera
     * lands - before the teleport, so that what the server sends there comes
     * through. Into another world it goes by itself: the client is sent that
     * world anew, and the area is frozen where the camera came out, see
     * {@link #settle}.
     */
    public void beforeJump(Player player, Location target) {
        guarded(() -> moveBefore(player, target));
    }

    private void moveBefore(Player player, Location target) {
        Frozen camera = frozen.get(player.getUniqueId());
        World world = target.getWorld();
        if (camera == null || world == null || !world.equals(player.getWorld())) {
            return;
        }
        ChunkArea next = areaAround(player, target);
        if (!next.equals(camera.view.area())) {
            camera.before = camera.view.area();
            freeze(camera, next);
        }
    }

    /**
     * After camera mode's own teleport: once it went through, what the
     * client lacks of the new area is looked for a moment later; when it was
     * turned down, the area goes back.
     */
    public void afterJump(Player player, boolean moved) {
        guarded(() -> moveAfter(player, moved));
    }

    private void moveAfter(Player player, boolean moved) {
        Frozen camera = frozen.get(player.getUniqueId());
        if (camera == null) {
            return;
        }
        ChunkArea before = camera.before;
        camera.before = null;
        if (!moved) {
            if (before != null && camera.view.mode() == FrozenView.Mode.FROZEN) {
                freeze(camera, before);
            }
            return;
        }
        if (before != null) {
            camera.settleAt = now + SETTLE_TICKS;
        }
    }

    // ------------------------------------------------------------ every tick

    private void tick() {
        guarded(this::tickOnce);
    }

    /** Does the work, and gives up instead of letting an error out into camera mode or the server's tick. */
    private void guarded(Runnable work) {
        try {
            work.run();
        } catch (RuntimeException | LinkageError ex) {
            giveUp(ex);
        }
    }

    /**
     * Something nobody counted on went wrong in here: the setting
     * is switched off until the next reload, at once and for everybody, so
     * that it does not fail again every tick. The filters come out of the
     * lines; whatever a client lacks comes again as it moves.
     */
    private void giveUp(Throwable error) {
        hook = null;
        log.log(Level.WARNING, "camera-mode.chunk-loading: start ran into an error and is switched off until the"
                + " next reload, cameras load the world as usual. Everything else of CamFly works as before: "
                + error);
        List<Frozen> all = new ArrayList<>(frozen.values());
        all.addAll(ending.values());
        frozen.clear();
        ending.clear();
        resends.clear();
        for (Frozen camera : all) {
            camera.hook.uninstall(camera.hooked);
        }
    }

    private void tickOnce() {
        now++;
        reportFilterErrors();
        for (Map.Entry<UUID, Frozen> entry : frozen.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            Frozen camera = entry.getValue();
            if (player == null) {
                continue;
            }
            if (camera.view.mode() == FrozenView.Mode.SETTLING) {
                settle(player, camera);
            }
            if (camera.settleAt != 0L && now >= camera.settleAt) {
                camera.settleAt = 0L;
                queueMissing(player, camera.view.missing(orEmpty(sentKeys(player)), camera.view.area()));
            }
        }
        for (Iterator<Map.Entry<UUID, Frozen>> it = ending.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Frozen> entry = it.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            Frozen camera = entry.getValue();
            if (player == null || !player.isOnline()) {
                camera.hook.uninstall(camera.hooked);
                it.remove();
                continue;
            }
            if (now == camera.centerAt) {
                centerOn(player, camera);
            }
            if (now >= camera.finishAt) {
                it.remove();
                finish(player, camera);
            }
        }
        sendSomeAgain();
    }

    /**
     * The client is in another world, and that world has been coming
     * through for a tick: the area is frozen where the camera is now.
     */
    private void settle(Player player, Frozen camera) {
        freeze(camera, areaAround(player, player.getLocation()));
        camera.settleAt = now + SETTLE_TICKS;
    }

    /**
     * The end of camera mode, a few ticks on: the chunks the server takes
     * the client to have and it lacks are sent again, the ones it kept and the
     * server knows nothing of are thrown out of it, and the filter comes out
     * of the line.
     */
    private void finish(Player player, Frozen camera) {
        Collection<Long> sent = sentKeys(player);
        if (sent != null) {
            queueMissing(player, camera.view.missing(sent, null));
            if (camera.hook.canForget()) {
                for (long key : camera.view.extra(sent)) {
                    if (camera.hook.forget(camera.hooked, ChunkArea.keyX(key), ChunkArea.keyZ(key))) {
                        camera.view.forgot(key);
                    }
                }
            }
        }
        camera.hook.uninstall(camera.hooked);
    }

    /**
     * The area moves: the filter lets only it through from now on, and the
     * client is told its new middle, so that it keeps what lies around it.
     */
    private static void freeze(Frozen camera, ChunkArea area) {
        camera.view.freezeAt(area);
        camera.hook.sendCenter(camera.hooked, area.centerX(), area.centerZ());
    }

    /**
     * Tells the client that the middle of its chunks is where the player
     * stands - after camera mode, where the server has it too. A middle the
     * server did not move, because the camera ended where it is now, would
     * otherwise stay where the area was.
     */
    private static void centerOn(Player player, Frozen camera) {
        Location at = player.getLocation();
        camera.hook.sendCenter(camera.hooked, at.getBlockX() >> 4, at.getBlockZ() >> 4);
    }

    // ------------------------------------------------------------ sending again

    /** Puts the chunks in the queue for the player, in place of what was waiting there before. */
    private void queueMissing(Player player, List<Long> keys) {
        resends.remove(player.getUniqueId());
        if (keys.isEmpty()) {
            return;
        }
        UUID world = player.getWorld().getUID();
        List<Resend> queue = new ArrayList<>(keys.size());
        for (long key : keys) {
            queue.add(new Resend(world, ChunkArea.keyX(key), ChunkArea.keyZ(key)));
        }
        resends.put(player.getUniqueId(), queue);
    }

    /** Sends some of the chunks waiting to be sent again, a few of each player in turn. */
    private void sendSomeAgain() {
        int left = RESENDS_PER_TICK;
        Set<UUID> done = new HashSet<>();
        while (left > 0 && !resends.isEmpty()) {
            boolean any = false;
            for (Iterator<Map.Entry<UUID, List<Resend>>> it = resends.entrySet().iterator(); it.hasNext() && left > 0; ) {
                Map.Entry<UUID, List<Resend>> entry = it.next();
                List<Resend> queue = entry.getValue();
                Player player = Bukkit.getPlayer(entry.getKey());
                if (player == null || queue.isEmpty()) {
                    it.remove();
                    continue;
                }
                resend(player, queue.remove(0));
                left--;
                any = true;
                if (queue.isEmpty()) {
                    it.remove();
                    done.add(entry.getKey());
                }
            }
            if (!any) {
                break;
            }
        }
        for (UUID id : done) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && plugin.isInCameraMode(player)) {
                // Sent again, a chunk comes with the real blocks: the wall
                // in it is built anew.
                plugin.getBorderWall().chunksResent(player);
            }
        }
    }

    /**
     * Sends a chunk again. The server has no way to send it to one player
     * alone through its API: everybody who sees it gets it again.
     */
    @SuppressWarnings("deprecation")
    private void resend(Player player, Resend resend) {
        World world = Bukkit.getWorld(resend.world());
        if (player == null || world == null || !world.equals(player.getWorld())) {
            return;
        }
        world.refreshChunk(resend.x(), resend.z());
        if (plugin.isInCameraMode(player)) {
            // It comes with its ores as they are.
            plugin.getOreHider().chunkResent(player, world, resend.x(), resend.z());
        }
    }

    // ------------------------------------------------------------ what the server says

    /**
     * The area the server sends around a spot to this player: as far as
     * Paper sends the world to the player, or else the view distance of the
     * world, as far as the player's client wants it.
     */
    private ChunkArea areaAround(Player player, Location at) {
        int radius = 0;
        if (sendDistance != null) {
            try {
                radius = (int) sendDistance.invoke(player);
            } catch (ReflectiveOperationException | RuntimeException ex) {
                radius = 0;
            }
        }
        if (radius <= 0) {
            radius = at.getWorld().getViewDistance();
            int client = player.getClientViewDistance();
            if (client > 0) {
                radius = Math.min(radius, client);
            }
        }
        return ChunkArea.around(at.getWorld().getUID(), at.getBlockX() >> 4, at.getBlockZ() >> 4, radius);
    }

    /** The chunks the server takes the client to have, or {@code null} where it does not say. */
    @SuppressWarnings("unchecked")
    private Collection<Long> sentKeys(Player player) {
        if (sentChunks == null) {
            return null;
        }
        try {
            return new ArrayList<>((Collection<Long>) sentChunks.invoke(player));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }

    private static Collection<Long> orEmpty(Collection<Long> keys) {
        return keys != null ? keys : List.of();
    }

    /** Every chunk of the area: what the client is taken to have where the server does not say. */
    private static List<Long> chunksOf(ChunkArea area) {
        List<Long> keys = new ArrayList<>();
        int reach = area.radius() + 1;
        for (int x = area.centerX() - reach; x <= area.centerX() + reach; x++) {
            for (int z = area.centerZ() - reach; z <= area.centerZ() + reach; z++) {
                if (area.contains(x, z)) {
                    keys.add(ChunkArea.key(x, z));
                }
            }
        }
        return keys;
    }

    /**
     * A packet the filter could not read went out as it was: the internals
     * have changed under the plugin while it ran. Said once, and every camera
     * loads the world as usual from then on.
     */
    private void reportFilterErrors() {
        ChunkHook internals = hook;
        Throwable error = internals == null ? null : internals.takeError();
        if (error == null) {
            return;
        }
        hook = null;
        log.log(Level.WARNING, "camera-mode.chunk-loading: start could not read a packet of this server and is"
                + " switched off until the next reload, cameras load the world as usual: " + error);
        for (Map.Entry<UUID, Frozen> entry : new ArrayList<>(frozen.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                stop(player);
            }
        }
    }

    private static Method paperMethod(String name) {
        try {
            return Player.class.getMethod(name);
        } catch (NoSuchMethodException ex) {
            return null;
        }
    }

    private static boolean isPaper() {
        try {
            Class.forName("io.papermc.paper.ServerBuildInfo");
            return true;
        } catch (ClassNotFoundException ex) {
            return false;
        }
    }
}
