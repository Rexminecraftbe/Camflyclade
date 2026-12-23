package de.elia.cameraplugin.mirrordamage;

import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.tag.DamageTypeTags;

/**
 * Harm from the world around the body that would do nothing to the player
 * where it stands: it does nothing to the body either.
 *
 * <p>The game asks some of it of players alone - the game rules for damage,
 * and whether he may fly, which spares him every fall - and never of a
 * mannequin or an armour stand. The rest it asks of the one who is hurt: his
 * leather keeps the frost off, his Frost Walker the hot ground and his fire
 * resistance the fire. The mannequin has all of that from him and never gets
 * here with such harm, see {@code PausedEffects#protectBody}, but the armour
 * stand around it has none of it.</p>
 */
final class HarmlessHits {

    private HarmlessHits() {
    }

    /**
     * @param type    what the body is hurt by
     * @param world   where it stands
     * @param standIn the mannequin that wears what he wore
     * @param mayFly  whether he may fly outside camera mode
     */
    static boolean isHarmless(DamageType type, World world, LivingEntity standIn, boolean mayFly) {
        if (DamageTypeTags.IS_DROWNING.isTagged(type)) {
            return isOff(world, "drowning_damage");
        }
        if (DamageTypeTags.IS_FALL.isTagged(type)) {
            return mayFly || isOff(world, "fall_damage");
        }
        if (DamageTypeTags.IS_FREEZING.isTagged(type)) {
            return isOff(world, "freeze_damage") || wearsWarmClothes(standIn);
        }
        if (DamageTypeTags.IS_FIRE.isTagged(type)) {
            return isOff(world, "fire_damage") || standIn.hasPotionEffect(PotionEffectType.FIRE_RESISTANCE)
                    || DamageTypeTags.BURN_FROM_STEPPING.isTagged(type) && wearsFrostWalker(standIn);
        }
        return false;
    }

    /**
     * Whether this game rule is switched off. By its key: Spigot and Paper
     * keep the constants for them in different places.
     */
    private static boolean isOff(World world, String key) {
        GameRule<?> rule = Registry.GAME_RULE.get(NamespacedKey.minecraft(key));
        return rule != null && Boolean.FALSE.equals(world.getGameRuleValue(rule));
    }

    /**
     * A single piece of leather keeps the frost off. The tag that says so is
     * looked up by its key as well, Paper has no constant for it.
     */
    private static boolean wearsWarmClothes(LivingEntity standIn) {
        EntityEquipment equipment = standIn.getEquipment();
        Tag<Material> warm = Bukkit.getTag(Tag.REGISTRY_ITEMS, NamespacedKey.minecraft("freeze_immune_wearables"),
                Material.class);
        if (equipment == null || warm == null) {
            return false;
        }
        for (ItemStack piece : equipment.getArmorContents()) {
            if (piece != null && warm.isTagged(piece.getType())) {
                return true;
            }
        }
        return false;
    }

    private static boolean wearsFrostWalker(LivingEntity standIn) {
        ItemStack boots = standIn.getEquipment() == null ? null : standIn.getEquipment().getBoots();
        return boots != null && boots.getType() != Material.AIR
                && boots.getEnchantmentLevel(Enchantment.FROST_WALKER) > 0;
    }
}
