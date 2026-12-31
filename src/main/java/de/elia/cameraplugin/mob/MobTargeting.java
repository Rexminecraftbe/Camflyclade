package de.elia.cameraplugin.mob;

import de.elia.cameraplugin.body.MobHeads;
import de.elia.cameraplugin.body.MobTargetMode;
import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.scoreboard.NoCollisionTeam;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.CameraPlayers;
import de.elia.cameraplugin.session.SessionTask;
import de.elia.cameraplugin.session.SessionTicker;
import de.elia.cameraplugin.visibility.CamVisibility;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Statistic;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.AbstractCubeMob;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Creaking;
import org.bukkit.entity.Drowned;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Ghast;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.MagmaCube;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Piglin;
import org.bukkit.entity.PiglinAbstract;
import org.bukkit.entity.Player;
import org.bukkit.entity.Slime;
import org.bukkit.entity.Spider;
import org.bukkit.entity.SulfurCube;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Wither;
import org.bukkit.entity.Zoglin;
import org.bukkit.entity.memory.MemoryKey;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Which mobs go for a camera player, after {@code body.mob-target}: none of
 * them go for him, and his body takes his place as far as a mob would have
 * noticed him.
 */
public final class MobTargeting implements Listener {

    /**
     * How often {@code body.mob-target} looks around the body for hostile mobs
     * to send after it, in ticks.
     */
    private static final long MOB_TARGET_INTERVAL = 20L;

    /** How often it is looked for slimes that touch the body, see {@link #hurtByTouch}, in ticks. */
    private static final long TOUCH_INTERVAL = 5L;

    /** How far to its sides a mob reaches with its hit, in blocks, as the game has it. */
    private static final double MELEE_REACH = Math.sqrt(2.04) - 0.6;

    /** What a magma cube deals on top of its attack damage. */
    private static final double MAGMA_CUBE_BONUS = 2.0;

    /** What a sulfur cube with a magma block in it deals to whatever it touches. */
    private static final double HOT_CUBE_DAMAGE = 1.0;

    /**
     * The range of a mob that carries no follow range attribute, in blocks.
     * That is what most mobs have in vanilla.
     */
    private static final double DEFAULT_FOLLOW_RANGE = 16.0;

    /**
     * How far the search around the body reaches at most, in blocks. No mob in
     * vanilla notices anything from further away, so looking further would only
     * cost time. The same reach decides which mobs are handed over when camera
     * mode starts and ends, and it is the most {@code body.mob-target-radius}
     * may be set to.
     */
    public static final double MAX_MOB_TARGET_RANGE = 64.0;

    /** What a mob head on the body leaves of the range of that kind of mob. */
    private static final double MOB_HEAD_SIGHT_FACTOR = 0.5;

    /** Paper's event for a warden getting angrier at somebody. */
    private static final String PAPER_WARDEN_ANGER = "io.papermc.paper.event.entity.WardenAngerChangeEvent";

    /**
     * How long a hand-over waits for a mob to let go of its target, in ticks,
     * see {@link #handOverOnLettingGo(Mob, LivingEntity)}. The mob lets go in
     * the next tick the world ticks, an angry one in the one after that once
     * more, and three ticks reach past both wherever in a tick the hand-over
     * was made.
     */
    private static final long HAND_OVER_TICKS = 3L;

    /**
     * How long an enderman is left without a target to forget the camera, in
     * ticks, see {@link #turnEnderman}: it thinks every other tick, and lets go
     * of it at the second time.
     */
    private static final long ENDERMAN_FORGETS_TICKS = 6L;

    /**
     * How close a zombified piglin or a zoglin has to come before a piglin
     * runs from it, in blocks - the game's own distance.
     */
    private static final double PIGLIN_FLEE_DISTANCE = 6.0;

    /** The light from which on a spider leaves players alone, the game's own bound. */
    private static final int SPIDER_CALM_LIGHT = 12;

    /** The light of the sky where nothing is above. */
    private static final int FULL_SKY_LIGHT = 15;

    /** How far above or below it a ghast, a slime or a magma cube takes a player at most, in blocks. */
    private static final double LEVEL_DISTANCE = 4.0;

    /** Where the four pieces of his armour begin among all a player carries. */
    private static final int FIRST_ARMOR_SLOT = 36;

    /** How far away an experience orb takes a player to fly to at most, in blocks, the game's own reach. */
    private static final double ORB_REACH = 8.0;

    /** The heads of a wither that shoot at a target of their own. */
    private static final List<Wither.Head> SIDE_HEADS = List.of(Wither.Head.LEFT, Wither.Head.RIGHT);

    /** How far to each side a phantom looks for players, and how far in all, in blocks. */
    private static final double PHANTOM_SIDEWAYS = 16.0;
    private static final double PHANTOM_REACH = 64.0;

    /** How long a player has to go without sleep before phantoms go for him, in ticks: three days. */
    private static final int SLEEPLESS_TICKS = 72_000;

    /**
     * How far from its owner a pet that comes back to him by a teleport ends
     * at most, in blocks: three to each side and one up or down, and what is
     * left of the two blocks.
     */
    private static final double PET_REACH = 6.0;

    private final JavaPlugin plugin;
    /** The tick of each camera mode, which the watching here runs on. */
    private final SessionTicker sessions;
    private final CamSettings settings;
    private final CameraPlayers cameraPlayers;
    private final NoCollisionTeam noCollisionTeam;
    private final Map<UUID, SessionTask> mobTargetTasks = new HashMap<>();
    /**
     * The mobs that are about to let go of their target, by mob id, with whom
     * they are handed when they do.
     */
    private final Map<UUID, LivingEntity> handOvers = new HashMap<>();

    public MobTargeting(JavaPlugin plugin, SessionTicker sessions, CamSettings settings, CameraPlayers cameraPlayers,
                        NoCollisionTeam noCollisionTeam) {
        this.sessions = sessions;
        this.plugin = plugin;
        this.settings = settings;
        this.cameraPlayers = cameraPlayers;
        this.noCollisionTeam = noCollisionTeam;
    }

    /**
     * Takes the aggro away from a player who has just started camera mode:
     * onto his body, or nowhere at all.
     *
     * <p>A warden is not steered by its target but by its anger - it goes for
     * whoever it is angriest at. Its anger at the player takes the same way,
     * see {@link #watchWardenAnger()}.</p>
     *
     * <p>A mob steered by its brain - a hoglin, a piglin, a breeze - takes no
     * {@code setTarget} at all: its target is a memory of its brain, and the
     * API does not reach that. What does reach it is the moment it lets go of
     * the player by itself, see {@link #onMobLettingGo(EntityTargetEvent)},
     * and camera mode makes that moment come at once: the player stands in
     * creative mode for one tick of the world, and no mob keeps a player in
     * creative mode as its target. Such a mob is noted down here and handed
     * the body in that tick; in the mode {@code false} letting go is all there
     * is to it.</p>
     *
     * <p>A mob that was made angry - a zombified piglin, a bee, a wolf, an iron
     * golem - takes the body, but finds the player it was angry at in creative
     * mode in that tick. That calms it, and it lets go of whomever it has. So
     * every mob is noted down, and an angry one handed the body again is angry
     * at the body from then on.</p>
     *
     * @param damageTarget the mannequin that takes the hits, see
     *                     {@link CameraData#getDamageTarget()}
     */
    public void turnMobsFromPlayer(Player player, LivingEntity damageTarget) {
        boolean attracts = settings.body().mobTargetMode().attractsMobs() && !CamVisibility.vanished(player);
        for (Entity entity : player.getNearbyEntities(MAX_MOB_TARGET_RANGE, MAX_MOB_TARGET_RANGE, MAX_MOB_TARGET_RANGE)) {
            handLead(entity, player, damageTarget);
            // Aggro away from the player: onto his body, or nowhere at all -
            // when the body is out of the reach of that mob, and in the mode
            // off, where nobody is handed the body at all.
            if (entity instanceof Warden warden) {
                handAnger(warden, player, attracts && noticesBody(warden, damageTarget) ? damageTarget : null);
            } else if (entity instanceof Mob mob && player.equals(mob.getTarget())) {
                LivingEntity body = attracts && noticesBody(mob, damageTarget) ? damageTarget : null;
                if (mob instanceof Enderman enderman) {
                    turnEnderman(enderman, body);
                    continue;
                }
                mob.setTarget(body);
                if (body != null) {
                    // Steered by its brain or angry, see above.
                    handOverOnLettingGo(mob, body);
                }
            }
            if (entity instanceof Wither wither) {
                // Its side heads have a target each of their own, and keep it
                // while they see it.
                LivingEntity body = attracts && noticesBody(wither, damageTarget) ? damageTarget : null;
                for (Wither.Head head : SIDE_HEADS) {
                    if (player.equals(wither.getTarget(head))) {
                        wither.setTarget(head, body);
                    }
                }
            }
        }
    }

    /**
     * Hands the aggro back to the player when camera mode has ended: every mob
     * that was after his body or his hitbox goes for him again, and a warden
     * that was angry at them is angry at him.
     *
     * <p>A mob steered by its brain takes no {@code setTarget} here either. It
     * lets go of the body when the body is removed, a moment after this, and
     * is handed the player then, see {@link #onMobLettingGo(EntityTargetEvent)}.</p>
     *
     * <p>Nobody is handed a player a vanish plugin hides: it turns mobs away
     * from him by their target event, and none comes of this.</p>
     */
    public void turnMobsBackToPlayer(Player player, LivingEntity body, Mannequin hitbox) {
        Entity holder = hitbox != null ? hitbox : body;
        Player target = CamVisibility.vanished(player) ? null : player;
        // Nobody holds a lead from another world, nor dead. It falls to the
        // ground here and not by itself as the body is removed: that takes an
        // animal that ticks once more, and in a chunk or a world unloaded
        // right after this the lead would be gone.
        boolean takesLeads = !player.isDead() && player.getWorld().equals(body.getWorld());
        for (Entity entity : body.getNearbyEntities(MAX_MOB_TARGET_RANGE, MAX_MOB_TARGET_RANGE, MAX_MOB_TARGET_RANGE)) {
            if (takesLeads) {
                handLead(entity, holder, player);
            } else if (handLead(entity, holder, null) && entitiesDrop(entity.getWorld())) {
                entity.getWorld().dropItem(entity.getLocation(), new ItemStack(Material.LEAD));
            }
            if (entity instanceof Warden warden) {
                handAnger(warden, body, target);
                if (hitbox != null) {
                    handAnger(warden, hitbox, target);
                }
            } else if (entity instanceof Mob mob
                    && (body.equals(mob.getTarget()) || (hitbox != null && hitbox.equals(mob.getTarget())))) {
                LivingEntity before = mob.getTarget();
                mob.setTarget(target);
                if (target != null && before.equals(mob.getTarget())) {
                    handOverOnLettingGo(mob, target);
                }
            }
        }
    }

    /**
     * Notes down a mob, to be handed that entity as its target whenever it
     * lets go of the one it has, see
     * {@link #onMobLettingGo(EntityTargetEvent)}. Only until the world has
     * ticked twice: a mob that has not let go by then keeps what it has, and
     * when it lets go of it later, that is none of this hand-over's business. Not
     * while the plugin is being switched off either: nothing of it is there
     * any more to hear the mob let go, and a task is refused by then.
     */
    private void handOverOnLettingGo(Mob mob, LivingEntity to) {
        if (!plugin.isEnabled()) {
            return;
        }
        UUID id = mob.getUniqueId();
        handOvers.put(id, to);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> handOvers.remove(id, to), HAND_OVER_TICKS);
    }

    /**
     * Turns an enderman from the camera player onto another target, or onto
     * nobody. It keeps the player it saw looking at it beside its target, and
     * for as long as it has any target at all it teleports after him: handed
     * the body right away, it followed the camera wherever it flew. Without a
     * target it forgets him, and gets the other one after that.
     */
    private void turnEnderman(Enderman enderman, LivingEntity to) {
        enderman.setTarget(null);
        if (to == null || !plugin.isEnabled()) {
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (enderman.isValid() && enderman.getTarget() == null && to.isValid()
                    && !cameraPlayers.contains(to.getUniqueId())) {
                enderman.setTarget(to);
            }
        }, ENDERMAN_FORGETS_TICKS);
    }

    /**
     * Hands the lead of an animal or a boat from one to another, if it is that
     * one who holds it. The body holds on to it while its player flies: in the
     * hand of the camera it would pull the animal off the ground and through
     * the air, and let it fall where the camera is at the end.
     *
     * @param to who gets it, or {@code null} to take it off
     * @return whether it was in that hand and is not any more
     */
    private static boolean handLead(Entity entity, Entity from, Entity to) {
        if (entity instanceof LivingEntity animal) {
            return animal.isLeashed() && from.equals(animal.getLeashHolder()) && animal.setLeashHolder(to);
        }
        return entity instanceof Boat boat && boat.isLeashed() && from.equals(boat.getLeashHolder())
                && boat.setLeashHolder(to);
    }

    /**
     * The game rule {@code entity_drops} of this world. By its key: Spigot and
     * Paper keep the constant for it in different places.
     */
    private static boolean entitiesDrop(World world) {
        GameRule<?> rule = Registry.GAME_RULE.get(NamespacedKey.minecraft("entity_drops"));
        return rule == null || !Boolean.FALSE.equals(world.getGameRuleValue(rule));
    }

    /**
     * Moves a warden's anger at one entity over to another, or lets it go
     * when there is nobody to take it.
     */
    private static void handAnger(Warden warden, Entity from, LivingEntity to) {
        int anger = warden.getAnger(from);
        if (anger <= 0) {
            return;
        }
        warden.clearAnger(from);
        if (to != null) {
            warden.increaseAnger(to, anger);
        }
    }

    /**
     * Sends the hostile mobs around the body after it, as long as
     * {@code body.mob-target} names a mode that does so.
     *
     * <p>Without it the body stands there untouched: no mob picks a mannequin
     * as its target by itself. Only the ones that were already after the player
     * follow his body, and they leave it again as soon as something else
     * catches their eye. With a mode set the body stands in for the player here
     * as well - what would have come for him comes for it, as far as it would
     * have noticed him, see {@link #sightRangeFor(Mob, LivingEntity)}.</p>
     *
     * <p>The target is set again and again, not once: a mob works out its
     * target anew every so often and would drop a target it did not pick
     * itself.</p>
     *
     * @param damageTarget the mannequin that takes the hits, see
     *                     {@link CameraData#getDamageTarget()}
     */
    public void startMobTargeting(Player player, LivingEntity damageTarget) {
        if (!attractsMobs(cameraPlayers.get(player.getUniqueId())) || searchRadius() <= 0.0) {
            return;
        }
        stopMobTargeting(player);
        SessionTask task = new SessionTask() {
            private long ticks;

            @Override
            public void run() {
                if (!cameraPlayers.contains(player.getUniqueId()) || !player.isOnline()
                        || damageTarget.isDead()) {
                    this.cancel();
                    mobTargetTasks.remove(player.getUniqueId(), this);
                    return;
                }
                if (ticks % MOB_TARGET_INTERVAL == 0L) {
                    sendMobsAfterBody(player, damageTarget);
                }
                ticks += TOUCH_INTERVAL;
                hurtByTouch(damageTarget);
            }
        };
        task.runTaskTimer(sessions, player, 0L, TOUCH_INTERVAL);
        mobTargetTasks.put(player.getUniqueId(), task);
    }

    public void stopMobTargeting(Player player) {
        SessionTask task = mobTargetTasks.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }
    }

    /**
     * One pass of {@link #startMobTargeting(Player, LivingEntity)}: the hostile
     * mobs that notice the body and can see it get it as their target.
     *
     * <p>Noticing it is the point of the range: without it every mob around
     * would set off, including the ones standing behind a wall, in a cave below
     * or on the other side of a hill. On top of the range comes the same look a
     * mob takes at a player - eye to eye, without a block in between.</p>
     *
     * <p>A mob that is busy with somebody else keeps the target it has - that
     * fight is not ours to take away. One that is already after the body is
     * left alone too: it is on its way, and losing sight of it on that way is
     * its own business, exactly as it would be while chasing a player. Left out
     * on purpose: the warden, which is blind - it smells and hears the body or
     * the camera player by itself, and {@link #watchWardenAnger()} decides
     * what comes of it -, and a mob whose AI is switched off.</p>
     *
     * <p>Not reached at all: a mob steered by its brain, a hoglin or a piglin.
     * It takes no {@code setTarget}, and a mob without a target has nothing to
     * let go of, see {@link #onMobLettingGo(EntityTargetEvent)}. Such a mob
     * comes to the body only when it picks the camera player by itself, see
     * {@link #onMobTarget(EntityTargetEvent)}.</p>
     */
    private void sendMobsAfterBody(Player player, LivingEntity damageTarget) {
        if (CamVisibility.vanished(player)) {
            return;
        }
        double radius = searchRadius();
        for (Entity entity : damageTarget.getNearbyEntities(radius, radius, radius)) {
            if (!(entity instanceof Mob mob) || !(entity instanceof Enemy) || mob instanceof Warden) {
                continue;
            }
            if (!mob.isAware()) {
                continue;
            }
            LivingEntity current = mob.getTarget();
            if (damageTarget.equals(current)) {
                continue;
            }
            boolean afterPlayer = player.equals(current);
            if (afterPlayer) {
                // Beating on the camera player gains nothing, he takes no
                // damage. Either the body takes his place right below, or the
                // mob is left without a target.
                mob.setTarget(null);
                current = null;
            }
            if (current != null && !current.isDead()) {
                continue;
            }
            if (!afterPlayer && (isPeaceful(mob, player) || overlooks(mob, damageTarget))) {
                continue;
            }
            if (!noticesBody(mob, damageTarget) || !mob.hasLineOfSight(damageTarget)) {
                continue;
            }
            if (mob instanceof Enderman enderman) {
                turnEnderman(enderman, damageTarget);
                continue;
            }
            mob.setTarget(damageTarget);
        }
    }

    /**
     * A slime or a magma cube that touches the body hurts it, as it would the
     * player. The game does that only where one touches a player: after the
     * body, they hopped about on it for good and never did it any harm. The
     * smallest slime harms nobody.
     *
     * <p>A sulfur cube that has swallowed a magma block burns whatever it runs
     * into, but only what it could push - and nothing pushes the body.</p>
     */
    private static void hurtByTouch(LivingEntity body) {
        for (Entity entity : body.getNearbyEntities(1.0, 0.5, 1.0)) {
            if (entity instanceof SulfurCube cube && isHot(cube) && !cube.isDead()
                    && cube.getBoundingBox().overlaps(body.getBoundingBox())) {
                body.damage(HOT_CUBE_DAMAGE, DamageSource.builder(DamageType.SULFUR_CUBE_HOT).build());
                return;
            }
            boolean magmaCube = entity instanceof MagmaCube;
            if (!(entity instanceof AbstractCubeMob cube) || !magmaCube && !(entity instanceof Slime && cube.getSize() > 1)
                    || !cube.hasAI() || cube.isDead()) {
                continue;
            }
            AttributeInstance attack = cube.getAttribute(Attribute.ATTACK_DAMAGE);
            if (attack != null && cube.getBoundingBox().expand(MELEE_REACH, 0.0, MELEE_REACH).overlaps(body.getBoundingBox())
                    && cube.hasLineOfSight(body)) {
                body.damage(attack.getValue() + (magmaCube ? MAGMA_CUBE_BONUS : 0.0),
                        DamageSource.builder(DamageType.MOB_ATTACK).withCausingEntity(cube).withDirectEntity(cube).build());
                // One hit is all it takes, and what else touches it would run
                // into the invulnerability of this one.
                return;
            }
        }
    }

    private static boolean isHot(SulfurCube cube) {
        EntityEquipment equipment = cube.getEquipment();
        return equipment != null && equipment.getItem(EquipmentSlot.BODY).getType() == Material.MAGMA_BLOCK;
    }

    /**
     * Whether this hostile mob would leave a player standing there alone: a
     * zombified piglin nobody has angered, an enderman nobody has looked at, a
     * spider in bright light and a phantom while he has slept well - it goes
     * for those who have not for three days. Sent after the body, a whole
     * horde of zombified piglins would turn on somebody who had done nothing
     * to them.
     */
    private static boolean isPeaceful(Mob mob, Player owner) {
        if (mob instanceof PigZombie piglin) {
            return !piglin.isAngry();
        }
        if (mob instanceof Phantom) {
            return owner.getStatistic(Statistic.TIME_SINCE_REST) < SLEEPLESS_TICKS;
        }
        if (mob instanceof Spider) {
            return mob.getEyeLocation().getBlock().getLightLevel() >= SPIDER_CALM_LIGHT;
        }
        return mob instanceof Enderman;
    }

    /**
     * Whether this hostile mob would not pick a player where the body stands,
     * near as he is: a ghast, a slime and a magma cube take nobody more than
     * four blocks above or below them, and a drowned by day only somebody in
     * the water. Handed the body all the same, a ghast would shoot at it from
     * any height.
     */
    private static boolean overlooks(Mob mob, LivingEntity body) {
        if (mob instanceof Ghast || mob instanceof Slime || mob instanceof MagmaCube) {
            return Math.abs(body.getLocation().getY() - mob.getLocation().getY()) > LEVEL_DISTANCE;
        }
        if (mob instanceof Drowned) {
            World world = mob.getWorld();
            return world.getEnvironment() == World.Environment.NORMAL && !body.isInWater()
                    && isBrightOutside(world.getTime(), world.hasStorm(), world.isThundering());
        }
        return false;
    }

    /**
     * Whether it is day to the mobs, as the game has it: while nobody could
     * sleep. Rain shortens the day a little, and in a thunderstorm there is
     * none.
     *
     * @param time the time of the day, 0 to 23999
     */
    static boolean isBrightOutside(long time, boolean storm, boolean thunder) {
        if (storm && thunder) {
            return false;
        }
        return storm ? time < 12_010L || time > 23_991L : time < 12_542L || time > 23_459L;
    }

    /**
     * Whether mobs go for this body: in the modes of {@code body.mob-target}
     * that hand it over, and not for the one of a player who started from
     * creative mode, whom no mob would touch.
     */
    private boolean attractsMobs(CameraData data) {
        return settings.body().mobTargetMode().attractsMobs() && (data == null || !data.isOutOfHarm());
    }

    /**
     * Whether mobs go for the body of this camera player right now: nor for
     * that of one a vanish plugin hides, whom they would leave alone as well.
     */
    private boolean attractsMobs(UUID owner) {
        Player player = Bukkit.getPlayer(owner);
        return attractsMobs(cameraPlayers.get(owner)) && (player == null || !CamVisibility.vanished(player));
    }

    /**
     * How far the search around the body looks, in blocks. The mode
     * {@code custom} has one range for everybody, {@code vanilla} has to look as
     * far as the mob with the longest reach and sorts the rest out mob by mob.
     */
    private double searchRadius() {
        return settings.body().mobTargetMode() == MobTargetMode.CUSTOM ? settings.body().mobTargetRadius()
                : MAX_MOB_TARGET_RANGE;
    }

    /**
     * How far this mob may notice the body, in blocks.
     *
     * <p>In the mode {@code custom} that is the configured radius, the same one
     * for every mob. In {@code vanilla} it is the range the mob brings with it:
     * its follow range, the 16 blocks of a zombie, the 48 of a blaze. Read off
     * the mob itself and not from a list here, so it fits every mob - the ones
     * a later version adds and the ones another plugin hands a range of its own
     * included.</p>
     *
     * <p>A mob head on the body halves it, the way it halves the distance at
     * which that kind of mob notices a player wearing it.</p>
     *
     * <p>The mode {@code false} never asks: nothing is sent to the body there
     * and nothing is handed over to it either.</p>
     */
    private double sightRangeFor(Mob mob, LivingEntity body) {
        double range = settings.body().mobTargetMode() == MobTargetMode.CUSTOM ? settings.body().mobTargetRadius()
                : vanillaFollowRange(mob);
        if (MobHeads.matches(body.getEquipment(), mob.getType())) {
            range *= MOB_HEAD_SIGHT_FACTOR;
        }
        return range;
    }

    /** The distance at which this mob notices a player, out of its own attributes. */
    private double vanillaFollowRange(Mob mob) {
        AttributeInstance followRange = mob.getAttribute(Attribute.FOLLOW_RANGE);
        return followRange != null ? followRange.getValue() : DEFAULT_FOLLOW_RANGE;
    }

    /** Whether the body stands close enough for this mob to go for it. */
    private boolean noticesBody(Mob mob, LivingEntity body) {
        if (body.isDead() || !mob.getWorld().equals(body.getWorld())) {
            return false;
        }
        if (mob instanceof Phantom && settings.body().mobTargetMode() == MobTargetMode.VANILLA) {
            return phantomNotices(mob, body);
        }
        double range = sightRangeFor(mob, body);
        return range > 0.0 && mob.getLocation().distanceSquared(body.getLocation()) <= range * range;
    }

    /**
     * Whether somebody is close enough for a phantom. It circles high above
     * whom it is after, out of its own range, and looks for him far below but
     * only close by to the sides.
     */
    private static boolean phantomNotices(Mob phantom, LivingEntity target) {
        Location from = phantom.getLocation();
        Location to = target.getLocation();
        return Math.abs(to.getX() - from.getX()) <= PHANTOM_SIDEWAYS
                && Math.abs(to.getZ() - from.getZ()) <= PHANTOM_SIDEWAYS
                && from.distanceSquared(to) <= PHANTOM_REACH * PHANTOM_REACH;
    }

    /**
     * Keeps mobs off the camera player. He takes no damage while his body
     * stands in for him, so a mob after him beats on nothing at all - and one
     * that shoots, a blaze or a ghast, keeps firing at him from far away
     * without ever being able to hit him.
     *
     * <p>In the modes {@code vanilla} and {@code custom} his body takes his
     * place, as long as it stands within the range this mob has, see
     * {@link #sightRangeFor(Mob, LivingEntity)}. Is it further away - the
     * player flies on, his body stays behind - then the mob gets no target
     * rather than one it can never reach.</p>
     *
     * <p>In the mode {@code false} nothing is handed over: whoever takes aim at
     * the camera player loses his target and stays where he is. Otherwise
     * flying past a zombie would be enough to send it off to the body, which is
     * exactly what that mode is meant to prevent. The body itself is refused
     * there as well, so that mode holds even where a mob would pick a mannequin
     * on its own.</p>
     *
     * <p>A mob letting go of its target comes this way too, with no target at
     * all, see {@link #onMobLettingGo(EntityTargetEvent)}.</p>
     *
     * <p>So does an experience orb picking the player it flies to. It is no
     * mob and never gets to the body: it stays where it lies, or flies to the
     * next player around, see {@link #nextNearest}. The
     * server asks only when an orb changes the player it follows; the orbs
     * that were flying to the player already when camera mode started, and
     * what the clients make of an orb that is turned down, are
     * {@link de.elia.cameraplugin.orb.CamOrbGuard}'s business.</p>
     */
    @EventHandler
    public void onMobTarget(EntityTargetEvent event) {
        if (event.getTarget() == null) {
            onMobLettingGo(event);
            return;
        }
        if (!(event.getTarget() instanceof Player player)) {
            // In the mode false the body is nobody's target either, not even of
            // a mob that would go for a mannequin by itself.
            if (isActiveBody(event.getTarget())
                    && (!attractsMobs(cameraPlayers.getBodyOrHitboxOwner(event.getTarget()))
                    || isPetOfHarmless(event.getEntity(), event.getTarget()))) {
                refuse(event);
            }
            return;
        }
        CameraData data = cameraPlayers.get(player.getUniqueId());
        if (data == null) {
            return;
        }
        if (event.getEntity() instanceof Enderman enderman) {
            // Neither handed the body in place of the camera, nor left with
            // the target it has, see turnEnderman.
            LivingEntity body = data.getDamageTarget();
            turnEnderman(enderman, attractsMobs(player.getUniqueId()) && noticesBody(enderman, body) ? body
                    : enderman.getTarget());
            refuse(event);
            return;
        }
        // A side head of a wither takes whom it asked for, whatever target the
        // event is handed; the body it finds by itself. Its middle head asks
        // for a player with a reason of its own.
        boolean sideHead = event.getEntity() instanceof Wither
                && event.getReason() == EntityTargetEvent.TargetReason.CLOSEST_ENTITY;
        if (!sideHead && attractsMobs(player.getUniqueId()) && event.getEntity() instanceof Mob mob
                && noticesBody(mob, data.getDamageTarget()) && !overlooks(mob, data.getDamageTarget())
                && !(mob instanceof Piglin && wearsGold(data.getOriginalInventoryContents()))) {
            event.setTarget(data.getDamageTarget());
            return;
        }
        // One that is after somebody already, the body say, stays after him.
        Player next = event.getReason() == EntityTargetEvent.TargetReason.CLOSEST_PLAYER
                && !(event.getEntity() instanceof Mob mob && mob.getTarget() != null)
                ? nextNearest(event.getEntity(), player) : null;
        if (next != null) {
            event.setTarget(next);
            return;
        }
        // Cancelled rather than handed an empty target: a mob that is already
        // after the body keeps it that way, only the camera player is refused.
        refuse(event);
    }

    /**
     * Whom a mob or an experience orb goes for in place of the camera player
     * it has picked, {@code null} for nobody.
     *
     * <p>The game picks the nearest player and asks only then. Turned down and
     * no more, a camera close to a zombie would keep it off everybody who
     * stands further away from it than the camera, for as long as it hovers
     * there - and in a mob farm the orbs off the player beside it. Whoever is
     * nearer than the camera, the game has passed over by its own rules. One
     * a vanish plugin hides is nobody's target: it has seen only the camera
     * picked, and is not asked again.</p>
     */
    Player nextNearest(Entity seeker, Player camera) {
        if (!camera.getWorld().equals(seeker.getWorld())) {
            return null;
        }
        Location eyes = seeker instanceof Mob mob ? mob.getEyeLocation() : seeker.getLocation();
        double cameraAt = eyes.distanceSquared(camera.getLocation());
        double nearest = Double.MAX_VALUE;
        Player next = null;
        for (Player player : seeker.getWorld().getPlayers()) {
            double distance = eyes.distanceSquared(player.getLocation());
            if (distance >= cameraAt && distance < nearest && !player.isDead()
                    && player.getGameMode() != GameMode.SPECTATOR && !cameraPlayers.contains(player.getUniqueId())
                    && !CamVisibility.vanished(player)
                    && (seeker instanceof Mob mob ? wouldAttack(mob, player)
                    : seeker instanceof ExperienceOrb && distance < ORB_REACH * ORB_REACH)) {
                nearest = distance;
                next = player;
            }
        }
        return next;
    }

    /**
     * Whether this mob would go for that player if he were the nearest: a
     * hostile one that goes for whoever it notices, within its range as the
     * game reckons it, and that sees him. A zombified piglin is after the one
     * who angered it, a creaking goes by who looks at it, and a warden by its
     * anger.
     */
    private boolean wouldAttack(Mob mob, Player player) {
        if (!(mob instanceof Enemy) || mob instanceof PigZombie || mob instanceof Creaking || mob instanceof Warden
                || player.getGameMode() == GameMode.CREATIVE || player.isInvulnerable()
                || isPeaceful(mob, player) || overlooks(mob, player)
                || mob instanceof Piglin && wearsGold(player.getInventory().getContents())) {
            return false;
        }
        if (mob instanceof Phantom && !phantomNotices(mob, player)) {
            return false;
        }
        double range = Math.max((mob instanceof Phantom ? PHANTOM_REACH : vanillaFollowRange(mob))
                * MobGaze.visibility(player, mob, false), MobGaze.MIN_NOTICE_RANGE);
        return mob.getLocation().distanceSquared(player.getLocation()) <= range * range && mob.hasLineOfSight(player);
    }

    /** Whether the armour among all he carries keeps the piglins calm: gold, as the game has it. */
    private static boolean wearsGold(ItemStack[] contents) {
        for (ItemStack piece : Arrays.copyOfRange(contents, FIRST_ARMOR_SLOT, FIRST_ARMOR_SLOT + 4)) {
            if (piece != null && Tag.ITEMS_PIGLIN_SAFE_ARMOR.isTagged(piece.getType())) {
                return true;
            }
        }
        return false;
    }

    /**
     * A mob letting go of its target: whom it is handed instead, or whether it
     * keeps the one it has.
     *
     * <p>That is the one way the API leaves to steer a mob that is steered by
     * its brain. It lets go of a target in its own tick, and the server asks
     * the plugins first: a target set on the event goes straight into the
     * mob's memory, a cancelled event leaves it the target it has.</p>
     *
     * <ul>
     * <li>A mob noted down by {@link #handOverOnLettingGo(Mob, LivingEntity)}
     * is handed whom it was noted down for.</li>
     * <li>A mob letting go of a camera player is handed his body, in the modes
     * that hand it over and as far as it notices it. That is a mob that did
     * not let go of him in the creative tick at the start, or a creaking: his
     * gaze wakes it up, and the game makes him its target by itself, without
     * an event to turn that.</li>
     * <li>Piglins, piglin brutes and creakings go for players only, by their
     * own rules, and would let go of a body handed to them in the very next
     * tick. They keep it here as long as they notice it and see it - the body
     * stands in for the player, and they would have kept him. A piglin still
     * runs from a zombified piglin or a zoglin close by, as it would while
     * after him, and turns on whoever hits it, see {@link #turnsOnAnother}.</li>
     * <li>An enderman after the body lets go of it where the camera looks at
     * it once more and away again. It keeps the body as well - but by day
     * under the open sky, where it lets go of players, too.</li>
     * </ul>
     *
     * <p>The warden is left out: what it goes for follows its anger, see
     * {@link #watchWardenAnger()}.</p>
     */
    private void onMobLettingGo(EntityTargetEvent event) {
        LivingEntity next = handOvers.get(event.getEntity().getUniqueId());
        if (next != null) {
            if (next.isValid()) {
                event.setTarget(next);
            }
            return;
        }
        if (!(event.getEntity() instanceof Mob mob) || mob instanceof Warden) {
            return;
        }
        LivingEntity current = mob.getTarget();
        if (mob instanceof PiglinAbstract && current instanceof Player player && keepsNext(mob, player)) {
            event.setCancelled(true);
            return;
        }
        if (!settings.body().mobTargetMode().attractsMobs()) {
            return;
        }
        if (current instanceof Player player) {
            CameraData data = cameraPlayers.get(player.getUniqueId());
            if (data != null && attractsMobs(player.getUniqueId()) && noticesBody(mob, data.getDamageTarget())) {
                event.setTarget(data.getDamageTarget());
            }
        } else if (keepsBody(mob, current)) {
            event.setCancelled(true);
        }
    }

    /**
     * Whether a mob letting go of this target keeps it after all, see
     * {@link #onMobLettingGo(EntityTargetEvent)}: a piglin, a piglin brute, a
     * creaking or an enderman, and the target a body it notices and sees.
     */
    private boolean keepsBody(Mob mob, LivingEntity target) {
        boolean keeps = mob instanceof PiglinAbstract || mob instanceof Creaking
                || mob instanceof Enderman && !isInTheSun(mob);
        if (!keeps || target == null || !isActiveBody(target)
                || !noticesBody(mob, target) || !mob.hasLineOfSight(target) || turnsOnAnother(mob, target)) {
            return false;
        }
        return !(mob instanceof Piglin piglin) || !nearZombified(piglin);
    }

    /** Whether it is day to this mob, and nothing but the sky above it. */
    private static boolean isInTheSun(Mob mob) {
        World world = mob.getWorld();
        return world.getEnvironment() == World.Environment.NORMAL
                && isBrightOutside(world.getTime(), world.hasStorm(), world.isThundering())
                && mob.getEyeLocation().getBlock().getLightFromSky() == FULL_SKY_LIGHT;
    }

    /**
     * Whether a piglin or a piglin brute letting go of this player keeps him:
     * it was handed him by {@link #nextNearest}, and lets go of him in the
     * next tick, as the nearest player it finds is the camera still. It would
     * be handed him again right after, and so on, with a grunt each time.
     */
    private boolean keepsNext(Mob mob, Player target) {
        if (cameraPlayers.contains(target.getUniqueId()) || mob instanceof Piglin piglin && nearZombified(piglin)
                || turnsOnAnother(mob, target)) {
            return false;
        }
        for (UUID id : cameraPlayers.ids()) {
            Player camera = Bukkit.getPlayer(id);
            if (camera != null && camera.getWorld().equals(mob.getWorld()) && wouldAttack(mob, camera)
                    && target.equals(nextNearest(mob, camera))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a piglin or a piglin brute lets go of its target because it is
     * angry at somebody else, who hit it say: him it goes for first, and
     * letting go is its only way there. Held on to its target, it would take
     * the beating without fighting back. Only somebody the game would have it
     * go for: at anybody else it would let go in every tick, and be handed the
     * same target again.
     */
    private boolean turnsOnAnother(Mob mob, LivingEntity target) {
        UUID angryAt = mob instanceof PiglinAbstract ? mob.getMemory(MemoryKey.ANGRY_AT) : null;
        if (angryAt == null || angryAt.equals(target.getUniqueId()) || cameraPlayers.contains(angryAt)
                || !(Bukkit.getEntity(angryAt) instanceof LivingEntity other) || other.isDead()
                || other.isInvulnerable() || !other.getWorld().equals(mob.getWorld())) {
            return false;
        }
        double range = vanillaFollowRange(mob);
        if (other instanceof Player player) {
            if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
                return false;
            }
            range = Math.max(range * MobGaze.visibility(player, mob, false), MobGaze.MIN_NOTICE_RANGE);
        }
        return mob.getLocation().distanceSquared(other.getLocation()) <= range * range;
    }

    /**
     * Whether a zombified piglin or a zoglin stands close enough to make this
     * piglin run from it - one it can see, as with the game's own check.
     */
    private static boolean nearZombified(Piglin piglin) {
        double distance = PIGLIN_FLEE_DISTANCE;
        for (Entity entity : piglin.getNearbyEntities(distance, distance, distance)) {
            if ((entity instanceof PigZombie || entity instanceof Zoglin)
                    && piglin.getLocation().distanceSquared(entity.getLocation()) < distance * distance
                    && piglin.hasLineOfSight(entity)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Keeps wardens to {@code body.mob-target} as well.
     *
     * <p>A warden is not steered by a target: it goes for whoever it is
     * angriest at, and no target event comes along while it picks. What makes
     * it angry is what it smells and hears, and it smells the body like
     * anybody else - left to itself it would go for it in every mode.
     * Paper announces every rise of that anger, and that is where it is
     * steered, after the same rules as {@link #onMobTarget(EntityTargetEvent)}:
     * the camera player makes no warden angry, the body only in the modes
     * that hand it over, and there what the warden noticed of the camera
     * player goes to his body, as far as its range reaches.</p>
     *
     * <p>Looked up at runtime, like the other events only Paper has. Spigot
     * announces nothing of the kind, there a warden keeps to its own rules
     * while camera mode runs. Its anger is moved over when camera mode starts
     * and ends all the same, see {@link #turnMobsFromPlayer}.</p>
     */
    public void watchWardenAnger() {
        Class<? extends Event> angerEvent;
        Method target;
        Method oldAnger;
        Method newAnger;
        try {
            angerEvent = Class.forName(PAPER_WARDEN_ANGER).asSubclass(Event.class);
            target = angerEvent.getMethod("getTarget");
            oldAnger = angerEvent.getMethod("getOldAnger");
            newAnger = angerEvent.getMethod("getNewAnger");
        } catch (ClassNotFoundException | NoSuchMethodException | ClassCastException ex) {
            return;
        }
        plugin.getServer().getPluginManager().registerEvent(angerEvent, new Listener() {
        }, EventPriority.NORMAL, (listener, event) -> {
            if (!angerEvent.isInstance(event)) {
                return;
            }
            try {
                if (((EntityEvent) event).getEntity() instanceof Warden warden
                        && keepsAngerOff(warden, (Entity) target.invoke(event),
                        (Integer) newAnger.invoke(event) - (Integer) oldAnger.invoke(event))) {
                    ((Cancellable) event).setCancelled(true);
                }
            } catch (ReflectiveOperationException ex) {
                throw new EventException(ex);
            }
        }, plugin, true);
    }

    /**
     * Whether a warden must not get angrier at this entity. When it is a
     * camera player whose body the warden would notice, the anger goes to the
     * body instead.
     *
     * @param increase how much angrier the warden is about to get
     */
    private boolean keepsAngerOff(Warden warden, Entity target, int increase) {
        if (isActiveBody(target)) {
            return !attractsMobs(cameraPlayers.getBodyOrHitboxOwner(target));
        }
        if (!(target instanceof Player player)) {
            return false;
        }
        CameraData data = cameraPlayers.get(player.getUniqueId());
        if (data == null) {
            return false;
        }
        LivingEntity body = data.getDamageTarget();
        if (attractsMobs(player.getUniqueId()) && increase > 0 && noticesBody(warden, body)) {
            warden.increaseAnger(body, increase);
        }
        return true;
    }

    /**
     * A pet that lost its owner out of sight comes back to his side by a
     * teleport - and took the camera for him, as it does no spectator: it
     * went along wherever the camera flew low over the ground, and stayed
     * behind there once the player was back at his body, out of its reach.
     * It stays with the body. A teleport of a command or another plugin,
     * which ends anywhere, is left alone.
     */
    @EventHandler(ignoreCancelled = true)
    public void onPetFollows(EntityTeleportEvent event) {
        if (!cameraPlayers.isEmpty() && event.getTo() != null && event.getEntity() instanceof Tameable pet
                && pet.getOwner() instanceof Player owner && cameraPlayers.contains(owner.getUniqueId())
                && owner.getWorld().equals(event.getTo().getWorld())
                && owner.getLocation().distanceSquared(event.getTo()) <= PET_REACH * PET_REACH) {
            event.setCancelled(true);
        }
    }

    /** Whether the entity is the body or the hitbox of a player in camera mode right now. */
    private boolean isActiveBody(Entity entity) {
        UUID owner = cameraPlayers.getBodyOrHitboxOwner(entity);
        return owner != null && cameraPlayers.contains(owner);
    }

    /**
     * Whether this is the wolf of a player the game does not let hurt the one
     * whose body this is, because PvP is off or by their team. It goes for
     * nobody its owner may not hurt - but the body is no player to the game,
     * and the arrow of its owner that did nothing to it set the wolf on it.
     */
    private boolean isPetOfHarmless(Entity mob, Entity body) {
        Player owner = Bukkit.getPlayer(cameraPlayers.getBodyOrHitboxOwner(body));
        return owner != null && mob instanceof Tameable pet && pet.getOwner() instanceof Player master
                && !master.equals(owner) && !noCollisionTeam.mayHurt(master, owner, body.getWorld());
    }

    /** Leaves the mob without the target it was about to take. */
    private static void refuse(EntityTargetEvent event) {
        event.setCancelled(true);
        event.setTarget(null);
    }
}
