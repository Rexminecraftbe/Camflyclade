package de.elia.cameraplugin.interaction;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.session.CameraPlayers;
import de.elia.cameraplugin.session.EndReason;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockCanBuildEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.vehicle.VehicleEntityCollisionEvent;
import org.bukkit.util.BoundingBox;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The camera player has no hands out in the world: he clicks, breaks, places,
 * shoots, attacks, smashes and rides nothing. His own body is the one thing left to
 * him - clicking it ends camera mode. Anybody else clicking it nudges him,
 * see {@link de.elia.cameraplugin.nudge.CamNudge}.
 *
 * <p>Not even that is left to a guest on a tour, while he follows the
 * guide: the guide steers his camera, and he leaves the tour before he goes
 * back to his body. The guide himself goes on as ever.</p>
 */
public final class CamInteractionGuard implements Listener {

    /**
     * How long the note that his body is out of reach on a tour is not sent
     * again, in milliseconds: one click fires two events at once.
     */
    private static final long LOCK_NOTE_MILLIS = 500L;

    /** Paper's event for a swing that is about to land. */
    private static final String PAPER_SWING = "io.papermc.paper.event.player.PrePlayerAttackEntityEvent";
    /** What the swing lands on, on Paper's event. */
    private static final String PAPER_TARGET = "getAttacked";

    private final CameraPlugin plugin;
    private final Messages messages;
    private final CameraPlayers cameraPlayers;
    /** When each guest last heard that his body is out of reach on a tour. */
    private final Map<UUID, Long> lockNotes = new HashMap<>();

    public CamInteractionGuard(CameraPlugin plugin) {
        this.plugin = plugin;
        this.messages = plugin.getMessages();
        this.cameraPlayers = plugin.getCameraPlayers();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBodyInteract(PlayerInteractEntityEvent event) {
        handleBodyInteract(event);
    }

    /**
     * Armour stands and mannequins are clicked with the "interact at" variant of
     * the event, which has its own handler list. Without this the body could be
     * equipped by right clicking it.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onBodyInteractAt(PlayerInteractAtEntityEvent event) {
        handleBodyInteract(event);
    }

    /**
     * Taking a piece off an armour stand, or hanging one on it, is a third event
     * with a handler list of its own. It is only ever reached through the
     * interact-at above, which turns it away already - but a click that somehow
     * gets past that one must not end up moving armour around either.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onArmorStandManipulate(PlayerArmorStandManipulateEvent event) {
        handleBodyInteract(event);
    }

    private void handleBodyInteract(PlayerInteractEntityEvent event) {
        Entity entity = event.getRightClicked();
        Player player = event.getPlayer();
        UUID ownerUUID = cameraPlayers.getBodyOrHitboxOwner(entity);
        if (ownerUUID == null) {
            // Anything that is not a camera body. The camera player has no hands
            // out here: blocks are shut in onPlayerInteract already, and this is
            // the same rule for the entities standing among them - the item
            // frame he would turn, the armour stand he would undress, the
            // villager he would trade with, the chest minecart, the boat with
            // the chest, the horse. His own body is the one thing left to him,
            // and that is the case below.
            if (cameraPlayers.contains(player.getUniqueId())) {
                event.setCancelled(true);
            }
            return;
        }
        event.setCancelled(true);
        if (!cameraPlayers.contains(ownerUUID)) {
            // Both kinds of event can be fired for the same click.
            return;
        }
        // Only his own body is his to click, and that ends camera mode.
        // Somebody else's is turned away, the way a block is: the click does
        // nothing to it. A player out in the world nudges its camera player
        // with it, see CamNudge; a camera player has no hands for that either.
        Player owner = Bukkit.getPlayer(ownerUUID);
        if (player.getUniqueId().equals(ownerUUID) && plugin.getTour().isFollowing(player)) {
            lockedOnTour(player);
        } else if (player.getUniqueId().equals(ownerUUID)) {
            messages.sendConfiguredMessage(player, "camera-off");
            if (owner != null) {
                plugin.exitCameraMode(owner, EndReason.COMMAND);
                // The click goes on while the button is held, and with the
                // body gone it would reach the block behind it.
                plugin.getExitClickGuard().guard(owner);
            }
        } else if (owner != null && !cameraPlayers.contains(player.getUniqueId())
                && !plugin.getExitClickGuard().holds(player)) {
            // Nor with the click that ended his own camera mode, still held.
            plugin.getNudge().nudge(player, owner);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockReceiveGame(BlockReceiveGameEvent event) {
        Entity entity = event.getEntity();
        if (entity instanceof Player player && cameraPlayers.contains(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player)) {
            return;
        }

        Player shooter = (Player) event.getEntity().getShooter();

        if (cameraPlayers.contains(shooter.getUniqueId())) {
            event.setCancelled(true); // Generell Projektile verhindern
            messages.sendConfiguredMessage(shooter, "no-projectiles");
        }
    }

    /**
     * What others shoot flies through the camera. It takes no damage, so an
     * arrow would only bounce off it: a camera hovering in front of somebody,
     * or of its own body, would be a shield nobody sees, and a fishing rod
     * would get hold of it. First of all, so that a plugin that does something
     * of its own where a projectile hits knows that it did not.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (event.getHitEntity() instanceof Player player && cameraPlayers.contains(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /**
     * The camera is in nobody's way where he builds: without this, a block
     * could not be put where it hovers, and whoever does not see it would not
     * know why. First of all, so that a plugin that keeps him from building
     * there has the last word.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBuildCheck(BlockCanBuildEvent event) {
        if (event.isBuildable() || cameraPlayers.isEmpty() || !event.getBlockData().isSupported(event.getBlock())) {
            return;
        }
        BoundingBox space = BoundingBox.of(event.getBlock());
        Material type = event.getMaterial();
        if (Tag.FENCES.isTagged(type) || Tag.WALLS.isTagged(type) || Tag.FENCE_GATES.isTagged(type)) {
            // Half a block higher than they look, to whoever wants past them.
            space.expand(0.0, 0.0, 0.0, 0.0, 0.5, 0.0);
        }
        boolean camera = false;
        for (Entity entity : event.getBlock().getWorld().getNearbyEntities(space)) {
            if (entity instanceof Player player && cameraPlayers.contains(player.getUniqueId())) {
                camera = true;
            } else if (keepsBlocksOut(entity)) {
                return;
            }
        }
        if (camera) {
            event.setBuildable(true);
        }
    }

    /**
     * Nor in the way of a minecart, which would stop dead at the camera as at
     * a wall, whoever rides in it: the server asks here whether it does. That
     * nobody pushes the camera, its team sees to.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onVehicleCollision(VehicleEntityCollisionEvent event) {
        if (event.getEntity() instanceof Player player && cameraPlayers.contains(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /** Whether the game puts no block where this entity is. */
    private static boolean keepsBlocksOut(Entity entity) {
        return entity instanceof LivingEntity || entity instanceof Vehicle || entity instanceof EnderCrystal
                || entity instanceof FallingBlock || entity instanceof TNTPrimed;
    }

    /**
     * First of all, so that whoever leaves a cancelled click alone does so
     * here: EssentialsX moves the respawn point of a player to the bed he
     * clicks, and may well be asked before this plugin.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!cameraPlayers.contains(player.getUniqueId())) {
            return;
        }

        Action action = event.getAction();

        // Blocks every interaction in camera mode
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK ||
                action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK ||
                action == Action.PHYSICAL) {
            event.setCancelled(true);
        }
    }

    /**
     * The camera player breaks no blocks, whatever mode he flies in.
     *
     * <p>The adventure mode used to answer for this on its own, and in the
     * creative mode the cancelled left click above still does: there the block
     * goes in that very click. In the survival mode it does not - the click
     * only starts the digging, and what finishes it is this event. Since
     * {@code camera-mode.gamemode} can put him into that mode, the ban is
     * written down here instead of being left to the mode he happens to be
     * in.</p>
     */
    @EventHandler(ignoreCancelled = true)
    public void onCameraBlockBreak(BlockBreakEvent event) {
        if (cameraPlayers.contains(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /**
     * And he places none either. His inventory is empty while he flies, so
     * there is usually nothing to place; this catches what another plugin
     * hands him anyway, for the same reason as the break above.
     */
    @EventHandler(ignoreCancelled = true)
    public void onCameraBlockPlace(BlockPlaceEvent event) {
        if (cameraPlayers.contains(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerAttack(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) {
            return;
        }

        if (!cameraPlayers.contains(attacker.getUniqueId())) {
            return;
        }

        Entity target = event.getEntity();
        UUID ownerUUID = cameraPlayers.getBodyOrHitboxOwner(target);

        // Cancel attacks on anything except the player's own body or hitbox
        if (ownerUUID == null || !ownerUUID.equals(attacker.getUniqueId())) {
            event.setCancelled(true);
            if (ownerUUID != null && !ownerUUID.equals(attacker.getUniqueId())) {
                messages.sendConfiguredMessage(attacker, "cant-attack-other-body");
            }
        } else if (plugin.getTour().isFollowing(attacker)) {
            // A hit on his own body would end camera mode, as a click does.
            event.setCancelled(true);
            lockedOnTour(attacker);
        }
    }

    /**
     * Turns a swing of the camera away before it lands, where the server
     * announces it - Paper does, Spigot does not.
     *
     * <p>Much of what a hit does is done by the time its damage is asked
     * about, see {@link #onPlayerAttack}: it woke whoever slept, called the
     * silverfish out of the stones around and had a wither break the blocks
     * around him. And a creaking never asks: its heart grew resin with every
     * swing. A swing at a body goes on to there, it may end camera mode.</p>
     */
    public void register() {
        Class<? extends Event> swing;
        Method target;
        try {
            swing = Class.forName(PAPER_SWING).asSubclass(Event.class);
            target = swing.getMethod(PAPER_TARGET);
        } catch (ClassNotFoundException | NoSuchMethodException | ClassCastException ex) {
            return;
        }
        plugin.getServer().getPluginManager().registerEvent(swing, this, EventPriority.LOWEST, (listener, event) -> {
            if (!swing.isInstance(event) || !isCameraPlayer(((PlayerEvent) event).getPlayer())) {
                return;
            }
            try {
                if (cameraPlayers.getBodyOrHitboxOwner((Entity) target.invoke(event)) == null) {
                    ((Cancellable) event).setCancelled(true);
                }
            } catch (ReflectiveOperationException ex) {
                throw new EventException(ex);
            }
        }, plugin, true);
    }

    /**
     * Nor does he break a boat or a minecart.
     *
     * <p>Their damage is an event of its own, not the one above: the camera
     * player smashed boats and minecarts even in the adventure mode, a chest
     * minecart with everything that lay in it.</p>
     */
    @EventHandler(ignoreCancelled = true)
    public void onCameraVehicleDamage(VehicleDamageEvent event) {
        if (isCameraPlayer(event.getAttacker())) {
            event.setCancelled(true);
        }
    }

    /** The same for the destruction itself, which in the creative mode comes with the first hit. */
    @EventHandler(ignoreCancelled = true)
    public void onCameraVehicleDestroy(VehicleDestroyEvent event) {
        if (isCameraPlayer(event.getAttacker())) {
            event.setCancelled(true);
        }
    }

    /**
     * Nor does he tear down a painting or an empty item frame - an event of
     * its own as well. The item in a frame is knocked out through the one
     * above already.
     */
    @EventHandler(ignoreCancelled = true)
    public void onCameraHangingBreak(HangingBreakByEntityEvent event) {
        if (isCameraPlayer(event.getRemover())) {
            event.setCancelled(true);
        }
    }

    private boolean isCameraPlayer(Entity entity) {
        return entity instanceof Player player && cameraPlayers.contains(player.getUniqueId());
    }

    /**
     * Tells a guest on a tour that his body is out of his reach while he
     * follows the guide - once per click, which fires two events.
     */
    private void lockedOnTour(Player guest) {
        long now = System.currentTimeMillis();
        Long last = lockNotes.get(guest.getUniqueId());
        if (last != null && now - last < LOCK_NOTE_MILLIS) {
            return;
        }
        lockNotes.put(guest.getUniqueId(), now);
        Player guide = plugin.getTour().guideOf(guest);
        messages.sendConfiguredMessage(guest, "tour-body-locked", "{player}", guide == null ? "" : guide.getName());
    }

    /** Whoever leaves takes his note along: it only ever spares a second click. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lockNotes.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onVehicleEnter(VehicleEnterEvent event) {
        if (event.getEntered() instanceof Player &&
                cameraPlayers.contains(event.getEntered().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /**
     * Nothing carries a camera player.
     *
     * <p>The event above already turns away what the API counts as a vehicle -
     * boats, minecarts, horses, and the happy ghast among them. This is the same
     * rule for everything else that can be sat on, and it covers the mount that
     * no right click of his goes through: being put onto something by a command
     * or by another plugin.</p>
     *
     * <p>Nor does he carry anybody. A plugin that lets players sit on each
     * other put them onto his camera, which took them along as far as it may
     * fly - and he did not get back to his body from another world, for the
     * server takes nobody there who carries something.</p>
     */
    @EventHandler
    public void onCameraMount(EntityMountEvent event) {
        if (isCamera(event.getEntity())
                || event.getEntity() instanceof LivingEntity && isCamera(lowest(event.getMount()))) {
            event.setCancelled(true);
        }
    }

    private boolean isCamera(Entity entity) {
        return entity instanceof Player && cameraPlayers.contains(entity.getUniqueId());
    }

    /** Who carries all of this: a plugin may put a seat between a player and the one on his head. */
    private static Entity lowest(Entity carrier) {
        Entity lowest = carrier;
        while (lowest.getVehicle() != null) {
            lowest = lowest.getVehicle();
        }
        return lowest;
    }

    /** Takes off whoever sits on a player as he starts camera mode, see {@link #onCameraMount}. */
    public static void takeOffRiders(Entity carrier) {
        for (Entity rider : List.copyOf(carrier.getPassengers())) {
            takeOffRiders(rider);
            if (rider instanceof LivingEntity) {
                rider.leaveVehicle();
            }
        }
    }
}
