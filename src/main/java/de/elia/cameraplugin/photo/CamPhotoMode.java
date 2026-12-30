package de.elia.cameraplugin.photo;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.camfly2.PluginPart;
import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.preferences.CamPreferences;
import de.elia.cameraplugin.scout.CamScoutGuard;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.CameraPlayers;
import de.elia.cameraplugin.visibility.CamVisibility;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Photo mode, {@code /cam photo}: for a picture or a video of his build, the
 * camera player no longer sees what stands in the way of it - the other
 * players, with the names, particles and outlines of those in camera mode, and
 * the bodies of camera mode, his own among them, with their names and hearts,
 * the mobs and animals, and the items and experience orbs lying about. What
 * belongs to a build - armour stands, mannequins, item frames, paintings,
 * minecarts, boats - stays in the picture.
 *
 * <p>Which of the four it hides, each player picks for himself, see
 * {@link PhotoKind}: {@code /cam photo players}, {@code bodies},
 * {@code mobs} and {@code items}, or the page of photo mode in
 * {@code /cam menu}, switch one on and off - before camera mode as well as
 * in it, where it is hidden or shown again at once. What he picked is kept
 * like his night vision, see {@link CamPreferences}; who picked nothing has
 * all four hidden.</p>
 *
 * <p>Only he stops seeing them. Everybody else sees everything as before, and
 * nothing changes in the world. It runs until he types the command again or
 * camera mode ends; that it runs is not written anywhere.</p>
 *
 * <p>The server hides a player from another one only as a whole, so the
 * hidden players are gone from his tab list as well while it runs.</p>
 *
 * <p>Hidden is what he could see when it started, and whatever turns up later
 * - a player joining, a new body, a mob spawning, an item dropped, the mobs
 * of a chunk that loads - as soon as it does. Mobs and items only in the
 * world he is in, and in the next one as soon as he gets there. What another
 * plugin, a vanish plugin say, hid from him already is none of photo mode's:
 * it is left alone, and stays hidden when photo mode ends.</p>
 *
 * <p>A mob somebody rides whom he is to see - a player on a horse, while
 * he does not hide the players - stays: the server moves a rider only with
 * what he sits on, without it he would hang in the air for him. Once the
 * rider gets off, the next look round hides it.</p>
 */
public final class CamPhotoMode implements Listener, PluginPart {

    /** How often photo mode looks for anything new to hide, in ticks. */
    private static final long INTERVAL = 10L;

    private final CameraPlugin plugin;
    private final CamSettings settings;
    private final Messages messages;
    private final CameraPlayers cameraPlayers;
    /** What photo mode hides from each player it runs for, by his id. */
    private final Map<UUID, Hidden> active = new HashMap<>();
    /** Looks for anything new while photo mode runs for anybody, otherwise {@code null}. */
    private BukkitRunnable task;

    /** What photo mode has hidden from one player, to be shown to him again. */
    private static final class Hidden {
        /** What it hides for him, as he picked it; changed with his choice while it runs. */
        final Set<PhotoKind> kinds = EnumSet.noneOf(PhotoKind.class);
        final Set<UUID> players = new HashSet<>();
        /** The bodies, with the mannequins in them and their names and hearts. */
        final Map<UUID, Entity> entities = new HashMap<>();
        /** The mobs, items and experience orbs. */
        final Map<UUID, Entity> mobsAndItems = new HashMap<>();
    }

    public CamPhotoMode(CameraPlugin plugin) {
        this.plugin = plugin;
        this.settings = plugin.getSettings();
        this.messages = plugin.getMessages();
        this.cameraPlayers = plugin.getCameraPlayers();
    }

    /** Whether {@code /cam photo} is there at all, {@code photo-mode.enabled}. */
    public boolean isEnabled() {
        return settings.photo().enabled();
    }

    private CamPreferences preferences() {
        return plugin.getPreferences();
    }

    /** What photo mode hides for him, as he picked it - everything while he picked nothing. */
    public Set<PhotoKind> kindsOf(Player player) {
        return preferences().photoHides(player);
    }

    /** The names of what photo mode hides for him, for a message or the menu; the text of nothing for nothing. */
    public String kindNames(Player player) {
        Set<PhotoKind> kinds = kindsOf(player);
        if (kinds.isEmpty()) {
            return messages.getMessage("photo-kind-none");
        }
        List<String> names = new ArrayList<>();
        for (PhotoKind kind : PhotoKind.values()) {
            if (kinds.contains(kind)) {
                names.add(kindName(kind));
            }
        }
        return String.join(messages.getMessage("photo-separator"), names);
    }

    /** The name of one thing photo mode can hide, {@code photo-kind-...} of the language file. */
    public String kindName(PhotoKind kind) {
        return messages.getMessage("photo-kind-" + kind.word());
    }

    /**
     * {@code /cam photo}: switches photo mode on, or off again;
     * {@code /cam photo players|bodies|mobs|items} switches one of the
     * things it hides on or off, see {@link #toggle}.
     */
    public void command(Player player, String[] args) {
        if (!isThere(player)) {
            return;
        }
        if (args.length > 0) {
            PhotoKind kind = args.length == 1 ? PhotoKind.byWord(args[0]) : null;
            if (kind == null) {
                messages.sendConfiguredMessage(player, "photo-usage");
                return;
            }
            toggle(player, kind);
            return;
        }
        if (!plugin.isInCameraMode(player)) {
            messages.sendConfiguredMessage(player, "not-in-cam");
            return;
        }
        if (active.containsKey(player.getUniqueId())) {
            stopFor(player);
            messages.sendConfiguredMessage(player, "photo-ended");
            return;
        }
        Set<PhotoKind> kinds = kindsOf(player);
        // Photo mode that hides nothing would only look as if it did not work.
        // Where to pick: with the command, or while only the menu goes, there.
        if (kinds.isEmpty()) {
            messages.sendConfiguredMessage(player, settings.menu().access().allowsCommands() ? "photo-nothing"
                    : "photo-nothing-menu");
            return;
        }
        Hidden hidden = new Hidden();
        hidden.kinds.addAll(kinds);
        active.put(player.getUniqueId(), hidden);
        hideFrom(player, hidden);
        if (task == null) {
            task = new BukkitRunnable() {
                @Override
                public void run() {
                    refresh();
                }
            };
            task.runTaskTimer(plugin, INTERVAL, INTERVAL);
        }
        messages.sendConfiguredMessage(player, "photo-started", "{hidden}", kindNames(player));
    }

    /**
     * Whether there is a photo mode; if not, he is told. Asked again by its
     * page in the menu: a window of Bedrock that is open stays so when a
     * {@code /cam reload} switches it off.
     */
    private boolean isThere(Player player) {
        if (!isEnabled()) {
            messages.sendConfiguredMessage(player, "photo-off");
            return false;
        }
        return true;
    }

    /**
     * Switches one of the things photo mode hides for him on or off, and
     * keeps that. While photo mode runs for him, it is hidden or shown again
     * at once.
     */
    public void toggle(Player player, PhotoKind kind) {
        if (!isThere(player)) {
            return;
        }
        Set<PhotoKind> kinds = EnumSet.noneOf(PhotoKind.class);
        kinds.addAll(kindsOf(player));
        boolean hide = kinds.add(kind);
        if (!hide) {
            kinds.remove(kind);
        }
        preferences().setPhotoHides(player, kinds);
        Hidden hidden = active.get(player.getUniqueId());
        if (hidden != null) {
            hidden.kinds.clear();
            hidden.kinds.addAll(kinds);
            if (hide) {
                hideFrom(player, hidden);
            } else {
                showAgain(player, hidden, kind);
            }
        }
        String key = hide ? "photo-hidden" : "photo-shown";
        messages.sendConfiguredMessage(player, preferences().keepsForGood() ? key : key + "-memory",
                "{kind}", kindName(kind));
    }

    /**
     * Shows him again what photo mode hid of a kind he no longer has hidden,
     * while it goes on running for the rest. Players and bodies are left to
     * camera mode once more, anti-scouting first, as when it ends.
     */
    private void showAgain(Player viewer, Hidden hidden, PhotoKind kind) {
        switch (kind) {
            case PLAYERS -> {
                for (UUID id : hidden.players) {
                    Player other = Bukkit.getPlayer(id);
                    if (other != null) {
                        viewer.showPlayer(plugin, other);
                    }
                }
                hidden.players.clear();
            }
            case BODIES -> {
                for (Entity part : hidden.entities.values()) {
                    viewer.showEntity(plugin, part);
                }
                hidden.entities.clear();
            }
            case MOBS, ITEMS -> hidden.mobsAndItems.values().removeIf(entity -> {
                if (entity.isValid() && ofHiddenKind(hidden, entity)) {
                    return false;
                }
                viewer.showEntity(plugin, entity);
                return true;
            });
        }
        if (kind == PhotoKind.PLAYERS || kind == PhotoKind.BODIES) {
            plugin.getScoutGuard().refresh(viewer);
            plugin.getVisibility().updateVisibilityForAll();
        }
    }

    /** Whether photo mode runs for this player. */
    public boolean isActive(Player player) {
        return active.containsKey(player.getUniqueId());
    }

    /**
     * Whether photo mode keeps the players away from this viewer, so that
     * nothing else is to show them to him while it runs, see
     * {@link de.elia.cameraplugin.visibility.CamVisibility}.
     */
    public boolean hidesPlayersFrom(Player viewer) {
        return hiding(viewer, PhotoKind.PLAYERS);
    }

    /**
     * Whether photo mode keeps the bodies away from this viewer, so that
     * anti-scouting leaves them to it while it runs, see
     * {@link de.elia.cameraplugin.scout.CamScoutGuard}.
     */
    public boolean hidesBodiesFrom(Player viewer) {
        return hiding(viewer, PhotoKind.BODIES);
    }

    /** Whether photo mode runs for this viewer and hides this kind from him. */
    private boolean hiding(Player viewer, PhotoKind kind) {
        Hidden hidden = active.get(viewer.getUniqueId());
        return hidden != null && hidden.kinds.contains(kind);
    }

    /** Whether it was photo mode that hid this player from this viewer. */
    public boolean hides(Player viewer, Player other) {
        Hidden hidden = active.get(viewer.getUniqueId());
        return hidden != null && hidden.players.contains(other.getUniqueId());
    }

    /**
     * Whether the viewer would see this player but for photo mode. For
     * whatever asks about it on behalf of camera mode: who nudges the body,
     * who comes close to it. Photo mode only takes the player out of the
     * picture, not out of the game. One a vanish plugin hides by now stays
     * unseen, and so does one too far away for anti-scouting - which neither
     * hides nor shows anybody who went or came as long as photo mode runs.
     */
    public boolean sees(Player viewer, Player other) {
        CamScoutGuard scout = plugin.getScoutGuard();
        return viewer.canSee(other) || !CamVisibility.vanished(other) && !scout.outOfSight(viewer, other)
                && (hides(viewer, other) || hidesPlayersFrom(viewer) && scout.hides(viewer, other));
    }

    /** Hides the body of a camera player who has just started from everybody photo mode runs for. */
    public void hideNewBody(CameraData data) {
        for (Map.Entry<UUID, Hidden> entry : active.entrySet()) {
            Player viewer = Bukkit.getPlayer(entry.getKey());
            if (viewer != null && entry.getValue().kinds.contains(PhotoKind.BODIES)) {
                hideBody(viewer, entry.getValue(), data);
            }
        }
    }

    /** Hides everything there is to hide from one player that he still sees. */
    private void hideFrom(Player viewer, Hidden hidden) {
        if (hidden.kinds.contains(PhotoKind.PLAYERS)) {
            for (Player other : Bukkit.getOnlinePlayers()) {
                hidePlayer(viewer, hidden, other);
            }
        }
        if (hidden.kinds.contains(PhotoKind.BODIES)) {
            for (UUID id : cameraPlayers.ids()) {
                CameraData data = cameraPlayers.get(id);
                if (data != null) {
                    hideBody(viewer, hidden, data);
                }
            }
        }
        // After the players: whether he still sees a rider decides over his mount.
        if (hidesMobsOrItems(hidden)) {
            for (Entity entity : viewer.getWorld().getEntities()) {
                hideMobOrItem(viewer, hidden, entity);
            }
        }
    }

    private void hidePlayer(Player viewer, Hidden hidden, Player other) {
        if (!other.equals(viewer) && viewer.canSee(other)) {
            viewer.hidePlayer(plugin, other);
            hidden.players.add(other.getUniqueId());
        }
    }

    /** The body, the mannequin in it and the name and hearts over it. */
    private void hideBody(Player viewer, Hidden hidden, CameraData data) {
        List<Entity> parts = new ArrayList<>(List.of(data.getBody()));
        if (data.getHitbox() != null) {
            parts.add(data.getHitbox());
        }
        if (data.getNameDisplay() != null) {
            parts.add(data.getNameDisplay());
        }
        if (data.getHeartsFront() != null) {
            parts.add(data.getHeartsFront());
        }
        for (Entity part : parts) {
            if (part.isValid() && viewer.canSee(part)) {
                viewer.hideEntity(plugin, part);
                hidden.entities.put(part.getUniqueId(), part);
            }
        }
    }

    /** Whether photo mode hides mobs or items from him at all. */
    private static boolean hidesMobsOrItems(Hidden hidden) {
        return hidden.kinds.contains(PhotoKind.MOBS) || hidden.kinds.contains(PhotoKind.ITEMS);
    }

    /** Whether this is something photo mode can hide as a mob or an item, from anybody. */
    private static boolean mobOrItem(Entity entity) {
        return entity instanceof Mob || entity instanceof Item || entity instanceof ExperienceOrb;
    }

    /**
     * Whether photo mode takes this out of the picture for him for what it
     * is: a mob or animal, or an item lying about or an experience orb. The
     * bodies are armour stands and mannequins, neither of them a mob.
     */
    private static boolean ofHiddenKind(Hidden hidden, Entity entity) {
        if (entity instanceof Mob) {
            return hidden.kinds.contains(PhotoKind.MOBS);
        }
        return (entity instanceof Item || entity instanceof ExperienceOrb) && hidden.kinds.contains(PhotoKind.ITEMS);
    }

    /**
     * Whether something of a hidden kind carries somebody the viewer is to
     * see, on it or on what rides it: then it stays in the picture.
     */
    private boolean carriesSeen(Player viewer, Hidden hidden, Entity entity) {
        for (Entity passenger : entity.getPassengers()) {
            if (ofHiddenKind(hidden, passenger) ? carriesSeen(viewer, hidden, passenger) : viewer.canSee(passenger)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Hides a mob, an item or an experience orb from the viewer, if it is in
     * his world and he still sees it. Also for one that is only about to be
     * added to the world: the server will then never show it to him.
     */
    private void hideMobOrItem(Player viewer, Hidden hidden, Entity entity) {
        if (ofHiddenKind(hidden, entity) && entity.getWorld().equals(viewer.getWorld())
                && viewer.canSee(entity) && !carriesSeen(viewer, hidden, entity)) {
            viewer.hideEntity(plugin, entity);
            hidden.mobsAndItems.put(entity.getUniqueId(), entity);
        }
    }

    /** Hides a mob or item that has just turned up from everybody photo mode runs for. */
    private void hideFromAll(Entity entity) {
        for (Map.Entry<UUID, Hidden> entry : active.entrySet()) {
            Player viewer = Bukkit.getPlayer(entry.getKey());
            if (viewer != null) {
                hideMobOrItem(viewer, entry.getValue(), entity);
            }
        }
    }

    /**
     * One look round for everybody photo mode runs for: whatever has turned
     * up since is hidden, whatever has gone is forgotten.
     */
    private void refresh() {
        for (Map.Entry<UUID, Hidden> entry : new ArrayList<>(active.entrySet())) {
            Player viewer = Bukkit.getPlayer(entry.getKey());
            // Camera mode ends photo mode, see stopFor; this only catches
            // what got past it.
            if (viewer == null) {
                active.remove(entry.getKey());
                continue;
            }
            if (!plugin.isInCameraMode(viewer)) {
                stopFor(viewer);
                continue;
            }
            Hidden hidden = entry.getValue();
            // A removed body is no longer there to be seen; showing it again
            // only takes it off the list the server keeps for him.
            hidden.entities.values().removeIf(part -> {
                if (part.isValid()) {
                    return false;
                }
                viewer.showEntity(plugin, part);
                return true;
            });
            // The same for a mob or an item - one that unloads with its chunk
            // is hidden again as it loads. A mount somebody he sees has got on
            // is shown again, not to leave the rider hanging in the air.
            hidden.mobsAndItems.values().removeIf(entity -> {
                if (entity.isValid() && !carriesSeen(viewer, hidden, entity)) {
                    return false;
                }
                viewer.showEntity(plugin, entity);
                return true;
            });
            hideFrom(viewer, hidden);
        }
        if (active.isEmpty()) {
            stopTask();
        }
    }

    /**
     * Ends photo mode for a player - by his command, or with camera mode -
     * and shows him again what it hid from him.
     */
    public void stopFor(Player player) {
        Hidden hidden = active.remove(player.getUniqueId());
        if (hidden == null) {
            return;
        }
        for (UUID id : hidden.players) {
            Player other = Bukkit.getPlayer(id);
            if (other != null) {
                player.showPlayer(plugin, other);
            }
        }
        for (Entity part : hidden.entities.values()) {
            player.showEntity(plugin, part);
        }
        for (Entity entity : hidden.mobsAndItems.values()) {
            player.showEntity(plugin, entity);
        }
        // Shown again is everybody photo mode hid, and camera mode decides
        // once more which of them he is to see - anti-scouting at once, before
        // anybody too far away is seen for a moment.
        plugin.getScoutGuard().refresh(player);
        plugin.getVisibility().updateVisibilityForAll();
        if (active.isEmpty()) {
            stopTask();
        }
    }

    /** A player joining is hidden from everybody photo mode runs for straight away. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        for (Map.Entry<UUID, Hidden> entry : active.entrySet()) {
            Player viewer = Bukkit.getPlayer(entry.getKey());
            if (viewer != null && entry.getValue().kinds.contains(PhotoKind.PLAYERS)) {
                hidePlayer(viewer, entry.getValue(), event.getPlayer());
            }
        }
    }

    /**
     * A mob spawning, an item dropped or an experience orb is hidden from
     * everybody photo mode runs for before it is in the world - before the
     * server could show it to anybody.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(EntitySpawnEvent event) {
        if (!active.isEmpty() && mobOrItem(event.getEntity())) {
            hideFromAll(event.getEntity());
        }
    }

    /** The mobs and items of a chunk that loads, before the server shows them to anybody. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        if (active.isEmpty()) {
            return;
        }
        for (Entity entity : event.getEntities()) {
            if (mobOrItem(entity)) {
                hideFromAll(entity);
            }
        }
    }

    /** Through a portal: the mobs and items of the world he gets to, straight away. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        Hidden hidden = active.get(event.getPlayer().getUniqueId());
        if (hidden != null) {
            hideFrom(event.getPlayer(), hidden);
        }
    }

    /**
     * A player leaving is shown again while he still can be. The server
     * remembers whom a player is to be hidden from by the id, so he would
     * otherwise stay hidden from that viewer after he came back - with photo
     * mode long over.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player leaving = event.getPlayer();
        for (Map.Entry<UUID, Hidden> entry : active.entrySet()) {
            Player viewer = Bukkit.getPlayer(entry.getKey());
            if (viewer != null && entry.getValue().players.remove(leaving.getUniqueId())) {
                viewer.showPlayer(plugin, leaving);
            }
        }
    }

    private void stopTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    @Override
    public void onDisable() {
        for (UUID id : new ArrayList<>(active.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                stopFor(player);
            }
        }
        active.clear();
        stopTask();
    }
}
