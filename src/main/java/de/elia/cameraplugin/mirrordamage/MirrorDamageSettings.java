package de.elia.cameraplugin.mirrordamage;

import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.ConfigReader;

import java.util.Locale;

/**
 * The section {@code mirror-damage} of the config file: what of a hit on
 * the body reaches the player, and how. See {@link de.elia.cameraplugin.config.CamSettings#mirrorDamage()}.
 */
public final class MirrorDamageSettings {

    /**
     * The least hearts a hit in the damage mode "custom" may cost. Until the
     * seventh tidying up 0 was allowed as well, which said the same as the
     * mode "false"; the updater turns such a file into that mode.
     */
    public static final double MIN_CUSTOM_HEARTS = 0.1;

    /**
     * The least durability points a hit in the armour mode "custom" may cost,
     * for the same reason as {@link #MIN_CUSTOM_HEARTS}.
     */
    public static final int MIN_CUSTOM_ARMOR_DAMAGE = 1;
    /** The most of them: far more than any armour has, and Unbreaking rolls for each point. */
    public static final int MAX_CUSTOM_ARMOR_DAMAGE = 10_000;

    /** Hearts per hit in the damage mode "custom". */
    public static final String HEARTS = "mirror-damage.custom-damage-hearts";

    /** Durability points per hit in the armour mode "custom". */
    public static final String ARMOR_DAMAGE = "mirror-damage.custom-armor-damage";

    // Damage transfer settings
    private DamageMode damageMode;
    /** How hard the transferred hit wears down the player's armour. */
    private ArmorDamageMode armorDamageMode;
    /** Durability points per hit in the armour mode "custom". */
    private int customArmorDamage;
    /** Whether the player's armour still takes its share off the damage. */
    private boolean damageCountsArmor;
    /** Whether the transferred hit pushes the player back. */
    private boolean mirrorKnockback;
    /** Whether every transferred hit reports its numbers, for measuring. */
    private boolean mirrorDebug;
    private double customDamageHearts;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public MirrorDamageSettings(ConfigReader config) {
        mirrorKnockback = config.getBoolean("mirror-damage.knockback", true);
        // Only for measuring, so left out of config.yml on purpose: whoever
        // needs it adds "debug: true" under mirror-damage by hand. That is
        // why it is one of the UNLISTED_KEYS.
        mirrorDebug = config.getBoolean("mirror-damage.debug", false);
        String mode = config.getChoice("mirror-damage.damage-mode", "mirror", "mirror", "custom", "false")
                .toLowerCase(Locale.ROOT);
        damageMode = switch (mode) {
            case "custom" -> DamageMode.CUSTOM;
            case "false" -> DamageMode.OFF;
            default -> DamageMode.MIRROR;
        };
        // An old file the updater could not change keeps its 0, which said
        // what the mode "false" says.
        if (config.oldZero(HEARTS, CamSettings.SLIMMER)) {
            customDamageHearts = 0.5;
            if (damageMode == DamageMode.CUSTOM) {
                damageMode = DamageMode.OFF;
            }
        } else {
            customDamageHearts = config.getDouble(HEARTS, 0.5, MIN_CUSTOM_HEARTS);
        }
        damageCountsArmor = config.getBoolean("mirror-damage.damage-counts-armor", true);
        String armorMode = config.getChoice("mirror-damage.damage-armor-mode", "mirror", "mirror", "custom", "false")
                .toLowerCase(Locale.ROOT);
        armorDamageMode = switch (armorMode) {
            case "custom" -> ArmorDamageMode.CUSTOM;
            case "false" -> ArmorDamageMode.OFF;
            default -> ArmorDamageMode.MIRROR;
        };
        if (config.oldZero(ARMOR_DAMAGE, CamSettings.SLIMMER)) {
            customArmorDamage = 1;
            if (armorDamageMode == ArmorDamageMode.CUSTOM) {
                armorDamageMode = ArmorDamageMode.OFF;
            }
        } else {
            customArmorDamage = config.getInt(ARMOR_DAMAGE, 1, MIN_CUSTOM_ARMOR_DAMAGE, MAX_CUSTOM_ARMOR_DAMAGE);
        }
    }

    public DamageMode damageMode() {
        return damageMode;
    }

    public ArmorDamageMode armorDamageMode() {
        return armorDamageMode;
    }

    public int customArmorDamage() {
        return customArmorDamage;
    }

    public boolean damageCountsArmor() {
        return damageCountsArmor;
    }

    public boolean knockback() {
        return mirrorKnockback;
    }

    public boolean debug() {
        return mirrorDebug;
    }

    public double customDamageHearts() {
        return customDamageHearts;
    }
}
