package de.elia.cameraplugin.session;

import de.elia.cameraplugin.body.BodySpawner;
import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.display.GlowMode;
import de.elia.cameraplugin.interaction.CamInteractionGuard;
import de.elia.cameraplugin.mob.WardenWarning;
import de.elia.cameraplugin.progress.CamProgressGuard;
import de.elia.cameraplugin.scoreboard.NoCollisionTeam;
import de.elia.cameraplugin.spot.SpotLook;
import de.elia.cameraplugin.visibility.VisibilityMode;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Collection;

/**
 * Puts a player into camera mode and takes him out again: his things are put
 * away and given back, his body is set down and cleared up, and everything
 * that runs alongside camera mode is started and stopped.
 */
public final class CameraMode {

    private final CameraPlugin plugin;
    private final CamSettings settings;
    private final CameraPlayers cameraPlayers;
    /** Whether a body another plugin kept from spawning has been reported in the console, which is said once. */
    private boolean bodyBlockedReported;

    public CameraMode(CameraPlugin plugin) {
        this.plugin = plugin;
        this.settings = plugin.getSettings();
        this.cameraPlayers = plugin.getCameraPlayers();
    }

    /**
     * The mode the camera player flies in, as {@code camera-mode.gamemode} has
     * it.
     *
     * <p>On {@code keep} that is the mode he walked in with, and camera mode
     * leaves it alone - the spectator mode excepted, which nobody flies in:
     * {@link de.elia.cameraplugin.start.StartChecks#checkCamSpectator(Player)}
     * turns a spectator away before camera mode starts, in every one of these
     * modes. That check sits at the command, and {@link #enterCameraMode} can
     * be called past it, so the same answer is given here once more; the
     * adventure mode is what camera mode ran in before this setting
     * existed.</p>
     *
     * @param startMode the mode the player stood in when he started, read
     *                  before the creative tick in {@link #enterCameraMode}
     *                  overwrites it
     */
    private GameMode cameraGameMode(GameMode startMode) {
        return switch (settings.cameraMode().gameMode()) {
            case SURVIVAL -> GameMode.SURVIVAL;
            case CREATIVE -> GameMode.CREATIVE;
            case KEEP -> startMode == GameMode.SPECTATOR ? GameMode.ADVENTURE : startMode;
            case ADVENTURE -> GameMode.ADVENTURE;
        };
    }

    /**
     * The body a start has put down, and the invisible hitbox standing in it
     * when the body is the armour stand of the armorstand body, otherwise
     * {@code null}. See {@link #putDownBody(Player)}.
     */
    public record PutDown(LivingEntity body, Mannequin hitbox) {
    }

    /**
     * Puts the body down where the player stands, as the first step of a
     * start: before anything is taken off him and before the start is paid.
     *
     * <p>Another plugin may keep the body from spawning - a protection plugin
     * that denies the spawning of mobs in a region, WorldGuard's
     * {@code mob-spawning: deny} with {@code block-plugin-spawning} among
     * them. The server hands out the entity all the same, it only never
     * reaches the world. Camera mode on such a body would have nothing to be
     * hit: the player would fly about with nothing at stake. So the start is
     * turned away here, while nothing has happened yet that would have to be
     * undone.</p>
     *
     * @return what was put down, or {@code null} when it could not be; he has
     *         been told why
     */
    public PutDown putDownBody(Player player) {
        Location at = player.getLocation();
        ItemStack[] armor = player.getInventory().getArmorContents();
        BodySpawner bodies = plugin.getBodySpawner();
        LivingEntity body = bodies.spawnCameraBody(player, at, armor);
        Mannequin hitbox = null;
        if (!bodies.usesMannequinBody()) {
            // The mannequin next to the armour stand is invisible, so it wears
            // copies whose armour is not rendered either. What is seen of the
            // armour hangs on the armour stand, see spawnArmorStandBody.
            hitbox = bodies.spawnHitbox(player, at, bodies.createHiddenArmor(armor));
        }
        if (body.isValid() && (hitbox == null || hitbox.isValid())) {
            if (hitbox != null) {
                hitbox.teleport(body.getLocation());
            }
            return new PutDown(body, hitbox);
        }
        bodies.remove(body);
        if (hitbox != null) {
            bodies.remove(hitbox);
        }
        if (!bodyBlockedReported) {
            bodyBlockedReported = true;
            plugin.getLogger().warning("The body of " + player.getName() + " could not be spawned at "
                    + at.getWorld().getName() + " " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ()
                    + ": another plugin cancelled the spawn, a protection plugin denying mob spawning there"
                    + " most likely. Cam mode does not start where its body cannot stand."
                    + " This is only said once.");
        }
        plugin.getMessages().sendMessage(player, "cam-body-blocked");
        return null;
    }

    /**
     * Takes away a body {@link #putDownBody(Player)} put down for a start
     * that did not happen after all: the cost could not be paid.
     */
    public void takeAway(PutDown putDown) {
        BodySpawner bodies = plugin.getBodySpawner();
        bodies.remove(putDown.body());
        if (putDown.hitbox() != null) {
            bodies.remove(putDown.hitbox());
        }
    }

    /**
     * Starts camera mode on the body {@link #putDownBody(Player)} has put
     * down in this same tick.
     */
    public void enterCameraMode(Player player, PutDown putDown) {
        // *** Save inventory and armour ***
        // getContents() holds every slot, armour and off hand included.
        // The armour is needed once more on its own for the body.
        PlayerInventory playerInventory = player.getInventory();
        ItemStack[] originalInventory = playerInventory.getContents();
        ItemStack[] originalArmor = playerInventory.getArmorContents();
        // Before the effects are paused: the absorption goes with its effect,
        // and the yellow hearts over the body are to show what he had.
        double absorption = player.getAbsorptionAmount();
        // Health boost takes the health above the normal maximum with it.
        double health = player.getHealth();
        // Before the effects are paused as well: the invisibility among them
        // keeps him off the locator bar, and then his body stays off it too.
        Color locatorBarPoint = plugin.getLocatorBar().pointOf(player);
        Collection<PotionEffect> pausedEffects = new ArrayList<>();
        for (PotionEffect effect : player.getActivePotionEffects()) {
            pausedEffects.add(effect);
            player.removePotionEffect(effect.getType());
        }
        boolean originalGlowing = player.isGlowing();
        int remainingAir = player.getRemainingAir();
        int freezeTicks = player.getFreezeTicks();
        // Read before the fire guard puts it out: he burns on from there.
        int fireTicks = player.getFireTicks();

        Location playerLocation = player.getLocation();

        BodySpawner bodies = plugin.getBodySpawner();
        LivingEntity body = putDown.body();

        // A mannequin takes the hits for both body types and is the entity the
        // movement check watches. It carries the player's armour so the body
        // looks like him; the damage itself is calculated on the player, see
        // onBodyDamage. The hitbox of the armorstand body has its copies on
        // already, see putDownBody.
        Mannequin hitbox = putDown.hitbox();
        if (hitbox == null) {
            EntityEquipment bodyEquipment = body.getEquipment();
            if (bodyEquipment != null) {
                // Here body and hitbox are one and the same entity, so it wears
                // the armour either way: shown the way the player wears it, or
                // with its rendering taken away.
                bodyEquipment.setArmorContents(bodies.showsBodyArmor()
                        ? bodies.createMirrorArmor(originalArmor)
                        : bodies.createHiddenArmor(originalArmor));
            }
        }
        // The mannequin is the entity that takes the hits.
        LivingEntity damageTarget = hitbox != null ? hitbox : body;
        // It breathes and freezes in his place from where he left off, and he
        // takes both back from it when he leaves. The mannequin and not the
        // armour stand of the armorstand body: it has his eye height, so it
        // goes under water when he would, and it wears the copies of his
        // armour, so leather keeps the frost off it as it keeps it off him.
        damageTarget.setRemainingAir(remainingAir);
        damageTarget.setFreezeTicks(freezeTicks);
        // What keeps him from drowning and burning there keeps his body from
        // it, too. Before the body is known as one below: an effect on it is
        // one that hit it, see CamPotionGuard.
        PausedEffects.protectBody(damageTarget, pausedEffects);
        TextDisplay nameDisplay = bodies.spawnNameDisplay(player, body, absorption);
        TextDisplay heartsFront = bodies.spawnHeartsFront(player, body, absorption);
        Chunk bodyChunk = bodies.holdChunk(body);

        GameMode originalGameMode = player.getGameMode();
        boolean originalAllowFlight = player.getAllowFlight();
        boolean originalFlying = player.isFlying();
        // Read here and not a tick later: the creative mode below is the kick
        // that gets the flight going, and on "keep" it would be the answer to
        // "which mode was he in" from then on.
        GameMode flyingGameMode = cameraGameMode(originalGameMode);

        CamInteractionGuard.takeOffRiders(player);
        // Before the creative mode below, too: the game names a player in
        // creative mode as no mob's target, so the mobs after him would not be
        // found and would keep him as their target. The ones steered by their
        // brain are only noted down here and handed over in the creative tick.
        plugin.getMobTargeting().turnMobsFromPlayer(player, damageTarget);
        // The experience orbs flying to the player already: the server would
        // not ask again whom they follow, and they would follow the camera.
        plugin.getOrbGuard().turnOrbsFromPlayer(player);

        // While his hunger is still his: a plugin that keeps an inventory for
        // each game mode often keeps the hunger with it.
        plugin.getHungerGuard().startFor(player);
        // His own things stay in his pockets until the game mode has changed:
        // see switchGameMode, which empties them right after.
        ItemStack[] heldForMode = switchGameMode(player, null, GameMode.CREATIVE);
        player.setAllowFlight(true);
        player.setFlying(true);
        if (settings.cameraMode().showsOutline()) {
            // Before the outline goes on, here or in startSightGlow: the
            // world keeps it on him over a crash, see GlowMark.
            plugin.getGlowMark().mark(player, originalGlowing);
        }
        if (settings.cameraMode().glowMode() == GlowMode.ALWAYS
                && settings.cameraMode().visibilityMode() != VisibilityMode.NONE) {
            // The invisibility takes the body away, the outline puts a visible
            // shape back - that is what everyone else sees of the camera player.
            // In mode NONE nobody is meant to see him, so an outline would give
            // away exactly what that mode hides. For "sight" the outline is
            // switched by startSightGlow instead.
            player.setGlowing(true);
        }

        // *** Hand the saved inventory to CameraData ***
        CameraData cameraData = new CameraData(body, hitbox, nameDisplay, bodyChunk, originalGameMode, originalAllowFlight, originalFlying, originalGlowing, originalInventory, pausedEffects);
        cameraData.setHeartsFront(heartsFront);
        cameraData.setHeldForMode(heldForMode);
        // Before the crash file below, which keeps them as well.
        cameraData.setMovementAtStart(CamProgressGuard.readMovement(player));
        cameraData.setHeartsAtStart(health, absorption);
        cameraData.setFireTicksAtStart(fireTicks);
        cameraData.setPortalCooldownAtStart(player.getPortalCooldown());
        cameraData.setWardenWarningAtStart(WardenWarning.takeFrom(player));
        cameraData.setBackSpotAtStart(plugin.getEssentialsBack().spotOf(player));
        // Before the flight speed of camera mode is set, further down.
        cameraData.setFlySpeedAtStart(player.getFlySpeed());
        // Before he joins the team of camera mode, further down: the crash file
        // keeps the one he stands in now.
        cameraData.setTeamAtStart(plugin.getNoCollisionTeam().teamOf(player));
        cameraData.setLocatorBarPoint(locatorBarPoint);
        cameraPlayers.put(player.getUniqueId(), cameraData);

        // Two ticks and not one: the world has to tick once with him in
        // creative mode. A mob steered by its brain takes no setTarget, but it
        // lets go of a player in creative mode by itself - in that tick, and
        // that is when turnMobsFromPlayer hands it over. The command that
        // starts camera mode runs between two ticks, so a task one tick later
        // would come before the world had ticked at all.
        new BukkitRunnable() {
            @Override
            public void run() {
                // Only into this camera mode. One that ended in the two ticks
                // has given him his own game mode and things back already -
                // and the camera head would take the place of his helmet, lost
                // for good, the head his to keep.
                if (!player.isOnline() || cameraPlayers.get(player.getUniqueId()) != cameraData) {
                    return;
                }
                // Not while his own things are in his hands, see switchGameMode.
                plugin.getInventoryGuard().stopFor(player);
                boolean nightVision = plugin.getNightVision().takeOff(player);
                cameraData.setHeldForMode(switchGameMode(player, cameraData.getHeldForMode(), flyingGameMode));
                plugin.getInventoryGuard().startFor(player);
                if (nightVision) {
                    plugin.getNightVision().putBackOn(player);
                }
                player.setAllowFlight(true); // ensure flight remains enabled
                player.setFlying(true);       // keep player flying
                plugin.getVisibility().keepInvisible(player);
                if (settings.isCameraHeadEnabled()) {
                    player.getInventory().setHelmet(CameraHead.create(plugin.getLogger()));
                }
                // As he turns invisible, his point on the locator bar moves
                // over to his body - and the body has lived through its first
                // tick by now, which the bar waits for.
                plugin.getLocatorBar().startFor(player, cameraData);
                // With what the game mode of the camera brought along.
                plugin.getCrashGuard().save(player, cameraData);
            }
        }.runTaskLater(plugin, 2L);
        // Out of the picture of whoever takes one, from the start, and out
        // of sight of whoever is too far away to see it.
        plugin.getPhotoMode().hideNewBody(cameraData);
        plugin.getScoutGuard().hideNewBody(player, cameraData);
        plugin.getCrashGuard().save(player, cameraData);
        cameraPlayers.addBody(body.getUniqueId(), player.getUniqueId());
        if (hitbox != null) {
            cameraPlayers.addHitbox(hitbox.getUniqueId(), player.getUniqueId());
        }

        plugin.getParticles().startCameraParticles(player);
        plugin.getSightGlow().startSightGlow(player);
        plugin.getNameTag().startFor(player);
        plugin.getActionBar().startActionBar(player);
        plugin.getFlightSpeed().startFor(player);
        plugin.getNightVision().startFor(player);
        plugin.getSky().startFor(player);
        plugin.getOreHider().startFor(player);
        plugin.getFireGuard().startFor(player);
        plugin.getGhastGuard().startFor(player);
        plugin.getSulfurCubeGuard().startFor(player);
        plugin.getInventoryGuard().startFor(player);
        WardenWarning.keepOff(plugin, player, cameraData);
        plugin.getBorderWall().startFor(player);
        // Before the movement check: ending camera mode, it puts him back where
        // the armour stand is.
        plugin.getBodyWatch().keepStandOnHitbox(player, body, hitbox);
        // The entity taking the hits is the mannequin for both body types, so the
        // movement check always runs on it. Both calls look at the sensitivity
        // level and only one of them does anything.
        plugin.getBodyWatch().startBodyMovementCheck(player, damageTarget);
        plugin.getBodyWatch().startBodyPin(player, body, hitbox);
        plugin.getBodyWatch().endWhenBodyGone(player, cameraData);
        // After the pin: in the same tick the name then finds the body back in
        // its spot already, instead of following it away for that one tick.
        plugin.getBodyWatch().keepNameOverBody(player, body, nameDisplay, heartsFront, absorption);
        plugin.getMobTargeting().startMobTargeting(player, damageTarget);
        plugin.getBodyAlarm().startFor(player, damageTarget);
        plugin.getSignal().startFor(player);
        // Creates the teams when needed and sets all members anew - the
        // player is in cameraPlayers already and so joins it as well, and
        // his body joins the one that keeps players and mobs from pushing it.
        plugin.getNoCollisionTeam().refreshNoCollisionTeam();
        plugin.getVisibility().updateVisibilityForAll();
        // After the visibility of camera mode, which shows him the other
        // camera players: then it is known whom he would see.
        plugin.getScoutGuard().startFor(player);
        plugin.getCamModeObjective().setScore(player, 1);
        plugin.getTimeLimit().startTimeLimit(player);
        plugin.getBattery().startFor(player);
        plugin.getAfk().startFor(player);
        plugin.getCamLog().started(player, cameraData);
        plugin.getTrail().startFor(player, playerLocation);
        // The pin on the web map, in place of the player's own point there.
        plugin.getWebMap().playersChanged();
        settings.sounds().start().play(player);
    }

    /**
     * Changes the game mode of a player camera mode empties the pockets of,
     * the way a plugin that keeps an inventory for each game mode can follow.
     *
     * <p>PerWorldInventory does that out of the box
     * ({@code separate-gamemode-inventories: true}), Multiverse-Inventories
     * on request: when the game mode changes, the inventory the player holds
     * is put away as the one of the old mode, and the one of the new mode is
     * put into his hands. Camera mode used to empty his pockets before the
     * first change and fill them before the last: an empty inventory was put
     * away as the one of his own mode, his things as the one of the camera's,
     * and he stood there with empty pockets. What was put into his hands for
     * the modes of the camera it cleared away - and that was then put away
     * as theirs.</p>
     *
     * <p>So each change goes the way it would without camera mode: he holds
     * what is his for the mode he leaves - his own things, or what was put
     * into his hands for it -, and what he holds after it is kept aside until
     * he leaves that mode again. Without such a plugin that is a copy of his
     * own things, set aside and put back in the same moment.</p>
     *
     * @param heldForOldMode what was put into his hands for the mode he
     *                       leaves, or {@code null} while he still holds his
     *                       own things
     * @return what he held right after the change, now out of his hands
     */
    private ItemStack[] switchGameMode(Player player, ItemStack[] heldForOldMode, GameMode to) {
        PlayerInventory inventory = player.getInventory();
        if (heldForOldMode != null) {
            inventory.setContents(heldForOldMode);
        }
        FlightAside.changeGameMode(plugin, player, to);
        ItemStack[] held = inventory.getContents();
        inventory.clear();
        player.updateInventory();
        return held;
    }

    /**
     * Has a player whose camera came home from another world stay in his own
     * game mode, with his own flight. A plugin for several worlds gives
     * whoever comes into one the game mode of that world, a tick after he
     * came: Multiverse-Core does, out of the box. But he never left - his body
     * stood there the whole time.
     */
    private void keepOwnGameMode(Player player, CameraData data) {
        World world = player.getWorld();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || player.isDead() || cameraPlayers.contains(player.getUniqueId())
                    || !player.getWorld().equals(world)) {
                return;
            }
            if (player.getGameMode() != data.getOriginalGameMode()
                    || player.getAllowFlight() != data.getOriginalAllowFlight()) {
                player.setGameMode(data.getOriginalGameMode());
                player.setAllowFlight(data.getOriginalAllowFlight());
                player.setFlying(data.getOriginalFlying());
            }
        }, 2L);
    }

    public void exitCameraMode(Player player, EndReason reason) {
        exitCameraMode(player, true, reason, null);
    }

    /**
     * Ends camera mode for a player a command or another plugin is
     * teleporting away right now, see
     * {@link de.elia.cameraplugin.teleport.CamTeleportGuard}. He is not put
     * back at his body first: the teleport under way takes him on from where
     * he is, with the game mode and the flight he has at the far end, see
     * {@link OwnState}.
     */
    public void exitCameraModeForTeleport(Player player) {
        CameraData data = cameraPlayers.get(player.getUniqueId());
        exitCameraMode(player, false, EndReason.TELEPORT,
                data == null ? null : plugin.getOwnState().leave(player, data));
    }

    /**
     * Ends camera mode for a player whose body stands in a world that is
     * being unloaded, while his camera is in another one: to the server that
     * world is empty. He cannot be put back at his body any more - there he
     * would stand in a world the server no longer runs - and comes out at the
     * spawn of the main world, as whoever joins after his world has gone.
     */
    public void exitCameraModeWithoutWorld(Player player) {
        exitCameraMode(player, false, EndReason.BODY, null);
        plugin.getTeleportGuard().teleport(player, Bukkit.getWorlds().get(0).getSpawnLocation());
        plugin.getMessages().sendMessage(player, "body-gone");
    }

    /**
     * @param toBody whether he is put back where his body stands; only not
     *               when a teleport carries him off anyway, or his world is
     *               gone
     * @param reason why it ends, which picks the sound and goes into the log
     * @param given  the game mode and the flight he comes out with, or
     *               {@code null} for those he had when it started
     */
    private void exitCameraMode(Player player, boolean toBody, EndReason reason, OwnState.Rights given) {
        CameraData cameraData = cameraPlayers.get(player.getUniqueId());
        NoCollisionTeam team = plugin.getNoCollisionTeam();
        if (cameraData == null) {
            // Ensure players are removed from the no-collision team and get
            // their hunger back even if the CameraData has already been
            // cleaned up by another call. updateViewerTeam takes him out of
            // the team, he is no camera player any more.
            plugin.getTour().stopFor(player);
            plugin.getHungerGuard().stopFor(player);
            plugin.getGhastGuard().stopFor(player);
            plugin.getSulfurCubeGuard().stopFor(player);
            plugin.getInventoryGuard().stopFor(player);
            plugin.getBorderWall().stopFor(player);
            plugin.getFlightSpeed().stopFor(player);
            plugin.getNightVision().stopFor(player);
            plugin.getSignal().stopFor(player);
            plugin.getBattery().stopFor(player);
            plugin.getAfk().stopFor(player);
            plugin.getPhotoMode().stopFor(player);
            plugin.getScoutGuard().stopFor(player);
            plugin.getSky().stopFor(player);
            plugin.getOreHider().stopFor(player);
            plugin.getLocatorBar().stopFor(player);
            team.updateViewerTeam(player);
            plugin.getCamModeObjective().setScore(player, 0);
            return;
        }
        OwnState.Rights own = given != null ? given : OwnState.Rights.atStart(cameraData);
        // What the flight showed, for /cam resume: before a tour he follows
        // ends, and before the sky of the world comes back.
        SpotLook lastLook = plugin.getSpots().lookOf(player);
        Location seenFrom = plugin.getTour().viewOf(player);
        boolean following = plugin.getTour().isFollowing(player);
        // First: his guests are dropped while he is still where his camera is.
        plugin.getTour().stopFor(player);
        plugin.getTimeLimit().cancelTimeLimit(player);
        plugin.getBattery().stopFor(player);
        plugin.getAfk().stopFor(player);
        plugin.getMobTargeting().stopMobTargeting(player);
        plugin.getBodyAlarm().stopFor(player);
        plugin.getNudge().stopFor(player);
        // While he is still a camera player: photo mode hands what it hid
        // back to the visibility of camera mode, which the end of camera mode
        // sets anew further down.
        plugin.getPhotoMode().stopFor(player);
        plugin.getScoutGuard().stopFor(player);
        plugin.getSky().stopFor(player);
        // Where the camera still is: the ores of its caves come back there.
        plugin.getOreHider().stopFor(player);
        LivingEntity body = cameraData.getBody();
        Mannequin hitbox = cameraData.getHitbox();
        // Where /cam resume goes on.
        plugin.getResume().remember(player, cameraData, seenFrom, lastLook);
        // Before the teleport to the body as well, which is no part of the flight.
        plugin.getTrail().stopFor(player, seenFrom, following);

        // The flight of the camera goes first: whatever looks at him on his way
        // home, or as his game mode changes, would take it for his own. A
        // plugin that lets players fly on a plot notes it down for the moment
        // he leaves that plot, and one that has a flying player fly on in his
        // new game mode would have him hover there. His own comes back with
        // his things, further down.
        player.setFlying(false);
        player.setAllowFlight(false);
        boolean homeThroughWorlds = toBody && !player.getWorld().equals(body.getWorld());

        // The name comes off before the teleport: while it sits on the
        // player as a passenger, Spigot turns the teleport down.
        plugin.getNameTag().stopFor(player);
        if (toBody && !plugin.getTeleportGuard().teleportHome(player, body.getLocation()) && !player.isDead()) {
            // A dead player is never teleported, SessionListener sees to his
            // things. Anybody else is only kept from his body by a plugin that
            // turns the teleport down after keepHomeTeleport let it through.
            plugin.getLogger().warning("Another plugin kept " + player.getName() + " from going back to his"
                    + " body at the end of cam mode, he stays where his camera was.");
        }
        if (toBody && cameraData.getPortalCooldownAtStart() > 0) {
            // Back in the portal he came out of, which is not to take him
            // back: the game keeps this going for as long as he stands in it.
            player.setPortalCooldown(cameraData.getPortalCooldownAtStart());
        }
        if (toBody && cameraData.getDamageTarget().getPose() != Pose.STANDING) {
            plugin.getDamageMirror().spareUntilLyingDown(player);
        }
        plugin.getParticles().stopCameraParticles(player);
        plugin.getSightGlow().stopSightGlow(player);
        plugin.getActionBar().showActionBarOffMessage(player);
        plugin.getFireGuard().stopFor(player);
        plugin.getGhastGuard().stopFor(player);
        plugin.getSulfurCubeGuard().stopFor(player);
        // After the teleport to the body: the wall may have stood in another
        // world, and then there is nothing left to give back there.
        plugin.getBorderWall().stopFor(player);
        // Before the inventory is given back: the sweep empties the pockets
        // of the camera player and would otherwise take the player's own
        // inventory away again.
        plugin.getInventoryGuard().stopFor(player);

        // Looked up before the invisibility of the camera goes: his own goes
        // along when somebody else takes that one off him, see CamPotionGuard.
        Collection<PotionEffect> pausedEffects = new ArrayList<>(cameraData.getPausedEffects());
        // Before the game mode changes, the night vision as well: a plugin
        // that keeps the effects for each game mode would put away those of
        // the camera as his own for its mode.
        player.removePotionEffect(PotionEffectType.INVISIBILITY);
        plugin.getNightVision().stopFor(player);

        // *** Restore game mode, inventory and armour ***
        // The game mode first, see switchGameMode: then a plugin keeping an
        // inventory for each game mode puts away what it gave him for the one
        // of the camera, and his own things come into his hands after it. They
        // are those of the game mode he started in, whatever a teleport takes
        // him into: the change to that one comes further down.
        switchGameMode(player, cameraData.getHeldForMode(), cameraData.getOriginalGameMode());
        // setContents() writes every slot back, armour included.
        PlayerInventory playerInventory = player.getInventory();
        playerInventory.setContents(cameraData.getOriginalInventoryContents());
        player.updateInventory();

        // Back on the locator bar where he stands now, at his body - whose
        // point goes with it further down, in this same tick.
        plugin.getLocatorBar().stopFor(player);
        plugin.getSignal().stopFor(player);

        // Burning when camera mode began, he burns on: the fire is paused like
        // his effects, and camera mode is no way to put it out. Fire his body
        // stands in sets him on fire by itself, for as long as his armour
        // leaves it.
        player.setFireTicks(cameraData.getFireTicksAtStart());
        // With the hearts they stood for: absorption would come back full.
        double withGear = PausedEffects.healthWithGear(player, cameraData.getHealthAtStart());
        PausedEffects.giveBack(player, pausedEffects, cameraData.getHealthAtStart(),
                cameraData.getAbsorptionAtStart());
        if (!plugin.isShuttingDown()) {
            PausedEffects.giveBackHeartsOfGear(plugin, player, withGear);
        }
        plugin.getHungerGuard().stopFor(player);
        if (player.getGameMode() != own.mode()) {
            // The region a teleport takes him into has a game mode of its own:
            // he changes into it with everything he has, as on foot.
            FlightAside.changeGameMode(plugin, player, own.mode());
        }
        player.setAllowFlight(own.mayFly());
        player.setFlying(own.flying());
        // Where the camera sank just now is no fall of his. The game takes the
        // way down off a flying player once a tick only, and after a lag that
        // is a deep one: it would hurt him on the ground at his body.
        player.setFallDistance(0.0f);
        player.setGlowing(cameraData.getOriginalGlowing());
        plugin.getGlowMark().clear(player);
        plugin.getFlightSpeed().stopFor(player);
        // He stands where the mannequin stood, in the same water or powder
        // snow: what air it has left and how frozen it got is his now. The
        // frost goes to his client even where the count stays the same: the
        // client of the camera may have counted some up by itself.
        LivingEntity standIn = cameraData.getDamageTarget();
        player.setRemainingAir(standIn.getRemainingAir());
        ClientFrost.resend(player, standIn.getFreezeTicks());
        WardenWarning warning = cameraData.getWardenWarningAtStart();
        if (warning != null) {
            warning.after((System.currentTimeMillis() - cameraData.getStartedAt()) / 50L).giveTo(player);
        }
        // After every teleport of the end: what the camera moved is put back.
        plugin.getProgressGuard().stopFor(player, cameraData);

        cameraPlayers.remove(player.getUniqueId());
        // The player's own point back on the web map, at the body.
        plugin.getWebMap().playersChanged();
        // Takes him out of the team - or the whole team away, when he was the
        // last camera player.
        team.updateViewerTeam(player);
        plugin.getCamModeObjective().setScore(player, 0);

        // The aggro goes back to the player, who is standing where his body
        // stood. Deliberately only here, after he has stopped being a camera
        // player: onMobTarget keeps mobs off a camera player and would send
        // them straight back to the body that is removed a moment later.
        plugin.getMobTargeting().turnMobsBackToPlayer(player, body, hitbox);

        // Clean up
        cameraPlayers.removeBody(body.getUniqueId());
        if (hitbox != null) {
            cameraPlayers.removeHitbox(hitbox.getUniqueId());
        }

        BodySpawner bodies = plugin.getBodySpawner();
        bodies.remove(body);
        if (hitbox != null) {
            bodies.remove(hitbox);
        }
        TextDisplay nameDisplay = cameraData.getNameDisplay();
        if (nameDisplay != null) {
            bodies.remove(nameDisplay);
        }
        if (cameraData.getHeartsFront() != null) {
            bodies.remove(cameraData.getHeartsFront());
        }
        // Last: until the body is gone, its chunk has to stay.
        bodies.releaseChunk(cameraData.getBodyChunk());

        for (Player other : Bukkit.getOnlinePlayers()) {
            // Not to whoever photo mode keeps him out of the picture for, nor
            // to a camera player he is too far away from.
            if (!plugin.getPhotoMode().hides(other, player) && !plugin.getScoutGuard().hides(other, player)) {
                other.showPlayer(plugin, player);
            }
        }
        plugin.getVisibility().updateVisibilityForAll();
        // On the disk he may still be the way camera mode had him: the
        // server saves its players every few minutes, and one of those saves
        // may have come during the flight. Without the file, a crash before
        // the next one would load him like that - in the game mode of the
        // camera, without his things, and nothing left to give them back. So
        // he is saved now, with everything back, before the file goes.
        plugin.getCrashGuard().saveNow(player);
        // Only now that he has everything back: until here the file is the
        // one thing that would give it to him after a crash.
        plugin.getCrashGuard().delete(player);
        plugin.getStats().record(player, cameraData);
        plugin.getCamLog().ended(player, cameraData, reason, seenFrom);
        if (!toBody && !plugin.isShuttingDown()) {
            // Up where his camera is for now, he is saved once more when he
            // has come to where he is going: a crash would drop him from there.
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && !player.isDead() && !cameraPlayers.contains(player.getUniqueId())) {
                    plugin.getCrashGuard().saveNow(player);
                }
            }, 1L);
        }
        if (!plugin.isShuttingDown()) {
            if (homeThroughWorlds) {
                keepOwnGameMode(player, cameraData);
            }
            plugin.getTimeLimit().startCooldown(player, reason);
        }
        // One write for all three, the battery left over, the flight counted
        // and the cooldown begun.
        plugin.getPlayerStore().save(player.getUniqueId());
        if (!plugin.isShuttingDown()) {
            // Last, at his body: the sound says he is back, and why.
            settings.sounds().end(reason).play(player);
        }
    }
}
