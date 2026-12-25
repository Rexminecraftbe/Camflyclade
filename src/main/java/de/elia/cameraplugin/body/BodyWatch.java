package de.elia.cameraplugin.body;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.CameraPlayers;
import de.elia.cameraplugin.session.EndReason;
import de.elia.cameraplugin.session.SessionTask;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Vector;

/**
 * Watches the body while camera mode runs, after
 * {@code body.movement-sensitivity}: on {@code fixed} it is held in its spot, on the
 * levels above that camera mode ends as soon as it leaves it. Its name is kept
 * standing over it either way.
 */
public final class BodyWatch {

    /** How close together two spots count as the same, in blocks squared. */
    private static final double SAME_SPOT_SQUARED = 1.0E-6;

    private final CameraPlugin plugin;
    private final CamSettings settings;
    private final CameraPlayers cameraPlayers;

    public BodyWatch(CameraPlugin plugin) {
        this.plugin = plugin;
        this.settings = plugin.getSettings();
        this.cameraPlayers = plugin.getCameraPlayers();
    }

    /**
     * Watches the mannequin while camera mode is running and ends the mode as
     * soon as it leaves its spot. Every body runs through this one check,
     * because every body has a mannequin: behind the visible armour stand of
     * the armorstand body it is the invisible one standing in it, otherwise it
     * is the body itself. It is the entity that takes the hits in either case,
     * so gravity, water and pistons are noticed on the same entity for both
     * types.
     *
     * <p>Deliberately checked by the scheduler and not through an event: the
     * mannequin has no AI, so {@code EntityMoveEvent} does not fire for it, and
     * falling or drifting away would go unnoticed.</p>
     *
     * <p>Drowning, suffocation, fire and lava are not checked here: the
     * mannequin takes that damage itself and
     * {@link de.elia.cameraplugin.mirrordamage.DamageMirror#onBodyDamage} ends
     * camera mode.</p>
     *
     * <p>Whatever moved the body moves the player on: they take over where it
     * is and how fast it goes. Outside camera mode the same push, current or
     * fall would have carried them along - the push of a mace slamming down
     * next to them, the burst of a wind charge, the wing of the ender dragon,
     * none of which hurts. Put down with nothing of it, they would stop dead
     * in the middle of the flight.</p>
     */
    public void startBodyMovementCheck(Player player, LivingEntity mannequin) {
        if (settings.body().movementSensitivity().isFixed()) {
            // Nothing can move the body on this level, so the check would only
            // compare a location with itself every tick.
            return;
        }
        new SessionTask() {
            /**
             * The spot the body is compared against. Taken at the first run and
             * not when it is spawned, so that settling onto the ground right
             * after the spawn does not already count as movement.
             */
            private Location reference;

            @Override
            public void run() {
                if (!cameraPlayers.contains(player.getUniqueId()) || !player.isOnline() || mannequin.isDead()) {
                    this.cancel();
                    return;
                }
                Location current = mannequin.getLocation();
                if (reference == null) {
                    reference = current.clone();
                    return;
                }
                if (hasMoved(reference, current)) {
                    Vector motion = mannequin.getVelocity();
                    plugin.getMessages().sendConfiguredMessage(player, "body-moved");
                    plugin.exitCameraMode(player, EndReason.BODY);
                    player.setVelocity(motion);
                    this.cancel();
                }
            }
        }.runTaskTimer(plugin.getSessionTicker(), player, 20L, 1L);
    }

    /**
     * Keeps the armour stand of the armorstand body where the mannequin in it
     * is, whatever moves that one.
     *
     * <p>The stand has no gravity of its own: it is narrower than a player.
     * At the very edge of a block, where he and the mannequin still stand, it
     * would fall down alone - and he comes back where it is.</p>
     *
     * @param hitbox the mannequin in the armour stand, {@code null} when the body is one itself
     */
    public void keepStandOnHitbox(Player player, LivingEntity body, Mannequin hitbox) {
        if (hitbox == null || settings.body().movementSensitivity().isFixed()) {
            return;
        }
        new SessionTask() {
            @Override
            public void run() {
                if (!cameraPlayers.contains(player.getUniqueId()) || !player.isOnline() || body.isDead()
                        || hitbox.isDead()) {
                    this.cancel();
                    return;
                }
                Location stand = body.getLocation();
                Location target = hitbox.getLocation();
                // In another world the movement check ends camera mode.
                if (stand.getWorld().equals(target.getWorld()) && stand.distanceSquared(target) > SAME_SPOT_SQUARED) {
                    target.setYaw(stand.getYaw());
                    target.setPitch(stand.getPitch());
                    body.teleport(target);
                }
            }
        }.runTaskTimer(plugin.getSessionTicker(), player, 1L, 1L);
    }

    /**
     * Puts the body back whenever something moved it, as long as
     * {@code movement-sensitivity: fixed} is set.
     *
     * <p>{@code setImmovable} keeps gravity and knockback off the mannequin but
     * does not stop a piston, and an armour stand is pushed by one as well. The
     * level promises that nothing moves the body, so what a piston does is
     * undone here.</p>
     */
    public void startBodyPin(Player player, LivingEntity body, Mannequin hitbox) {
        if (!settings.body().movementSensitivity().isFixed()) {
            return;
        }
        final Location anchor = body.getLocation().clone();
        new SessionTask() {
            @Override
            public void run() {
                if (!cameraPlayers.contains(player.getUniqueId()) || !player.isOnline() || body.isDead()) {
                    this.cancel();
                    return;
                }
                pinToSpot(body, anchor);
                if (hitbox != null && !hitbox.isDead()) {
                    pinToSpot(hitbox, anchor);
                }
            }
        }.runTaskTimer(plugin.getSessionTicker(), player, 1L, 1L);
    }

    /**
     * Ends camera mode once the body is gone, or the mannequin standing in it.
     *
     * <p>Everything that hits the body ends camera mode by itself, through its
     * damage. Something that takes it away does not: a plugin against lag that
     * clears mannequins or armour stands with {@code remove()}, or
     * {@code /kill}, which takes an armour stand away without a hit. Camera
     * mode then ran on without a body - nothing left that could be hit, the
     * flight without anything at stake that {@link
     * de.elia.cameraplugin.session.CameraMode#putDownBody} keeps from
     * starting.</p>
     *
     * <p>Its chunk is held while camera mode runs, see
     * {@link BodySpawner#holdChunk}, and the levels above 0 of
     * {@code body.movement-sensitivity} end camera mode before it can get
     * anywhere else: a body that is no longer valid has not just gone out of
     * a loaded chunk.</p>
     */
    public void endWhenBodyGone(Player player, CameraData data) {
        new SessionTask() {
            @Override
            public void run() {
                if (!player.isOnline() || cameraPlayers.get(player.getUniqueId()) != data) {
                    this.cancel();
                    return;
                }
                Mannequin hitbox = data.getHitbox();
                if (data.getBody().isValid() && (hitbox == null || hitbox.isValid())) {
                    return;
                }
                this.cancel();
                plugin.exitCameraMode(player, EndReason.BODY);
                plugin.getMessages().sendMessage(player, "body-gone");
            }
        }.runTaskTimer(plugin.getSessionTicker(), player, 1L, 1L);
    }

    /**
     * Keeps the name standing over the body for as long as camera mode runs.
     *
     * <p>A text display does not move by itself: gravity, water and pistons all
     * pass it by. Whatever carries the body off - falling into place right
     * after the start, or being moved less than five hundredths of a block
     * and so without ending camera mode - would leave the name hanging where
     * the body used to be. It is therefore put back over the body whenever the
     * two have come apart.</p>
     *
     * <p>With {@code body.health-visible} the name is written anew whenever
     * the health of the player changes. A hit on the body ends camera mode, so
     * that is mostly healing somebody hands him - an effect, another
     * plugin.</p>
     *
     * @param name       the name over the body, {@code null} when it carries none
     * @param front      the front of its hearts, which goes along with it, or
     *                   {@code null}, see {@link BodySpawner#spawnHeartsFront}
     * @param absorption the yellow hearts he had when camera mode started
     */
    public void keepNameOverBody(Player player, LivingEntity body, TextDisplay name, TextDisplay front,
                                 double absorption) {
        if (name == null) {
            return;
        }
        BodySpawner bodies = plugin.getBodySpawner();
        boolean showsHealth = settings.body().healthVisible();
        new SessionTask() {
            /** The health the name shows. */
            private double health = player.getHealth();

            @Override
            public void run() {
                if (!cameraPlayers.contains(player.getUniqueId()) || !player.isOnline() || body.isDead()
                        || !name.isValid()) {
                    this.cancel();
                    return;
                }
                Location target = bodies.nameLocation(body);
                Location current = name.getLocation();
                if (!current.getWorld().equals(target.getWorld()) || current.distanceSquared(target)
                        > BodySettings.MIN_MOVE_THRESHOLD * BodySettings.MIN_MOVE_THRESHOLD) {
                    name.teleport(target);
                    if (front != null && front.isValid()) {
                        front.teleport(target);
                    }
                }
                if (showsHealth && player.getHealth() != health) {
                    health = player.getHealth();
                    bodies.refreshName(player, name, front != null && front.isValid() ? front : null, absorption);
                }
            }
        }.runTaskTimer(plugin.getSessionTicker(), player, 1L, 1L);
    }

    /** Teleports the entity back to its spot when something pushed it away. */
    private void pinToSpot(Entity entity, Location anchor) {
        Location current = entity.getLocation();
        if (!current.getWorld().equals(anchor.getWorld()) || current.distanceSquared(anchor)
                > BodySettings.MIN_MOVE_THRESHOLD * BodySettings.MIN_MOVE_THRESHOLD) {
            entity.teleport(anchor);
            entity.setVelocity(new Vector());
        }
    }

    /** {@code true} when the body left its spot or its world. */
    private boolean hasMoved(Location reference, Location current) {
        if (!current.getWorld().equals(reference.getWorld())) {
            return true;
        }
        return current.distanceSquared(reference) > settings.body().moveThresholdSquared();
    }
}
