package de.elia.cameraplugin.session;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Gives a player back the effects camera mode paused, together with the
 * hearts they stood for.
 *
 * <p>Taking an effect off and putting it on again is not quite a pause. Two of
 * them come back different from how they went:</p>
 * <ul>
 *     <li>Absorption fills its yellow hearts up again when it is put on, to
 *     what its level gives, however many of them had been used up. Without
 *     this {@code /cam} twice would be a free refill.</li>
 *     <li>Health boost takes the health above the normal maximum with it when
 *     it goes, and comes back with the extra hearts empty.</li>
 * </ul>
 *
 * <p>Both are set back to how they stood when camera mode began - never
 * lower than they are now, so whatever reached the player while the effects
 * were paused counts, an absorption arrow say or a heal.</p>
 *
 * <p>What he wears may have hearts of its own as well, an item with the
 * attribute {@code max_health}. They go and come back like those of health
 * boost, see {@link #giveBackHeartsOfGear}.</p>
 */
public final class PausedEffects {

    /** How long the hearts of his gear wait for a tick of his at most, in ticks. */
    private static final int MAX_WAIT_TICKS = 20;

    private PausedEffects() {
    }

    /**
     * Lends the body those of the paused effects that keep harm off a player
     * where he stands: under water, near a conduit say, and in fire. Without
     * them it drowned in his place where he never would have. The other ones
     * count once a hit on the body is passed on to him, with all of his own
     * effects back on. His time stands still meanwhile, so theirs does not
     * run out either.
     *
     * @param body the entity that takes the hits for him
     */
    static void protectBody(LivingEntity body, Collection<PotionEffect> effects) {
        for (PotionEffect effect : effects) {
            PotionEffectType type = effect.getType();
            if (type.equals(PotionEffectType.WATER_BREATHING) || type.equals(PotionEffectType.CONDUIT_POWER)
                    || type.equals(PotionEffectType.BREATH_OF_THE_NAUTILUS)
                    || type.equals(PotionEffectType.FIRE_RESISTANCE)) {
                body.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, effect.getAmplifier(),
                        false, false, false));
            }
        }
    }

    /**
     * Puts the paused effects back on the player, and the hearts with them.
     *
     * @param health     his health when camera mode began, or {@code null} to
     *                   leave it as the effects make it
     * @param absorption his absorption when camera mode began, or
     *                   {@code null} to leave it as the effects make it
     */
    public static void giveBack(Player player, Collection<PotionEffect> effects, Double health, Double absorption) {
        // Read before the effects come back: absorption fills up as it does.
        double absorptionBefore = player.getAbsorptionAmount();
        for (PotionEffect effect : effects) {
            for (PotionEffect layer : layers(effect)) {
                player.addPotionEffect(layer);
            }
        }
        if (player.isDead()) {
            // Dying: there is nothing to give back to.
            return;
        }
        if (absorption != null && contains(effects, PotionEffectType.ABSORPTION)) {
            player.setAbsorptionAmount(Math.max(0.0, Math.max(absorptionBefore, absorption)));
        }
        if (health != null && contains(effects, PotionEffectType.HEALTH_BOOST)) {
            AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
            double wanted = max == null ? health : Math.min(health, max.getValue());
            if (player.getHealth() < wanted) {
                player.setHealth(wanted);
            }
        }
    }

    /**
     * The health he is to have once his things are back: what he has as the
     * camera, and with it what the camera could not have - all above its own
     * maximum when camera mode began. What he lost while flying stays lost.
     *
     * @param atStart his health when camera mode began
     */
    static double healthWithGear(Player player, double atStart) {
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        return player.getHealth() + (max == null ? 0.0 : Math.max(0.0, atStart - max.getValue()));
    }

    /**
     * Gives him back the hearts that came with his gear. The game took them
     * the moment camera mode took his things, and lets nobody have more than
     * his maximum - which grows again only in the tick after his things have
     * come back. So it waits for that tick, and no longer: a hit on the body
     * lands on him one tick later, see {@code DamageMirror}, and is to meet
     * all of them.
     *
     * @param health the health he is to have, see {@link #healthWithGear}
     */
    static void giveBackHeartsOfGear(CameraPlugin plugin, Player player, double health) {
        double had = player.getHealth();
        if (player.isDead() || had >= health) {
            return;
        }
        int restoredAt = player.getTicksLived();
        new BukkitRunnable() {
            private int waited = 0;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead() || plugin.isInCameraMode(player)) {
                    cancel();
                    return;
                }
                if (player.getTicksLived() == restoredAt && ++waited < MAX_WAIT_TICKS) {
                    return;
                }
                cancel();
                AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
                double lost = Math.max(0.0, had - player.getHealth());
                double wanted = max == null ? health : Math.min(health, max.getValue());
                if (player.getHealth() < wanted - lost) {
                    player.setHealth(wanted - lost);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    /**
     * An effect with those hidden under it, the lowest first: a weaker one
     * that lasts longer waits under a stronger one and goes on once that is
     * over. Put on alone, the stronger one comes back without them; put on
     * from the bottom up, the server hides them again by itself. Only Paper
     * knows them, and only under a name of its own - but writes them out with
     * the effect, for the crash file as well.
     */
    static List<PotionEffect> layers(PotionEffect effect) {
        List<PotionEffect> layers = new ArrayList<>();
        PotionEffect next = effect;
        while (next != null) {
            layers.add(0, next);
            next = next.serialize().get("hidden_effect") instanceof PotionEffect hidden ? hidden : null;
        }
        return layers;
    }

    private static boolean contains(Collection<PotionEffect> effects, PotionEffectType type) {
        for (PotionEffect effect : effects) {
            if (effect.getType().equals(type)) {
                return true;
            }
        }
        return false;
    }
}
