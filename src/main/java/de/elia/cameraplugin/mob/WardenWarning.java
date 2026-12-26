package de.elia.cameraplugin.mob;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.session.CameraData;
import de.elia.cameraplugin.session.SessionTask;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.List;

/**
 * How often sculk shriekers have warned a player of the warden, set aside
 * while he is in camera mode.
 *
 * <p>A shrieker takes everybody within 16 blocks as warned: it looks for the
 * one warned most, adds a warning to his, and gives the result to all of them.
 * The camera is none of them. Next to a friend it would have brought him its
 * own warnings, and the warden with the first shriek - and taken his home,
 * with the body far away.</p>
 *
 * <p>Only Paper has a way to it; on Spigot nothing is set aside.</p>
 *
 * @param level     how often he was warned, 0 to 4
 * @param sinceLast ticks since the last warning, or since it wore off by one
 * @param cooldown  ticks until the next warning can come
 */
public record WardenWarning(int level, int sinceLast, int cooldown) {

    /** After how many ticks without a warning one of them wears off. */
    private static final int WEARS_OFF_AFTER = 12_000;

    private static final long KEEP_OFF_INTERVAL = 20L;

    private static final WardenWarning NONE = new WardenWarning(0, 0, 0);

    private static final Method GET_LEVEL = method("getWardenWarningLevel");
    private static final Method SET_LEVEL = method("setWardenWarningLevel", int.class);
    private static final Method GET_SINCE_LAST = method("getWardenTimeSinceLastWarning");
    private static final Method SET_SINCE_LAST = method("setWardenTimeSinceLastWarning", int.class);
    private static final Method GET_COOLDOWN = method("getWardenWarningCooldown");
    private static final Method SET_COOLDOWN = method("setWardenWarningCooldown", int.class);

    private static final boolean AVAILABLE = GET_LEVEL != null && SET_LEVEL != null && GET_SINCE_LAST != null
            && SET_SINCE_LAST != null && GET_COOLDOWN != null && SET_COOLDOWN != null;

    private static Method method(String name, Class<?>... arguments) {
        try {
            return Player.class.getMethod(name, arguments);
        } catch (NoSuchMethodException ex) {
            return null;
        }
    }

    /** What he has been warned with, taken off him; {@code null} where the server has no way to it. */
    public static WardenWarning takeFrom(Player player) {
        if (!AVAILABLE) {
            return null;
        }
        try {
            WardenWarning own = new WardenWarning((int) GET_LEVEL.invoke(player), (int) GET_SINCE_LAST.invoke(player),
                    (int) GET_COOLDOWN.invoke(player));
            NONE.giveTo(player);
            return own;
        } catch (ReflectiveOperationException ex) {
            return null;
        }
    }

    /**
     * Takes off him what the camera is warned with next to somebody, once a
     * second while his camera mode runs: it would carry the warnings of one
     * player on to the next.
     */
    public static void keepOff(CameraPlugin plugin, Player player, CameraData data) {
        if (!AVAILABLE) {
            return;
        }
        new SessionTask() {
            @Override
            public void run() {
                if (!player.isOnline() || plugin.getCameraPlayers().get(player.getUniqueId()) != data) {
                    cancel();
                    return;
                }
                NONE.giveTo(player);
            }
        }.runTaskTimer(plugin.getSessionTicker(), player, KEEP_OFF_INTERVAL, KEEP_OFF_INTERVAL);
    }

    /** Puts it onto him in place of what the camera was warned with. */
    public void giveTo(Player player) {
        if (!AVAILABLE) {
            return;
        }
        try {
            SET_LEVEL.invoke(player, level);
            SET_SINCE_LAST.invoke(player, sinceLast);
            SET_COOLDOWN.invoke(player, cooldown);
        } catch (ReflectiveOperationException ignored) {
            // Then he keeps what he has.
        }
    }

    /** What is left of it after so many ticks, as it wears off for everybody else. */
    public WardenWarning after(long ticks) {
        long since = sinceLast + Math.max(0L, ticks);
        return new WardenWarning((int) Math.max(0L, level - since / WEARS_OFF_AFTER),
                (int) (since % WEARS_OFF_AFTER), (int) Math.max(0L, cooldown - ticks));
    }

    /** For the crash file, read back by {@link #of}. */
    public List<Integer> values() {
        return List.of(level, sinceLast, cooldown);
    }

    /** From the crash file; {@code null} for one that has none. */
    public static WardenWarning of(List<Integer> values) {
        return values.size() == 3 ? new WardenWarning(values.get(0), values.get(1), values.get(2)) : null;
    }
}
