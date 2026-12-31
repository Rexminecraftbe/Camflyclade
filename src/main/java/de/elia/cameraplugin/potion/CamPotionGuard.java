package de.elia.cameraplugin.potion;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.CameraPlayers;
import de.elia.cameraplugin.session.EndReason;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.SpectralArrow;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Effects in camera mode: potions pass the camera player by, and what reaches
 * his body is passed on to him.
 */
public final class CamPotionGuard implements Listener {

    /** Paper's event before an elder guardian appears to a player. */
    private static final String PAPER_ELDER_GUARDIAN = "io.papermc.paper.event.entity.ElderGuardianAppearanceEvent";

    /** How much of a potion's time an arrow dipped into it holds. */
    private static final double TIPPED_ARROW_SCALE = 0.125;

    /** The share of the hearts of a drunk potion that a cloud heals each time it reaches somebody. */
    private static final double CLOUD_HEALING = 0.5;

    private final CameraPlugin plugin;
    private final Messages messages;
    private final CameraPlayers cameraPlayers;

    public CamPotionGuard(CameraPlugin plugin) {
        this.plugin = plugin;
        this.messages = plugin.getMessages();
        this.cameraPlayers = plugin.getCameraPlayers();
    }

    /**
     * Keeps the ghost of an elder guardian off the screen of the camera
     * player, where the server has Paper's event for it. The guardian shows it
     * to everybody around it whose mining fatigue runs out within the minute -
     * and the camera gets none, see {@link #onCameraPlayerEffect}, so it came
     * with its scream every minute, from every guardian of the monument.
     */
    public void register() {
        Class<? extends Event> appearance;
        Method affected;
        try {
            appearance = Class.forName(PAPER_ELDER_GUARDIAN).asSubclass(Event.class);
            affected = appearance.getMethod("getAffectedPlayer");
        } catch (ClassNotFoundException | NoSuchMethodException | ClassCastException ex) {
            return;
        }
        plugin.getServer().getPluginManager().registerEvent(appearance, this, EventPriority.HIGHEST, (listener, event) -> {
            if (!appearance.isInstance(event)) {
                return;
            }
            try {
                if (cameraPlayers.contains(((Player) affected.invoke(event)).getUniqueId())) {
                    ((Cancellable) event).setCancelled(true);
                }
            } catch (ReflectiveOperationException ex) {
                throw new EventException(ex);
            }
        }, plugin, true);
    }

    /**
     * An effect on the body ends camera mode, and the effect itself goes on to
     * the player - his body caught it for him, but it is still meant for him.
     *
     * <p>Which effect it was is what the message says. He notices the effect
     * anyway, it is on him a moment later; what he would otherwise be missing
     * is the reason he was put back into his body, the way
     * {@code body-attacked} and {@code body-moved} give him theirs.</p>
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBodyPotionEffect(EntityPotionEffectEvent event) {
        Entity entity = event.getEntity();
        UUID ownerUUID = cameraPlayers.getBodyOrHitboxOwner(entity);

        if (ownerUUID == null) return;

        if (event.getNewEffect() == null) {
            // An effect taken off, not one that hit: /effect clear on the
            // body, or the body being cleared away, whose effects go with it.
            // That ended camera mode as well, "hit by the effect
            // invisibility" - the one that keeps the mannequin standing in
            // the armour stand out of sight, which is to stay on it.
            event.setCancelled(true);
            return;
        }

        Player owner = Bukkit.getPlayer(ownerUUID);
        if (owner != null) {
            plugin.exitCameraMode(owner, EndReason.BODY);
            // After the exit: it takes off the invisibility and the night
            // vision of camera mode, and would take the same effect from the
            // body along with them.
            owner.addPotionEffect(event.getNewEffect());
            // After the exit, like the message about a hit on the body: first
            // he is back in his body, then he reads why.
            messages.sendMessage(owner, "body-got-effect", "{effect}",
                    messages.getName("effect-names", event.getModifiedType().getKey()));
        }

        event.setCancelled(true);
    }

    /**
     * Passes the effects of a tipped arrow that hit the body on to its
     * player, or the glowing of a spectral one. The body takes no damage, so
     * the arrow hands them to nobody by itself. An arrow made out of a potion
     * holds its effects for an eighth of the time, as in the game.
     *
     * <p>Called by {@link de.elia.cameraplugin.mirrordamage.DamageMirror} once
     * the hit counts, and not as soon as the arrow touches the body: a hit a
     * protected region turned away left the camera running and the player
     * poisoned all the same.</p>
     *
     * @param harming whether an arrow of harming does its damage as well: not
     *                while {@code mirror-damage.damage-mode} says what a hit
     *                costs
     */
    public static void passOnArrowEffects(Entity damager, Player player, boolean harming) {
        if (damager instanceof SpectralArrow spectral) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, spectral.getGlowingTicks(), 0));
            return;
        }
        if (!(damager instanceof Arrow arrow)) {
            return;
        }
        double scale = arrow.getItem().getType() == Material.TIPPED_ARROW ? TIPPED_ARROW_SCALE : 1.0;
        var base = arrow.getBasePotionType();
        if (base != null) {
            base.getPotionEffects().forEach(effect -> passOn(effect, scale, player, harming));
        }
        var custom = arrow.getCustomEffects();
        if (custom != null) {
            custom.forEach(effect -> passOn(effect, scale, player, harming));
        }
    }

    private static void passOn(PotionEffect effect, double scale, Player player, boolean harming) {
        if (harming || !PotionEffectType.INSTANT_DAMAGE.equals(effect.getType())) {
            player.addPotionEffect(lasting(effect, scale), true);
        }
    }

    /** The same effect for this share of its time; one without an end stays without. */
    private static PotionEffect lasting(PotionEffect effect, double scale) {
        return effect.isInfinite() ? effect : new PotionEffect(effect.getType(),
                scaledTicks(effect.getDuration(), scale), effect.getAmplifier(),
                effect.isAmbient(), effect.hasParticles(), effect.hasIcon());
    }

    /** A time in ticks for this share of it, rounded the way the game does: down, and a tick at least. */
    static int scaledTicks(int ticks, double scale) {
        return Math.max(1, (int) Math.floor(ticks * scale));
    }

    /**
     * What a splash of instant health heals from this far away: the game cuts
     * down the hearts, not the time, which is a single tick.
     */
    static int splashHealing(int amplifier, double intensity) {
        return (int) (intensity * (4 << amplifier) + 0.5);
    }

    /** Heals the player by so much, as a potion does. */
    private static void heal(Player player, int amount) {
        if (amount <= 0 || player.isDead()) {
            return;
        }
        EntityRegainHealthEvent event = new EntityRegainHealthEvent(player, amount,
                EntityRegainHealthEvent.RegainReason.MAGIC);
        Bukkit.getPluginManager().callEvent(event);
        AttributeInstance most = player.getAttribute(Attribute.MAX_HEALTH);
        if (!event.isCancelled() && most != null) {
            player.setHealth(Math.min(most.getValue(), player.getHealth() + event.getAmount()));
        }
    }

    /**
     * Transfer potion effects from splash potions that hit the camera body.
     *
     * <p>The camera player himself is taken out of the cloud beforehand. A
     * thrown potion reaches him as little as a swing does while his body
     * stands in for him - and the body is the one thing a potion can still
     * find of him: it wets the mannequin, and from there the effect is passed
     * on to him like everything else his body is met with. An armour stand
     * does not take potions at all, the mannequin standing in it does.</p>
     *
     * <p>Last of all, and only for a throw that still counts: what a
     * protection plugin turns away - the whole throw, or the body by an
     * intensity of zero - does not reach him through his body either.</p>
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPotionSplash(PotionSplashEvent event) {
        // Over a copy: taking somebody out of the cloud removes him from the
        // very collection this loop walks.
        for (LivingEntity entity : new ArrayList<>(event.getAffectedEntities())) {
            if (entity instanceof Player camPlayer
                    && cameraPlayers.contains(camPlayer.getUniqueId())) {
                // Intensity zero is how the API says "not affected": he is
                // dropped from the list the potion works through.
                event.setIntensity(entity, 0.0);
                continue;
            }
            UUID owner = cameraPlayers.getBodyOrHitboxOwner(entity);
            if (owner == null) continue;
            Player player = Bukkit.getPlayer(owner);
            if (player == null) continue;
            double intensity = event.getIntensity(entity);
            for (PotionEffect effect : event.getPotion().getEffects()) {
                if (effect.getType().equals(PotionEffectType.INSTANT_HEALTH)) {
                    heal(player, splashHealing(effect.getAmplifier(), intensity));
                    continue;
                }
                int duration = (int) Math.round(effect.getDuration() * intensity);
                PotionEffect applied = new PotionEffect(
                        effect.getType(), duration, effect.getAmplifier(),
                        effect.isAmbient(), effect.hasParticles(), effect.hasIcon());
                player.addPotionEffect(applied, true);
            }
        }
    }

    /**
     * The same for the cloud a lingering potion leaves lying: it does not
     * touch the camera player either.
     *
     * <p>A cloud is not one throw but a question asked over and over, about
     * once a second for as long as it lies there, so he is taken out of every
     * single one of those rounds. What it does find of him is his body: the
     * mannequin takes the effect, and from there it reaches him and ends
     * camera mode - the same way it does when a potion is thrown at the body.
     * Dragon's breath works through the same cloud and is covered with it.</p>
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAreaEffectCloudApply(AreaEffectCloudApplyEvent event) {
        // The list of this event is meant to be changed; taking somebody out
        // of it is how the API says he is spared.
        event.getAffectedEntities().removeIf(entity -> entity instanceof Player player
                && cameraPlayers.contains(player.getUniqueId()));
        // Healing is over at once and never becomes an effect of the
        // mannequin, see onBodyPotionEffect: it is handed on by hand.
        for (LivingEntity entity : event.getAffectedEntities()) {
            UUID owner = cameraPlayers.getBodyOrHitboxOwner(entity);
            Player player = owner == null ? null : Bukkit.getPlayer(owner);
            if (player == null) {
                continue;
            }
            for (PotionEffect effect : effectsOf(event.getEntity())) {
                if (effect.getType().equals(PotionEffectType.INSTANT_HEALTH)) {
                    heal(player, splashHealing(effect.getAmplifier(), CLOUD_HEALING));
                }
            }
        }
    }

    /** What the cloud of a lingering potion does: the effects of its potion, and those put on top. */
    private static List<PotionEffect> effectsOf(AreaEffectCloud cloud) {
        List<PotionEffect> effects = new ArrayList<>(cloud.getCustomEffects());
        if (cloud.getBasePotionType() != null) {
            effects.addAll(cloud.getBasePotionType().getPotionEffects());
        }
        return effects;
    }

    /**
     * What the world hands to the players around it gives nothing to the
     * camera: a beacon, a conduit, the warden, the sculk shrieker, the elder
     * guardian, the wither rose and the gas over potent sulfur.
     *
     * <p>All of them hand their effect to every player in their reach, and
     * the camera is one to the game. With regeneration camera mode healed: fly
     * to the beacon, wait, and be back at the body with full hearts. Whatever
     * else it gives, strength or resistance, he took along to his body - and
     * the same went for the darkness of a warden or a shrieker the camera flew
     * past, the mining fatigue of an elder guardian in its monument and the
     * wither of a wither rose it flew through. His body is no player and gets
     * nothing either, as it stands where he stood.</p>
     *
     * <p>The elder guardian hands its effect out as an attack. A real attack
     * never reaches the camera - every hit on it is turned away, and whatever
     * the hit on his body brings comes once camera mode is over -, so whatever
     * comes as one while camera mode runs is the elder guardian's.</p>
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCameraPlayerEffect(EntityPotionEffectEvent event) {
        PotionEffect effect = event.getNewEffect();
        if (effect != null && (FROM_THE_WORLD.contains(event.getCause()) || isSulfurGas(effect, event.getCause()))
                && event.getEntity() instanceof Player player && cameraPlayers.contains(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /**
     * Somebody takes his invisibility off the camera player: a vanish plugin
     * he shows himself again with, say, the one it gave him before camera
     * mode. It finds that of the camera, his own is paused - and came back
     * afterwards, to keep him invisible for good. So an endless one goes as
     * well; one that runs out by itself, from a potion, stays his.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInvisibilityTaken(EntityPotionEffectEvent event) {
        if (event.getNewEffect() != null || !PotionEffectType.INVISIBILITY.equals(event.getModifiedType())) {
            return;
        }
        CameraData data = cameraPlayers.get(event.getEntity().getUniqueId());
        if (data != null && data.getPausedEffects().removeIf(effect ->
                PotionEffectType.INVISIBILITY.equals(effect.getType()) && isEndless(effect.getDuration()))) {
            // Not after a crash either.
            plugin.getCrashGuard().save((Player) event.getEntity(), data);
        }
    }

    /** Whether an effect of this duration lasts for good: without an end, or the longest there is, which plugins give. */
    static boolean isEndless(int duration) {
        return duration == PotionEffect.INFINITE_DURATION || duration > Integer.MAX_VALUE / 2;
    }

    /**
     * The nausea of the gas over potent sulfur, which the server hands out
     * without a cause of its own. A plugin and a command have theirs.
     */
    private static boolean isSulfurGas(PotionEffect effect, EntityPotionEffectEvent.Cause cause) {
        return cause == EntityPotionEffectEvent.Cause.UNKNOWN && PotionEffectType.NAUSEA.equals(effect.getType());
    }

    /** The causes of what the world hands out to the players around it, see {@link #onCameraPlayerEffect}. */
    private static final Set<EntityPotionEffectEvent.Cause> FROM_THE_WORLD = EnumSet.of(
            EntityPotionEffectEvent.Cause.BEACON,
            EntityPotionEffectEvent.Cause.CONDUIT,
            EntityPotionEffectEvent.Cause.WARDEN,
            EntityPotionEffectEvent.Cause.ATTACK,
            EntityPotionEffectEvent.Cause.WITHER_ROSE);
}
