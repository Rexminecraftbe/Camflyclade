package de.elia.cameraplugin.inventory;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.camfly2.PluginPart;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.CameraHead;
import de.elia.cameraplugin.session.SessionTask;
import de.elia.cameraplugin.session.SessionTicker;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Keeps the hands of the camera player empty.
 *
 * <p>Camera mode takes his inventory off him at the start and gives it back at
 * the end, and in between everything that could put something into it is
 * turned away: the click in a window, the window itself, picking an item up
 * off the ground, dropping one. The click covers the creative menu as well -
 * {@code InventoryCreativeEvent} carries no handler list of its own and is
 * therefore handed to the listener on {@code InventoryClickEvent}.</p>
 *
 * <p>One way past all of them is left: the middle click in the creative mode.
 * The pick does not go through any window - the server puts the block into the
 * hotbar slot itself - and the Spigot API this plugin builds against has no
 * event for it at all, so there is nothing to cancel. Since
 * {@code camera-mode.gamemode} can fly the camera in the creative mode, that
 * gap is open, and a camera player could hold a block he picked out of the
 * world.</p>
 *
 * <p>So this is held by looking instead of by cancelling, which also makes it
 * independent of the way something got in: once a tick the storage slots, the
 * armour - a kit may put its own straight on - and the off hand are emptied
 * again. Only a player head in the helmet slot is left alone: that is where
 * the camera head of {@code camera-head.enabled} is worn, and the sweep would
 * take it off him every tick.</p>
 *
 * <p>The off hand is swept with the rest because swapping hands would
 * otherwise carry a picked block out of the slots that are looked at.</p>
 *
 * <p>Nothing is lost by this: what the player brought with him is written down
 * in his {@code CameraData} at the start and put back when he leaves, and a
 * block picked in the creative mode was made out of nothing anyway. In any
 * other mode there is no such pick: what turns up there was given to him - by
 * a kit, a vote or a command - and goes to his own things, see
 * {@link #keep(Player, List)}.</p>
 */
public class CamInventoryGuard implements PluginPart, Listener {

    /** The slots a player carries his things in: the hotbar and the three rows. */
    private static final int STORAGE_SLOTS = 36;

    /** The slot of his helmet, the last of the four of his armour, which follow on those. */
    private static final int HELMET_SLOT = 39;

    /** The slot of his off hand, right after them. */
    private static final int OFF_HAND_SLOT = 40;

    /**
     * Ticks between two sweeps. The lowest there is: the block is in his hand
     * until the next one, and nobody is meant to see it there.
     */
    private static final long INTERVAL = 1L;

    private final CameraPlugin plugin;
    /** The tick of each camera mode, which the watching here runs on. */
    private final SessionTicker sessions;
    /**
     * Whether that player is still in camera mode.
     *
     * <p>Asked before every sweep, because this one is the odd guard out: what
     * it does is take things away. A sweep left running after camera mode has
     * ended would empty the player's own pockets, tick after tick, so it is
     * not enough for it to be stopped from the outside - it has to be able to
     * see for itself that its player is gone.</p>
     */
    private final Predicate<Player> inCameraMode;
    /** The sweep of every player currently in camera mode, by player id. */
    private final Map<UUID, SessionTask> tasks = new HashMap<>();
    /**
     * Who was put into another game mode since the last sweep, by player id,
     * and whether the night vision of the camera is to come back, see
     * {@link #onGameModeChange(PlayerGameModeChangeEvent)}.
     */
    private final Map<UUID, Boolean> newModes = new HashMap<>();

    public CamInventoryGuard(CameraPlugin plugin, SessionTicker sessions, Predicate<Player> inCameraMode) {
        this.sessions = sessions;
        this.plugin = plugin;
        this.inCameraMode = inCameraMode;
    }

    /**
     * Starts sweeping for this camera player, and keeps experience orbs off
     * him.
     *
     * <p>An orb goes to whoever touches it, and nothing in the Spigot API
     * turns that away; what it gave stayed with the player after camera mode.
     * He could fly to somebody else's farm and take its experience without
     * being there. The game hands an orb only to a player whose pickup delay
     * has run out, so the camera gets one that does not run out while it
     * flies. That orbs do not fly towards the camera either is
     * {@link de.elia.cameraplugin.mob.MobTargeting}'s business on the server:
     * an orb picks the player it follows the way a mob picks its target. On
     * the screen it is {@link de.elia.cameraplugin.orb.CamOrbGuard}'s: the
     * client works out the flight of an orb by itself.</p>
     */
    public void startFor(Player player) {
        player.setExpCooldown(Integer.MAX_VALUE);
        if (tasks.containsKey(player.getUniqueId())) {
            return;
        }
        SessionTask task = new SessionTask() {
            @Override
            public void run() {
                if (!player.isOnline() || !inCameraMode.test(player)) {
                    stopFor(player);
                    return;
                }
                sweep(player);
            }
        };
        task.runTaskTimer(sessions, player, INTERVAL, INTERVAL);
        tasks.put(player.getUniqueId(), task);
    }

    /**
     * Stops sweeping for him, when camera mode ends. Called before his own
     * inventory is handed back, so that nothing sweeps that away.
     */
    public void stopFor(Player player) {
        SessionTask task = tasks.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
            if (player.isOnline() && inCameraMode.test(player)) {
                // What he was given since the last look.
                sweep(player);
            }
            newModes.remove(player.getUniqueId());
            // Orbs reach him again, the way they would have without camera mode.
            player.setExpCooldown(0);
        }
    }

    @Override
    public void onDisable() {
        for (SessionTask task : tasks.values()) {
            task.cancel();
        }
        tasks.clear();
    }

    /**
     * Somebody puts the camera player into another game mode, with a command
     * say. A plugin that keeps an inventory for each game mode puts away what
     * he holds, as his for the mode he leaves, and hands him his things of the
     * other one - his own ones, where that is the mode he started in: no gift
     * at all, he would have them twice. So this goes as when camera mode
     * changes his game mode, see {@code CameraMode#switchGameMode}: he holds
     * what is his for the mode he leaves, without the effects of the camera,
     * and what he holds after it is kept for the mode he is in now.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (!tasks.containsKey(id) || !inCameraMode.test(player) || newModes.containsKey(id)) {
            return;
        }
        sweep(player);
        CameraData data = plugin.getCameraPlayers().get(id);
        newModes.put(id, plugin.getNightVision().takeOff(player));
        if (plugin.getVisibility().needsInvisibility()) {
            // Back in the next tick, see CamVisibility. Whoever else takes it
            // off him ends his own endless one as well, see CamPotionGuard.
            List<PotionEffect> paused = List.copyOf(data.getPausedEffects());
            player.removePotionEffect(PotionEffectType.INVISIBILITY);
            data.getPausedEffects().clear();
            data.getPausedEffects().addAll(paused);
        }
        player.getInventory().setContents(data.getHeldForMode());
    }

    /** The other half, once the game mode has changed: in the next sweep. */
    private void keepForMode(Player player, boolean nightVision) {
        CameraData data = plugin.getCameraPlayers().get(player.getUniqueId());
        PlayerInventory inventory = player.getInventory();
        data.setHeldForMode(inventory.getContents());
        inventory.clear();
        putHeadOn(inventory);
        player.updateInventory();
        if (nightVision) {
            plugin.getNightVision().putBackOn(player);
        }
        plugin.getCrashGuard().save(player, data);
    }

    /** The camera head back in its place, with {@code camera-head.enabled}. */
    private void putHeadOn(PlayerInventory inventory) {
        if (plugin.getSettings().isCameraHeadEnabled()) {
            inventory.setHelmet(CameraHead.create(plugin.getLogger()));
        }
    }

    /**
     * Empties what has turned up in his hands since the last look. The
     * inventory is only sent to him again when something really was taken -
     * in the ordinary case there is nothing to take and nothing to send.
     *
     * <p>The camera head is nobody's gift: where it has come off his head -
     * {@code /hat remove} of EssentialsX puts it into his pockets - it goes
     * back on.</p>
     */
    private void sweep(Player player) {
        Boolean nightVision = newModes.remove(player.getUniqueId());
        if (nightVision != null) {
            keepForMode(player, nightVision);
            return;
        }
        PlayerInventory inventory = player.getInventory();
        boolean headOff = false;
        boolean swept = false;
        List<ItemStack> taken = new ArrayList<>();
        for (int slot = 0; slot <= OFF_HAND_SLOT; slot++) {
            ItemStack item = inventory.getItem(slot);
            boolean cameraHead = holdsSomething(item) && CameraHead.isOne(item);
            if (!holdsSomething(item) || cameraHead && slot == HELMET_SLOT) {
                continue;
            }
            if (!cameraHead) {
                taken.add(item.clone());
            }
            headOff |= cameraHead || slot == HELMET_SLOT;
            inventory.clear(slot);
            swept = true;
        }
        if (!swept) {
            return;
        }
        if (headOff) {
            putHeadOn(inventory);
        }
        player.updateInventory();
        if (!taken.isEmpty() && player.getGameMode() != GameMode.CREATIVE) {
            keep(player, taken);
        }
    }

    /**
     * Puts what he was given while his camera flies to his own things, which
     * he gets back at the end - and what no longer fits in there down at his
     * feet, where his body stands.
     */
    private void keep(Player player, List<ItemStack> given) {
        CameraData data = plugin.getCameraPlayers().get(player.getUniqueId());
        ItemStack[] own = data.getOriginalInventoryContents();
        Inventory pockets = Bukkit.createInventory(null, STORAGE_SLOTS);
        pockets.setContents(Arrays.copyOf(own, STORAGE_SLOTS));
        Collection<ItemStack> left = pockets.addItem(given.toArray(new ItemStack[0])).values();
        System.arraycopy(pockets.getContents(), 0, own, 0, STORAGE_SLOTS);
        Location feet = data.getBody().getLocation();
        for (ItemStack item : left) {
            feet.getWorld().dropItem(feet, item);
        }
        // A crash is to give him that back as well.
        plugin.getCrashGuard().save(player, data);
    }

    /**
     * Whether that slot has anything in it. An empty slot reads as
     * {@code null} or as air, depending on the server, so both are asked.
     */
    private boolean holdsSomething(ItemStack item) {
        return item != null && item.getType() != Material.AIR;
    }
}
