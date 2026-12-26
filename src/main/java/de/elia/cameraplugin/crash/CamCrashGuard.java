package de.elia.cameraplugin.crash;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.log.ConsoleLog;
import de.elia.cameraplugin.mob.WardenWarning;
import de.elia.cameraplugin.progress.CamProgressGuard;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.FlightAside;
import de.elia.cameraplugin.session.PausedEffects;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Keeps what camera mode takes off a player safe from a crash. Always on:
 * it costs next to nothing, and without it a crash could cost a player his
 * inventory.
 *
 * <p>While camera mode runs, his things are only in memory, in his
 * {@link CameraData}. A server that goes down without shutting down - killed,
 * out of memory, the power gone - never gives them back, and it may well have
 * saved him in between: with empty pockets, in the air, in the game mode of
 * the camera.</p>
 *
 * <p>So when camera mode starts, the same things go into a file of their own,
 * {@code playerdata/crash/<uuid>.yml} in the folder of the plugin, and the file is
 * deleted when it ends. A file that is still there when he joins means camera
 * mode never ended: he gets everything back from it and stands at his body
 * again. What his body left behind is cleared away by
 * {@link de.elia.cameraplugin.body.BodySpawner#removeLeftoverEntities()}.</p>
 *
 * <p>That costs one small file at the start and one deletion at the end, and
 * nothing while camera mode runs. The file is written under another name first
 * and then moved into place, so a crash in the middle of writing it leaves no
 * half a file behind.</p>
 *
 * <p>Written right here on the main thread, and not by the
 * {@link de.elia.cameraplugin.storage.BackgroundWriter} like the statistics,
 * on purpose: the file has to be on the disk before the server can save the
 * player the way camera mode has him, and its next save may come in the very
 * next tick. A file still on its way then, and a crash, would leave him
 * without his things. The deletion at the end goes the same way, so that it
 * can never overtake the file of the next start.</p>
 */
public final class CamCrashGuard implements Listener {

    /**
     * The folder of the files, inside the folder of the plugin: under
     * {@code playerdata}, next to the statistics of
     * {@link de.elia.cameraplugin.storage.PlayerStore}.
     */
    private static final String FOLDER = "crash";

    /**
     * The folder of everything the plugin keeps per player. The files lay
     * right in it before the statistics got a folder next to them, and are
     * still looked for there: a crash from before the update must not be
     * lost.
     */
    private static final String PLAYER_FOLDER = "playerdata";

    /** Which layout a file has, for a later version that changes it. */
    private static final int FORMAT = 1;

    /** What stands at the top of every file, for whoever finds one and wonders. */
    private static final List<String> HEADER = List.of(
            "CamFly crash protection: backup of what cam mode took from this player.",
            "Only used after a server crash, on the next join. Deleted when cam mode ends.",
            "⚠ Do not edit or delete it while the server is running! ⚠");

    private final CameraPlugin plugin;
    private final Messages messages;
    private final ConsoleLog log;

    public CamCrashGuard(CameraPlugin plugin, ConsoleLog log) {
        this.plugin = plugin;
        this.messages = plugin.getMessages();
        this.log = log;
    }

    private Path file(UUID playerId) {
        return plugin.getDataFolder().toPath().resolve(PLAYER_FOLDER).resolve(FOLDER).resolve(playerId + ".yml");
    }

    private Path oldFile(UUID playerId) {
        return plugin.getDataFolder().toPath().resolve(PLAYER_FOLDER).resolve(playerId + ".yml");
    }

    /** The file a player left behind, in the folder of now or of before, or {@code null} for none. */
    private Path leftBehind(UUID playerId) {
        Path file = file(playerId);
        if (Files.exists(file)) {
            return file;
        }
        Path old = oldFile(playerId);
        return Files.exists(old) ? old : null;
    }

    /**
     * Writes down what a player entering camera mode is to get back - once
     * at the start, and once more when the game mode of the camera has
     * brought along what it brings, see {@code CameraMode#switchGameMode}.
     */
    public void save(Player player, CameraData data) {
        YamlConfiguration file = new YamlConfiguration();
        file.options().setHeader(HEADER);
        file.set("format", FORMAT);
        file.set("name", player.getName());
        file.set("inventory", Arrays.asList(data.getOriginalInventoryContents()));
        if (data.getHeldForMode() != null) {
            file.set("mode-inventory", Arrays.asList(data.getHeldForMode()));
        }
        file.set("effects", new ArrayList<>(data.getPausedEffects()));
        // The hearts the effects stood for, see PausedEffects.
        file.set("health", data.getHealthAtStart());
        file.set("absorption", data.getAbsorptionAtStart());
        // Paused like the effects, see CameraMode.
        file.set("fire-ticks", data.getFireTicksAtStart());
        file.set("portal-cooldown", data.getPortalCooldownAtStart());
        if (data.getWardenWarningAtStart() != null) {
            file.set("warden-warning", data.getWardenWarningAtStart().values());
        }
        file.set("game-mode", data.getOriginalGameMode().name());
        file.set("allow-flight", data.getOriginalAllowFlight());
        file.set("flying", data.getOriginalFlying());
        file.set("glowing", data.getOriginalGlowing());
        file.set("fly-speed", (double) data.getFlySpeedAtStart());
        file.set("movement-statistics", CamProgressGuard.byName(data.getMovementAtStart()));
        // Camera mode puts him into a team of its own, and the world keeps
        // that over a crash, see NoCollisionTeam#giveBackAfterCrash.
        if (data.getTeamAtStart() != null) {
            file.set("team", data.getTeamAtStart());
        }
        // Written out instead of as a Location: one of those cannot even be
        // read back while its world is not loaded, and the rest of the file
        // would be lost with it.
        Location body = data.getBody().getLocation();
        file.set("body.world", body.getWorld().getName());
        file.set("body.x", body.getX());
        file.set("body.y", body.getY());
        file.set("body.z", body.getZ());
        file.set("body.yaw", (double) body.getYaw());
        file.set("body.pitch", (double) body.getPitch());
        Path target = file(player.getUniqueId());
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(temp, file.saveToString(), StandardCharsets.UTF_8);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            log.log(Level.WARNING, "Crash protection: the file of " + player.getName()
                    + " could not be written, a crash would leave him without his things: " + ex);
        }
    }

    /**
     * Deletes the file of a player whose camera mode has ended and who has
     * his things back.
     */
    public void delete(Player player) {
        try {
            Files.deleteIfExists(file(player.getUniqueId()));
        } catch (IOException ex) {
            log.log(Level.WARNING, "Crash protection: the file of " + player.getName()
                    + " could not be deleted. On his next join he will be set back to the state of his"
                    + " last start of cam mode unless it is removed: " + file(player.getUniqueId())
                    + " (" + ex + ")");
        }
    }

    /**
     * Writes a player into the world's own player data right away, the way he
     * is now, instead of at the next save of the server.
     *
     * <p>Done when camera mode has given him everything back and the file is
     * about to go: the server saves its players only every few minutes, and
     * the last of those saves may have caught him in camera mode. A crash
     * before the next one would load him like that, with no file left to put
     * it right.</p>
     */
    public void saveNow(Player player) {
        try {
            player.saveData();
        } catch (RuntimeException ex) {
            log.log(Level.WARNING, "The player data of " + player.getName() + " could not be saved at the"
                    + " end of cam mode, a crash before the next save would put him back into it: " + ex);
        }
    }

    /**
     * A player joining with a file left behind: camera mode never ended for
     * him. A tick later, so that he is fully in the world and nothing that
     * comes with the join undoes it again.
     */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (leftBehind(player.getUniqueId()) == null) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && !plugin.isInCameraMode(player)) {
                restore(player);
            }
        });
    }

    /**
     * The same for everybody already online when the plugin starts, which
     * only happens when it is started by hand on a running server.
     */
    public void restoreOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (leftBehind(player.getUniqueId()) != null) {
                restore(player);
            }
        }
    }

    /**
     * Gives a player back what his file holds and puts him at his body.
     *
     * <p>His inventory is replaced and not added to, so nothing turns up
     * twice: if the server never saved him in camera mode, he simply gets the
     * same things again. The effects go the same way - the ones of camera
     * mode, invisibility and night vision, are taken off with whatever else
     * he wears.</p>
     *
     * <p>A file that cannot be read is moved aside instead of deleted, so that
     * nothing in it is lost and somebody can still look into it.</p>
     */
    private void restore(Player player) {
        Path path = leftBehind(player.getUniqueId());
        if (path == null) {
            return;
        }
        YamlConfiguration file = new YamlConfiguration();
        try {
            file.loadFromString(Files.readString(path, StandardCharsets.UTF_8));
            apply(player, file);
        } catch (IOException | InvalidConfigurationException | RuntimeException ex) {
            keepBroken(player, path, ex);
            return;
        }
        // The same as at the end of camera mode: the state the world loaded
        // him in is still the one on the disk.
        saveNow(player);
        try {
            Files.deleteIfExists(path);
        } catch (IOException ex) {
            log.log(Level.WARNING, "Crash protection: the file of " + player.getName()
                    + " was given back but could not be deleted: " + path + " (" + ex + ")");
        }
        log.log(Level.INFO, "Crash protection: " + player.getName()
                + " was in cam mode when the server went down and got his things back.");
        messages.sendMessage(player, "crash-restored");
    }

    private void apply(Player player, YamlConfiguration file) {
        ItemStack[] contents = items(player, file.getList("inventory", List.of()));
        List<?> modeInventory = file.getList("mode-inventory");
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        List<PotionEffect> effects = new ArrayList<>();
        for (Object entry : file.getList("effects", List.of())) {
            if (entry instanceof PotionEffect effect) {
                effects.add(effect);
            }
        }
        GameMode gameMode;
        try {
            gameMode = GameMode.valueOf(file.getString("game-mode", "SURVIVAL").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            gameMode = GameMode.SURVIVAL;
        }
        // The game mode before his things, as at the end of camera mode: a
        // plugin keeping an inventory for each game mode puts away what it
        // gave him for the one of the camera, and his own come after it. A
        // file from before that was kept has none, and nothing is put away.
        if (modeInventory != null) {
            player.getInventory().setContents(items(player, modeInventory));
        } else {
            player.getInventory().clear();
        }
        player.setFlying(false);
        player.setAllowFlight(false);
        FlightAside.changeGameMode(plugin, player, gameMode);
        player.getInventory().clear();
        player.getInventory().setContents(contents);
        player.updateInventory();
        // After the game mode as well, for a plugin that keeps the effects
        // with it. With the hearts they stood for, as when camera mode ends. A
        // file from before they were kept has none.
        PausedEffects.giveBack(player, effects,
                file.isDouble("health") ? file.getDouble("health") : null,
                file.isDouble("absorption") ? file.getDouble("absorption") : null);
        player.setGlowing(file.getBoolean("glowing"));
        float flySpeed = (float) file.getDouble("fly-speed", 0.1);
        player.setFlySpeed(Math.max(-1.0f, Math.min(1.0f, flySpeed)));
        // A file from before the fire was kept has none.
        player.setFireTicks(Math.max(0, file.getInt("fire-ticks", 0)));
        // Nor the portal he still stood in, see CameraData.
        player.setPortalCooldown(Math.max(player.getPortalCooldown(), file.getInt("portal-cooldown", 0)));
        WardenWarning warning = WardenWarning.of(file.getIntegerList("warden-warning"));
        if (warning != null) {
            warning.giveTo(player);
        }
        player.setFallDistance(0.0f);
        // What the camera moved before the crash, set back. A file from
        // before the statistics were kept has none.
        ConfigurationSection movement = file.getConfigurationSection("movement-statistics");
        if (movement != null) {
            plugin.getProgressGuard().restoreMovement(player, movement.getValues(false));
        }
        // His team, which a file from before it was kept does not name.
        plugin.getNoCollisionTeam().giveBackAfterCrash(player, file.getString("team"));
        World world = Bukkit.getWorld(file.getString("body.world", ""));
        if (world != null) {
            player.teleport(new Location(world, file.getDouble("body.x"), file.getDouble("body.y"),
                    file.getDouble("body.z"), (float) file.getDouble("body.yaw"),
                    (float) file.getDouble("body.pitch")));
        }
        // Only at his body, as at the end of camera mode: a plugin that lets
        // players fly in a region there would take this for his own flight.
        player.setAllowFlight(file.getBoolean("allow-flight"));
        player.setFlying(file.getBoolean("allow-flight") && file.getBoolean("flying"));
    }

    /** The items of a list in the file, as many as fit into his inventory; anything else is an empty slot. */
    private static ItemStack[] items(Player player, List<?> list) {
        int size = Math.min(list.size(), player.getInventory().getSize());
        ItemStack[] contents = new ItemStack[size];
        for (int i = 0; i < size; i++) {
            contents[i] = list.get(i) instanceof ItemStack item ? item : null;
        }
        return contents;
    }

    /** Moves a file that could not be given back out of the way, under a name that says so. */
    private void keepBroken(Player player, Path path, Exception reason) {
        Path aside = path.resolveSibling(path.getFileName() + ".broken");
        try {
            Files.move(path, aside, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            aside = path;
        }
        log.log(Level.SEVERE, "Crash protection: the file of " + player.getName()
                + " could not be given back, his things from cam mode are still in " + aside
                + " (" + reason + ")");
    }
}
