package de.elia.cameraplugin.tour;

import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.session.ClientFrost;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * What a guest of a guide out of camera mode sees of the guide on his own
 * screen, {@code follow.mirror-...}: the guide's hearts as his own, the item in
 * the guide's hand in his, the one in the guide's off hand in his, the one on
 * the guide's head on his - a carved pumpkin with the rim it draws round the
 * screen -, the guide's effects and the guide's frost, and if switched on the
 * guide's experience. His hunger stays his. How the guide swings the items,
 * {@link GuideSwing} shows.
 *
 * <p>All of it goes to the client of the guest only, through
 * {@code sendHealthUpdate} and {@code sendEquipmentChange}: on the server his
 * health stays his, and his hands stay as empty as camera mode keeps them.
 * There is nothing he could take, drop or use, and the rest of the guide's
 * inventory he never sees. His client does use the pictures like his own,
 * though, and whatever the server turns down of that - a click on a block, on
 * a body, into his inventory - it answers with his own empty hands: the tour
 * has the pictures sent again in the same tick, see {@link #again}. They are
 * sent again every {@value #REFRESH} ticks anyway, and whenever the guide's
 * hearts or items change, so whatever else the server sends him of his own in
 * between - a hit on his body - does not stay either.</p>
 *
 * <p>Hearts and experience go out at the end of the tick, like the effects:
 * the server sends the guest his own whenever they change, and the guide's go
 * over that again before his client draws it. The hunger a client draws after
 * the player it looks through - seen through the guide's eyes always full, as
 * no client is ever sent another player's -, so it is not mirrored at all.</p>
 *
 * <p>Once he is off the tour, or his guide starts camera mode, which empties
 * the guide's hands, the client is sent his own health and his own empty hands
 * again. Should he leave the server instead, there is nothing to put back: the
 * server sends him what is his when he joins.</p>
 *
 * <p>The guide's effects go to the guest's client twice. As the guest's own:
 * a client shows the icons, the brighter world of night vision and the wobble
 * of nausea after its own player - all but the effects it moves its own player
 * by, {@link #MOVING}, which would carry his camera off on his client. And on
 * the guide's body there: the fog of blindness and darkness and the colour of
 * the hearts, a client takes from the player it looks through - with
 * {@code leader-view}, the guide. On the server nothing changes: the guest's own
 * effects stay his, and once one of the guide's ends, his own of that kind, if
 * he has one, is shown again.</p>
 *
 * <p>The frost goes as the guest's own as well, see {@link GuideFrost}. Effects
 * and frost go out at the end of every tick, see {@link #tickEnd}: whatever the
 * server sends him of his own - night vision camera mode gives or takes, his
 * own frost - goes out during the tick, and the guide's goes over it before
 * his client draws the next picture.</p>
 *
 * <p>What the guests do not see of the guide's items, their clients are not
 * sent, see {@link #shown}, unless {@code follow.mirror-item-details}: how
 * many are in a stack; which enchantments they have - only that they have
 * some -; how worn they are; the names the guide gave them - at an anvil,
 * say -: they see the item's own name instead. Seen through the guide's
 * eyes, the hotbar a client draws is not the guest's but the guide's, filled
 * with what the server sends everybody of the guide's hands - the real ones.
 * On their way to the guest, those packets are changed, see
 * {@link GuideHands}: the real ones never reach his client. Where that does
 * not work, the guide's hands go to the guest's client as shown right after
 * the server's, see {@link #guideHands} - and the real ones are there for a
 * moment now and then. Everybody else still gets the real ones, and so does
 * the guest again once off the tour.</p>
 *
 * <p>A client lowers the item in its player's hand and brings it up again
 * where it takes it for another one: when the guide places a block, after a
 * change of its count, and in creative mode, where the count stays, at every
 * use of its own. The guest's client goes by what it is shown. Where that
 * stays the same while the guide's changed - in creative mode, see
 * {@link #placed}, or where only what the guests do not see changed -, a mark
 * of the plugin's own in its custom data is put on or taken off, see
 * {@link #MARK}. The mark shows nowhere, but to the client the item is another
 * one, which it lowers and raises as the guide's does.</p>
 *
 * <p>A client plays a hit where the hearts it is sent are fewer than before.
 * The guide's hearts at the start of the tour and the guest's own at its end
 * are no hit, so they go to his client in a way that plays none, see
 * {@link QuietHearts}. A hit of the guide's, his guests see.</p>
 *
 * <p>Hearts of 0 are never sent: the client would show the screen of death.
 * A guide who dies ends the tour first, see {@link CamTour}.</p>
 */
final class GuideMirror {

    /** How often everything is sent again, in ticks, changed or not. */
    private static final int REFRESH = 10;

    /**
     * The effects a client moves its own player by: shown to a guest as his
     * own, they would carry his camera off on his client.
     */
    private static final Set<PotionEffectType> MOVING = Set.of(PotionEffectType.LEVITATION,
            PotionEffectType.SLOW_FALLING, PotionEffectType.JUMP_BOOST, PotionEffectType.DOLPHINS_GRACE);

    /** The name of the mark that makes an item another one to a client, see {@link #shown}. */
    static final String MARK = "guide_mirror";

    private final CamSettings settings;
    /** The mark itself, in the custom data of an item. */
    private final NamespacedKey mark;
    /** The guests who are not shown the guide's items in their hands, see the constructor. */
    private final Predicate<Player> handless;
    /** Puts the guide's items into the hotbar of a guest on Bedrock as well, see {@link GuideSlots}. */
    private final GuideSlots slots;
    /** The guests on Bedrock, see {@link de.elia.cameraplugin.bedrock.BedrockPlayers#adapts}. */
    private final Predicate<Player> bedrock;
    /** Shows a guest the guide's frost as his own. */
    private final GuideFrost frost;
    /** Changes the server's packets with the guide's hands on their way to a guest. */
    private final GuideHands hands;
    /** Shows a guest hearts without a hit. */
    private final QuietHearts quietHearts;
    /** An item of the guide's as the guests are shown it, for {@link GuideHands}. */
    private final UnaryOperator<ItemStack> asShown = item -> shown(item, false);
    /** The guide's hands as a guest on Bedrock is sent them: empty, see {@link #shownTo}. */
    private static final UnaryOperator<ItemStack> NO_ITEM = item -> new ItemStack(Material.AIR);
    /** What each guest's client was sent, by the id of the guest. */
    private final Map<UUID, Shown> shown = new HashMap<>();

    /** What one guest's client was sent last. */
    private static final class Shown {
        /** Whether the guest's client was sent the guide's hearts, and which. */
        boolean heartsShown;
        double sentHealth;
        /**
         * The guest's own health and hunger when they were sent: the server
         * sends him those whenever one of them changes.
         */
        double ownHealth;
        int ownFood;
        float ownSaturation;
        /** Whether the guest's client was sent the guide's experience, what, and the guest's own then. */
        boolean experienceShown;
        float sentExp;
        int sentLevel;
        int ownExperience;
        /** The guide's items, as they were when last sent; {@code null} while none were sent. */
        ItemStack mainHand;
        ItemStack offHand;
        ItemStack head;
        /** Whether the item in a hand is shown with the mark, see {@link #shown}. */
        boolean mainHandMarked;
        boolean offHandMarked;
        /** Whether the guide placed a block with the item in a hand since the last update. */
        boolean mainHandUsed;
        boolean offHandUsed;
        /** The slot of the hotbar his client held the item of the hand in. */
        int slot = -1;
        /**
         * The guide's hands as they were when last sent to the guest's client
         * as shown, see {@link #guideHands}; {@code null} while they were not.
         */
        ItemStack guideMainHand;
        ItemStack guideOffHand;
        /** Whether the guide's hands go out as shown at the end of the tick, whatever changed. */
        boolean guideHandsAgain;
        /** Whether they changed by the end of the last tick: they go out once more, see {@link #guideHands}. */
        boolean guideHandsChanged;
        /** Whether the server's packets with them are changed on their way to the guest, see {@link GuideHands}. */
        boolean guideHandsWatched;
        /** Whether he was shown the guide's items in his hotbar alone at the last update. */
        boolean handless;
        /** Ticks since everything was last sent. */
        int sinceRefresh;
        /** Whether everything is sent at the next update, whatever the time. */
        boolean again;
        /** Whether everything was sent at the last update: the effects go again at the end of the tick, too. */
        boolean refreshed;
        /** The guide, whose effects and frost go out at the end of the tick; {@code null} before the first update. */
        Player guide;
        /** The guide's effects sent as the guest's own, by their kind. */
        final Map<PotionEffectType, PotionEffect> effects = new HashMap<>();
        /** The guide's effects sent on the guide's body, by their kind. */
        final Map<PotionEffectType, PotionEffect> onGuide = new HashMap<>();
        /** Whether the effects go out again at the end of the tick: the server just sent him some of his own. */
        boolean effectsAgain;
        /** The frost sent, -1 while none was. */
        int frost = -1;
        /** The guest's own frost on the server when it was sent, and the ticks since. */
        int ownFrost;
        int sinceFrost;
    }

    /**
     * @param handless the guests who are shown the guide's items in their
     *                 hotbar alone, not as the items in their hands, and are
     *                 sent the guide's own hands empty: players on Bedrock
     *                 who see through the guide's eyes with Geyser's camera,
     *                 {@code bedrock.follow-view: camera}. It draws no hands,
     *                 and the guide's items would hang in front of it, see
     *                 {@link #shownTo}.
     */
    GuideMirror(CamSettings settings, GuideFrost frost, GuideHands hands, QuietHearts quietHearts,
                NamespacedKey mark, Predicate<Player> handless, GuideSlots slots, Predicate<Player> bedrock) {
        this.settings = settings;
        this.frost = frost;
        this.hands = hands;
        this.quietHearts = quietHearts;
        this.mark = mark;
        this.handless = handless;
        this.slots = slots;
        this.bedrock = bedrock;
    }

    /**
     * Every tick, for each guest of a guide out of camera mode: whatever
     * changed of the guide since, or all of it now and then. Effects and
     * frost follow at the end of the tick, see {@link #tickEnd}.
     */
    void update(Player guide, Player guest) {
        Shown state = shown.computeIfAbsent(guest.getUniqueId(), id -> new Shown());
        boolean refresh = state.again || ++state.sinceRefresh >= REFRESH;
        if (refresh) {
            state.sinceRefresh = 0;
            state.again = false;
        }
        state.refreshed |= refresh;
        state.guide = guide;
        // With Geyser's camera, which draws no hands, the guide's items go into his hotbar alone.
        boolean hotbarOnly = handless.test(guest);
        if (hotbarOnly != state.handless && hidesFor(guest)) {
            // What his client has of the guide's hands was sent for the other
            // view: they go out anew at the end of the tick, see guideHands.
            state.guideMainHand = null;
        }
        if (hotbarOnly != state.handless && (state.mainHand != null || state.offHand != null)) {
            // The pictures of the other view lie in other slots: they go before the new ones come.
            guest.updateInventory();
            refresh = true;
        }
        state.handless = hotbarOnly;
        if (hidesFor(guest)) {
            state.guideHandsWatched = hands.watch(guest, guide.getEntityId(), hotbarOnly ? NO_ITEM : asShown);
        } else if (state.guideHandsWatched) {
            hands.unwatch(guest);
            state.guideHandsWatched = false;
        }
        int slot = guest.getInventory().getHeldItemSlot();
        if (state.slot >= 0 && slot != state.slot) {
            // The picture stayed in the slot his client held before.
            guest.updateInventory();
            refresh = true;
        }
        state.slot = slot;
        ItemStack mainHand = guide.getInventory().getItemInMainHand();
        ItemStack offHand = guide.getInventory().getItemInOffHand();
        boolean mainHandMarked = marked(state.mainHandMarked, state.mainHandUsed, state.mainHand, mainHand);
        boolean offHandMarked = marked(state.offHandMarked, state.offHandUsed, state.offHand, offHand);
        // The mark changed: sent, changed or not.
        boolean mainHandAgain = mainHandMarked != state.mainHandMarked;
        boolean offHandAgain = offHandMarked != state.offHandMarked;
        state.mainHandMarked = mainHandMarked;
        state.offHandMarked = offHandMarked;
        state.mainHandUsed = false;
        state.offHandUsed = false;
        state.mainHand = mirror(guest, EquipmentSlot.HAND, settings.follow().mirrorHands(), hotbarOnly, mainHand,
                guest.getInventory().getItemInMainHand(), state.mainHand, mainHandMarked, refresh || mainHandAgain);
        state.offHand = mirror(guest, EquipmentSlot.OFF_HAND, settings.follow().mirrorHands(), hotbarOnly, offHand,
                guest.getInventory().getItemInOffHand(), state.offHand, offHandMarked, refresh || offHandAgain);
        // The rim of the item on his head - a carved pumpkin's - goes with his effects, as his frost does.
        state.head = mirror(guest, EquipmentSlot.HEAD, settings.follow().mirrorEffects(), false,
                guide.getInventory().getHelmet(), guest.getInventory().getHelmet(), state.head, false, refresh);
    }

    /**
     * Whether the item in a hand is shown with the mark from now on. The
     * guest's client is to take it for another one where the guide's does:
     * where the guide's item changed, or a block was placed with it in
     * creative mode, where the count stays and the guide's client lowers and
     * raises it all the same. Where what the guests are shown of it stays the
     * same nonetheless - only the count, the enchantments or the wear changed,
     * which they do not see, or nothing -, the mark is put on or taken off;
     * where it changed anyway, it is shown without.
     *
     * @param used   whether the guide placed a block with it, see {@link #placed}
     * @param before the guide's item when last looked at, {@code null} while
     *               none was sent
     */
    private boolean marked(boolean marked, boolean used, ItemStack before, ItemStack now) {
        if (before == null) {
            return false;
        }
        if (now.equals(before)) {
            return used != marked;
        }
        return shown(before, false).equals(shown(now, false)) && !marked;
    }

    /**
     * Sends the guest the guide's item for one slot, if it changed or it is
     * time; a slot no longer mirrored is sent his own again - as empty as
     * camera mode keeps it.
     *
     * @param hotbarOnly whether it goes into his hotbar alone, not as the
     *                   item in his hand, see {@link GuideSlots}
     * @param marked     whether to show it with the mark, see {@link #shown}
     * @return the guide's item his client was sent there, {@code null} for
     *         nothing sent
     */
    private ItemStack mirror(Player guest, EquipmentSlot slot, boolean on, boolean hotbarOnly, ItemStack item,
                             ItemStack own, ItemStack before, boolean marked, boolean refresh) {
        if (!on) {
            if (before != null) {
                ItemStack back = own == null ? new ItemStack(Material.AIR) : own;
                guest.sendEquipmentChange(guest, slot, back);
                inHotbar(guest, slot, hotbarOnly, back);
            }
            return null;
        }
        ItemStack now = item == null ? new ItemStack(Material.AIR) : item;
        if (refresh || before == null || !now.equals(before)) {
            ItemStack shown = shown(now, marked);
            if (!hotbarOnly) {
                guest.sendEquipmentChange(guest, slot, shown);
            }
            inHotbar(guest, slot, hotbarOnly, shown);
        }
        return now.clone();
    }

    /**
     * On Bedrock, an item for a hand of the guest goes into the slot of his
     * hotbar he holds - or his off hand - as well: Geyser shows it in his hand
     * only, where a client on Java shows it in the hotbar too, see
     * {@link GuideSlots}. Into his hotbar alone, it goes next to the slot he
     * holds instead: what he holds, his own invisible player there holds,
     * where he stands - in front of Geyser's camera, it would hang in the
     * view.
     */
    private void inHotbar(Player guest, EquipmentSlot slot, boolean hotbarOnly, ItemStack item) {
        if ((slot == EquipmentSlot.HAND || slot == EquipmentSlot.OFF_HAND) && bedrock.test(guest)) {
            slots.show(guest, slot == EquipmentSlot.OFF_HAND, hotbarOnly, item);
        }
    }

    /**
     * The item as the guests' clients are shown it: as one, unless the guests
     * see the count; without its enchantments, unless they see them; as new,
     * unless they see the wear; with the item's own name, not the one the
     * guide gave it, unless they see that - and with the mark, if so. The
     * mark is a byte in the item's custom data, which a client shows nowhere -
     * but an item with it is another one to the client than the same without,
     * and one that comes in place of another in a hand, it lowers and raises.
     */
    private ItemStack shown(ItemStack item, boolean marked) {
        if (item.getType().isAir()) {
            return item;
        }
        boolean hide = hides();
        boolean asOne = hide && item.getAmount() != 1;
        ItemMeta meta = item.hasItemMeta() ? item.getItemMeta() : null;
        boolean enchanted = hide && meta != null
                && (meta.hasEnchants() || meta instanceof EnchantmentStorageMeta stored && stored.hasStoredEnchants());
        boolean worn = hide && meta instanceof Damageable damageable && damageable.hasDamage();
        boolean named = hide && meta != null && meta.hasDisplayName();
        if (!marked && !asOne && !enchanted && !worn && !named) {
            return item;
        }
        ItemStack copy = item.clone();
        if (asOne) {
            copy.setAmount(1);
        }
        if (marked || enchanted || worn || named) {
            ItemMeta changed = meta != null ? meta : copy.getItemMeta();
            if (changed != null) {
                if (enchanted) {
                    hideEnchantments(changed);
                }
                if (worn) {
                    // Undamaged, an item has no bar - and no durability in
                    // the tooltip either, not even with F3+H.
                    ((Damageable) changed).setDamage(0);
                }
                if (named) {
                    // Without the name the guide gave it, a client shows
                    // the item's own: over the hotbar and in the tooltip.
                    changed.setDisplayName(null);
                }
                if (marked) {
                    changed.getPersistentDataContainer().set(mark, PersistentDataType.BYTE, (byte) 1);
                }
                copy.setItemMeta(changed);
            }
        }
        return copy;
    }

    /**
     * Takes the enchantments off an item as the guests are shown it. One that
     * says nothing takes their place, hidden from the tooltip: the client
     * still draws it as enchanted - with its glint, and its name in the
     * colour of an enchanted one -, without being told which. An enchanted
     * book keeps its glint.
     */
    private static void hideEnchantments(ItemMeta meta) {
        if (meta.hasEnchants()) {
            meta.removeEnchantments();
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        if (meta instanceof EnchantmentStorageMeta stored && stored.hasStoredEnchants()) {
            for (Enchantment enchantment : new ArrayList<>(stored.getStoredEnchants().keySet())) {
                stored.removeStoredEnchant(enchantment);
            }
            if (!stored.hasEnchantmentGlintOverride()) {
                stored.setEnchantmentGlintOverride(true);
            }
        }
    }

    /**
     * The guide placed a block with the item in this hand. The next update -
     * on Paper still in this tick, once the server has taken the block off
     * the stack - sends it: changed anyway, or in creative mode, where the
     * count stays, with the mark put on or taken off, see {@link #marked}.
     */
    void placed(UUID guest, boolean offHand) {
        Shown state = shown.get(guest);
        if (state == null) {
            return;
        }
        if (offHand) {
            state.offHandUsed = true;
        } else {
            state.mainHandUsed = true;
        }
    }

    /**
     * At the end of every tick, for each guest shown his guide: the guide's
     * effects and frost, whatever changed of them, after all the server sent
     * him of his own during the tick.
     */
    void tickEnd() {
        for (Map.Entry<UUID, Shown> entry : shown.entrySet()) {
            Shown state = entry.getValue();
            Player guest = Bukkit.getPlayer(entry.getKey());
            if (guest == null || state.guide == null || !state.guide.isOnline()) {
                continue;
            }
            boolean refreshed = state.refreshed;
            boolean refresh = refreshed || state.effectsAgain;
            state.refreshed = false;
            state.effectsAgain = false;
            hearts(state.guide, guest, state, refreshed);
            experience(state.guide, guest, state, refreshed);
            guideHands(state.guide, guest, state, refreshed);
            effects(state.guide, guest, state, refresh);
            frost(state.guide, guest, state);
        }
    }

    /**
     * Sends the guest the guide's hearts - with his own hunger -, if they or
     * his own changed, or now and then. Hearts of 0 never: his client would
     * show the screen of death.
     *
     * <p>Before each update his client is shown, without a hit, the guide's
     * hearts it was sent last - at the start, the guide's of now -, see
     * {@link QuietHearts}. Whatever of his own the server sent in between
     * does not count then: all his client plays is what the guide's hearts
     * did, a hit where the guide was hit. The start of the tour it plays as
     * nothing.</p>
     */
    private void hearts(Player guide, Player guest, Shown state, boolean refresh) {
        if (!settings.follow().mirrorHealth()) {
            if (state.heartsShown) {
                ownHearts(guest);
                state.heartsShown = false;
            }
            return;
        }
        double health = guide.getHealth();
        if (health <= 0.0) {
            return;
        }
        boolean ownChanged = guest.getHealth() != state.ownHealth || guest.getFoodLevel() != state.ownFood
                || guest.getSaturation() != state.ownSaturation;
        if (refresh || !state.heartsShown || ownChanged || health != state.sentHealth) {
            quietHearts.show(guest, state.heartsShown ? state.sentHealth : health);
            guest.sendHealthUpdate(health, guest.getFoodLevel(), guest.getSaturation());
            state.heartsShown = true;
            state.sentHealth = health;
            state.ownHealth = guest.getHealth();
            state.ownFood = guest.getFoodLevel();
            state.ownSaturation = guest.getSaturation();
        }
    }

    /**
     * Gives the guest's client his own hearts back, without a hit: fewer than
     * the guide's, they would look like one, see {@link QuietHearts}.
     */
    private void ownHearts(Player guest) {
        quietHearts.show(guest, ownShown(guest));
        guest.sendHealthUpdate();
    }

    /**
     * The guest's own hearts as {@code sendHealthUpdate} sends them: scaled,
     * where the server scales them for him, see {@code Player#setHealthScale}.
     */
    private static double ownShown(Player guest) {
        AttributeInstance max = guest.getAttribute(Attribute.MAX_HEALTH);
        if (!guest.isHealthScaled() || max == null || max.getValue() <= 0.0) {
            return guest.getHealth();
        }
        // The server divides by the maximum as a float.
        return guest.getHealth() * guest.getHealthScale() / (float) max.getValue();
    }

    /** Sends the guest the guide's experience bar and level, if it or his own changed, or now and then. */
    private void experience(Player guide, Player guest, Shown state, boolean refresh) {
        if (!settings.follow().mirrorExperience()) {
            if (state.experienceShown) {
                guest.sendExperienceChange(guest.getExp(), guest.getLevel());
                state.experienceShown = false;
            }
            return;
        }
        float exp = guide.getExp();
        int level = guide.getLevel();
        if (refresh || !state.experienceShown || exp != state.sentExp || level != state.sentLevel
                || guest.getTotalExperience() != state.ownExperience) {
            guest.sendExperienceChange(exp, level);
            state.experienceShown = true;
            state.sentExp = exp;
            state.sentLevel = level;
            state.ownExperience = guest.getTotalExperience();
        }
    }

    /**
     * Sends the guest's client the guide's hands as the guests are shown them,
     * see {@link #shown}, while they do not see all of them: if they changed -
     * the server has just sent the real ones -, if it is time, or if the
     * guide's view just went out. Seen through the guide's eyes, they fill
     * the hotbar there. Once the guests see all again, the real ones go out.
     *
     * <p>The server looks for a change of a player's hands once a tick, at
     * his own tick, and sends the real ones then. What changes after that -
     * a command from the console, a plugin at the end of the tick - it sends
     * only in the next tick: so a change goes out as shown at the end of that
     * one again.</p>
     *
     * <p>Where the server's packets are changed on their way, see
     * {@link GuideHands}, they reach the guest's client as shown anyway: his
     * client is sent the guide's hands only once, for what it had of them
     * before.</p>
     */
    private void guideHands(Player guide, Player guest, Shown state, boolean refresh) {
        ItemStack mainHand = guide.getInventory().getItemInMainHand();
        ItemStack offHand = guide.getInventory().getItemInOffHand();
        boolean again = state.guideHandsAgain;
        state.guideHandsAgain = false;
        if (!hidesFor(guest)) {
            if (state.guideMainHand != null) {
                guest.sendEquipmentChange(guide, Map.of(EquipmentSlot.HAND, mainHand, EquipmentSlot.OFF_HAND, offHand));
                state.guideMainHand = null;
                state.guideOffHand = null;
            }
            return;
        }
        boolean changed = state.guideMainHand == null || !mainHand.equals(state.guideMainHand)
                || !offHand.equals(state.guideOffHand);
        if (state.guideMainHand == null
                || !state.guideHandsWatched && (refresh || again || changed || state.guideHandsChanged)) {
            guest.sendEquipmentChange(guide, Map.of(EquipmentSlot.HAND, shownTo(guest, mainHand),
                    EquipmentSlot.OFF_HAND, shownTo(guest, offHand)));
            state.guideMainHand = mainHand.clone();
            state.guideOffHand = offHand.clone();
        }
        state.guideHandsChanged = changed;
    }

    /** Sends the guest the guide's effects that changed, or all of them now and then. */
    private void effects(Player guide, Player guest, Shown state, boolean refresh) {
        Map<PotionEffectType, PotionEffect> now = new HashMap<>();
        if (settings.follow().mirrorEffects()) {
            for (PotionEffect effect : guide.getActivePotionEffects()) {
                now.put(effect.getType(), effect);
            }
        }
        for (Iterator<PotionEffectType> sent = state.effects.keySet().iterator(); sent.hasNext(); ) {
            PotionEffectType type = sent.next();
            if (!now.containsKey(type)) {
                showOwn(guest, type);
                sent.remove();
            }
        }
        for (Iterator<PotionEffectType> sent = state.onGuide.keySet().iterator(); sent.hasNext(); ) {
            PotionEffectType type = sent.next();
            if (!now.containsKey(type)) {
                guest.sendPotionEffectChangeRemove(guide, type);
                sent.remove();
            }
        }
        for (PotionEffect effect : now.values()) {
            if (!MOVING.contains(effect.getType())
                    && (renewed(state.effects.put(effect.getType(), effect), effect) || refresh)) {
                guest.sendPotionEffectChange(guest, effect);
            }
            if (renewed(state.onGuide.put(effect.getType(), effect), effect) || refresh) {
                guest.sendPotionEffectChange(guide, effect);
            }
        }
    }

    /**
     * Whether the client needs an effect anew: new, of another kind - or
     * longer than before, taken again. That it runs out, it counts by itself.
     */
    private static boolean renewed(PotionEffect before, PotionEffect now) {
        return before == null || before.getAmplifier() != now.getAmplifier() || before.isAmbient() != now.isAmbient()
                || before.hasParticles() != now.hasParticles() || before.hasIcon() != now.hasIcon()
                || before.isInfinite() != now.isInfinite() || now.getDuration() > before.getDuration();
    }

    /** Shows the guest his own effect of this kind again, or none if he has none. */
    private static void showOwn(Player guest, PotionEffectType type) {
        PotionEffect own = guest.getPotionEffect(type);
        if (own != null) {
            guest.sendPotionEffectChange(guest, own);
        } else {
            guest.sendPotionEffectChangeRemove(guest, type);
        }
    }

    /**
     * Sends the guest the guide's frost as his own, if it or his own changed
     * - the server just sent him that -, or now and then: his client may have
     * counted some up by itself, see {@link ClientFrost}.
     */
    private void frost(Player guide, Player guest, Shown state) {
        if (!settings.follow().mirrorEffects() || !frost.isAvailable()) {
            if (state.frost >= 0) {
                ClientFrost.resend(guest);
                state.frost = -1;
            }
            return;
        }
        int ticks = guide.getFreezeTicks();
        int own = guest.getFreezeTicks();
        if (ticks != state.frost || own != state.ownFrost || ++state.sinceFrost >= TourFollowing.FROST_REFRESH) {
            if (frost.show(guest, ticks)) {
                state.frost = ticks;
            }
            state.ownFrost = own;
            state.sinceFrost = 0;
        }
    }

    /**
     * Has everything sent to the guest again at the next update: the server
     * has just sent him his own empty hands.
     */
    void again(UUID guest) {
        Shown state = shown.get(guest);
        if (state != null) {
            state.again = true;
        }
    }

    /**
     * The guest's client was just sent the guide's view. It may have found
     * the guide anew since the guide's hands last went out to it - with the
     * real ones, which would fill the hotbar there now: they go out as shown
     * again at the end of the tick, see {@link #guideHands}.
     */
    void viewed(UUID guest) {
        Shown state = shown.get(guest);
        if (state != null) {
            state.guideHandsAgain = true;
        }
    }

    /**
     * The server sent the guest some of his own effects: the guide's go out
     * again at the end of the tick.
     */
    void effectsAgain(UUID guest) {
        Shown state = shown.get(guest);
        if (state != null) {
            state.effectsAgain = true;
        }
    }

    /** Whether this guest is shown the guide's frost as his own right now. */
    boolean showsFrost(UUID guest) {
        Shown state = shown.get(guest);
        return state != null && state.frost >= 0;
    }

    /**
     * Puts back on his client what is his: his own health, his own
     * experience, his own hands and head, his own effects and frost - and
     * takes the guide's effects off the guide's body there, and gives the
     * guide's hands back as they are.
     */
    void clear(Player guest) {
        // What goes to him goes as it is again - the guide's real hands below too.
        hands.unwatch(guest);
        Shown state = shown.remove(guest.getUniqueId());
        if (state == null) {
            return;
        }
        if (state.heartsShown) {
            ownHearts(guest);
        }
        if (state.experienceShown) {
            guest.sendExperienceChange(guest.getExp(), guest.getLevel());
        }
        if (state.mainHand != null || state.offHand != null || state.head != null) {
            // The inventory he has open is sent anew, and with the menu open that is one without his head.
            mirror(guest, EquipmentSlot.HEAD, false, false, null, guest.getInventory().getHelmet(), state.head,
                    false, false);
            guest.updateInventory();
        }
        for (PotionEffectType type : state.effects.keySet()) {
            showOwn(guest, type);
        }
        if (state.guide != null) {
            for (PotionEffectType type : state.onGuide.keySet()) {
                guest.sendPotionEffectChangeRemove(state.guide, type);
            }
            if (state.guideMainHand != null && state.guide.isOnline()) {
                guest.sendEquipmentChange(state.guide, Map.of(
                        EquipmentSlot.HAND, state.guide.getInventory().getItemInMainHand(),
                        EquipmentSlot.OFF_HAND, state.guide.getInventory().getItemInOffHand()));
            }
        }
        if (state.frost >= 0) {
            ClientFrost.resend(guest);
        }
    }

    /** Whether this guest is shown anything of the guide right now. */
    boolean isShown(UUID guest) {
        return shown.containsKey(guest);
    }

    /** A guest who left the server: his client gets what is his when he joins again. */
    void forget(UUID guest) {
        shown.remove(guest);
        hands.forget(guest);
    }

    /**
     * Whether anything of the guide is shown to anybody at all - anything
     * switched on, or the guide's hands without what the guests do not see.
     */
    boolean isOn() {
        FollowSettings follow = settings.follow();
        return follow.mirrorHealth() || follow.mirrorHands() || follow.mirrorEffects()
                || follow.mirrorExperience() || hides();
    }

    /**
     * Whether this guest is not sent the guide's hands as they are: the
     * guests do not see all of them, see {@link #hides}, or he is on Bedrock,
     * where they are not sent at all, see {@link #shownTo}.
     */
    private boolean hidesFor(Player guest) {
        return hides() || handless.test(guest);
    }

    /**
     * The guide's item in one hand as this guest is sent it: as the guests
     * are shown it, see {@link #shown} - on Bedrock not at all. Geyser makes
     * the guide invisible there while the guest sees through his eyes, but
     * Bedrock still draws what an invisible player holds: right in front of
     * the camera, and not turning with it.
     */
    private ItemStack shownTo(Player guest, ItemStack item) {
        return handless.test(guest) ? new ItemStack(Material.AIR) : shown(item, false);
    }

    /** Whether the guests do not see all of the guide's items: their count, enchantments, wear or name. */
    private boolean hides() {
        return !settings.follow().mirrorItemDetails();
    }
}
