package de.elia.cameraplugin.ban;

import de.elia.cameraplugin.camfly2.CameraPlugin;
import de.elia.cameraplugin.camfly2.PluginPart;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.session.EndReason;
import de.elia.cameraplugin.stats.CamStats;
import de.elia.cameraplugin.timelimit.CamTimeLimit;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * {@code /cam ban}, {@code /cam unban} and {@code /cam banlist}: keeps single
 * players out of camera mode, or everybody at once - during an event, say.
 * Whoever has {@value #PERMISSION} may use them, and the console; the bans
 * themselves are kept by {@link BanList}. Until the seventh tidying up the
 * section {@code cam-ban} had a switch of its own as well, which the right
 * says alone - as with {@code /cam stop}.
 *
 * <ul>
 *   <li>{@code /cam ban <player> [time] [reason]} - one player, for good or
 *       for a while</li>
 *   <li>{@code /cam ban all [time] [reason]} - everybody but those with
 *       {@value #BYPASS}</li>
 *   <li>{@code /cam unban <player>} and {@code /cam unban all} - lifts the
 *       one or the other; the ban of everybody leaves the single ones as they
 *       are</li>
 *   <li>{@code /cam banlist} - who is banned, for how long still, by whom and
 *       why</li>
 * </ul>
 *
 * <p>A ban ends a running camera mode at once, the way {@code /cam stop}
 * does, and is checked first of all when somebody tries to start one. A ban
 * of a single player holds for everybody, operators included: it is meant
 * for him by name. Banning again whom a ban holds already changes his ban:
 * the new time and reason take the place of the old ones, and the texts say
 * so - to him, whether he has to wait longer or less, or whether it is for
 * good now or not any more.</p>
 */
public final class CamBan implements PluginPart {

    /** The right the commands ask for. Operators have it by default. */
    public static final String PERMISSION = "camplugin.ban";

    /** Whoever has this right is not kept out by the ban of everybody. Operators have it by default. */
    public static final String BYPASS = "camplugin.ban.bypass";

    /** The word that stands for everybody. */
    private static final String ALL = "all";

    private final CameraPlugin plugin;
    private final Messages messages;
    private final BanList bans;

    public CamBan(CameraPlugin plugin, BanList bans) {
        this.plugin = plugin;
        this.messages = plugin.getMessages();
        this.bans = bans;
    }

    /**
     * Whether this sender may ban and unban: a player with the right of the
     * commands, and the console, which is the server.
     */
    public boolean mayUse(CommandSender sender) {
        return !(sender instanceof Player player) || player.hasPermission(PERMISSION);
    }

    /**
     * Checks whether a ban keeps the player out of camera mode. Asked before
     * anything else at the start: waiting or going somewhere else does not
     * help a banned player.
     *
     * @return whether he may start; if not, he has been told why and for how
     *         long still
     */
    public boolean checkStart(Player player) {
        long now = System.currentTimeMillis();
        BanList.Ban ban = bans.get(player.getUniqueId());
        if (ban != null) {
            messages.sendMessage(player, "banned", "{time}", messageTime(ban, now), "{reason}", messageReason(ban));
            return false;
        }
        BanList.Ban everybody = bans.everybody();
        if (everybody != null && !player.hasPermission(BYPASS)) {
            messages.sendMessage(player, "banned-everybody", "{time}", messageTime(everybody, now),
                    "{reason}", messageReason(everybody));
            return false;
        }
        return true;
    }

    /** {@code /cam ban}, with what follows it. */
    public void ban(CommandSender sender, String[] args) {
        if (!checkUse(sender)) {
            return;
        }
        if (args.length == 0) {
            messages.sendConfiguredMessage(sender, "ban-usage");
            return;
        }
        long now = System.currentTimeMillis();
        long until = 0L;
        int reasonFrom = 1;
        if (args.length > 1 && BanTime.isTime(args[1])) {
            long lasting = BanTime.millis(args[1]);
            if (lasting == 0L) {
                // 0m, say: over before it began, and no ban for good either.
                messages.sendConfiguredMessage(sender, "ban-usage");
                return;
            }
            until = now + lasting;
            reasonFrom = 2;
        }
        String reason = String.join(" ", Arrays.copyOfRange(args, reasonFrom, args.length)).trim();
        if (args[0].equalsIgnoreCase(ALL)) {
            giveEverybody(sender, now, until, reason);
            return;
        }
        OfflinePlayer target = CamStats.find(args[0]);
        if (target == null) {
            messages.sendConfiguredMessage(sender, "ban-unknown-player", "{player}", args[0]);
            return;
        }
        give(sender, target, args[0], now, until, reason);
    }

    /**
     * A ban from the menu, the same as {@code /cam ban}: the time in minutes,
     * 0 for good, and the reason as it was written - one that begins with a
     * word such as 2h included, which the command would take for the time.
     *
     * @param playerId the player, or {@code null} for everybody
     * @param shown    his name as the menu shows it
     */
    public void ban(CommandSender sender, UUID playerId, String shown, long minutes, String reason) {
        if (!checkUse(sender)) {
            return;
        }
        long now = System.currentTimeMillis();
        long until = minutes > 0L ? now + BanTime.minutes(minutes) : 0L;
        if (playerId == null) {
            giveEverybody(sender, now, until, reason.trim());
        } else {
            give(sender, Bukkit.getOfflinePlayer(playerId), shown, now, until, reason.trim());
        }
    }

    /** Bans everybody until then - 0 for good -, or changes the ban of everybody that holds already. */
    private void giveEverybody(CommandSender sender, long now, long until, String reason) {
        String by = name(sender);
        BanList.Ban old = bans.everybody();
        boolean change = old != null;
        BanList.Ban ban = new BanList.Ban(null, until, reason, by);
        bans.banEverybody(ban);
        for (Player player : plugin.getTour().followersFirst(Bukkit.getOnlinePlayers())) {
            if (player.equals(sender) || player.hasPermission(BYPASS)) {
                continue;
            }
            if (plugin.isInCameraMode(player)) {
                plugin.exitCameraMode(player, EndReason.BAN);
            }
            messages.sendMessage(player, change ? BanTime.changed("banned-everybody-changed-", old, ban)
                            : "banned-everybody-now", "{player}", by, "{time}", messageTime(ban, now),
                    "{reason}", messageReason(ban), "{date}", date(ban), "{diff}", BanTime.difference(old, ban));
        }
        messages.sendConfiguredMessage(sender, change ? "ban-everybody-changed" : "ban-everybody-done",
                "{time}", messageTime(ban, now), "{reason}", messageReason(ban));
    }

    /**
     * Bans a player until then - 0 for good -, or changes the ban that holds
     * already.
     *
     * @param who the name he was given by, for one the server knows none of
     */
    private void give(CommandSender sender, OfflinePlayer target, String who, long now, long until, String reason) {
        String by = name(sender);
        String name = target.getName() != null ? target.getName() : who;
        BanList.Ban old = bans.get(target.getUniqueId());
        boolean change = old != null;
        BanList.Ban ban = new BanList.Ban(name, until, reason, by);
        bans.ban(target.getUniqueId(), ban);
        Player online = target.getPlayer();
        if (online != null) {
            if (plugin.isInCameraMode(online)) {
                plugin.exitCameraMode(online, EndReason.BAN);
            }
            messages.sendMessage(online, change ? BanTime.changed("banned-changed-", old, ban) : "banned-now",
                    "{player}", by, "{time}", messageTime(ban, now), "{reason}", messageReason(ban),
                    "{date}", date(ban), "{diff}", BanTime.difference(old, ban));
        }
        messages.sendConfiguredMessage(sender, change ? "ban-changed" : "ban-done", "{player}", name,
                "{time}", messageTime(ban, now), "{reason}", messageReason(ban));
    }

    /** {@code /cam unban}, with what follows it. */
    public void unban(CommandSender sender, String[] args) {
        if (!checkUse(sender)) {
            return;
        }
        if (args.length != 1) {
            messages.sendConfiguredMessage(sender, "ban-usage");
            return;
        }
        if (args[0].equalsIgnoreCase(ALL)) {
            if (!bans.unbanEverybody()) {
                messages.sendConfiguredMessage(sender, "unban-everybody-none");
                return;
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (!player.equals(sender) && !player.hasPermission(BYPASS)) {
                    messages.sendMessage(player, "unbanned-everybody-now", "{player}", name(sender));
                }
            }
            messages.sendConfiguredMessage(sender, "unban-everybody-done");
            return;
        }
        lift(sender, bannedId(args[0]), args[0]);
    }

    /** Lifts the ban of a player from the menu, the same as {@code /cam unban}. */
    public void unban(CommandSender sender, UUID playerId, String shown) {
        if (checkUse(sender)) {
            lift(sender, playerId, shown);
        }
    }

    private void lift(CommandSender sender, UUID id, String who) {
        if (id == null || !bans.unban(id)) {
            messages.sendConfiguredMessage(sender, "unban-not-banned", "{player}", who);
            return;
        }
        Player online = Bukkit.getPlayer(id);
        if (online != null) {
            messages.sendMessage(online, "unbanned-now", "{player}", name(sender));
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(id);
        messages.sendConfiguredMessage(sender, "unban-done",
                "{player}", target.getName() != null ? target.getName() : who);
    }

    /** {@code /cam banlist}: the ban of everybody first, then the single players in the order they were banned. */
    public void list(CommandSender sender) {
        if (!checkUse(sender)) {
            return;
        }
        long now = System.currentTimeMillis();
        BanList.Ban everybody = bans.everybody();
        Map<UUID, BanList.Ban> players = bans.players();
        if (everybody == null && players.isEmpty()) {
            messages.sendConfiguredMessage(sender, "banlist-empty");
            return;
        }
        messages.sendConfiguredMessage(sender, "banlist-header",
                "{count}", String.valueOf(players.size() + (everybody != null ? 1 : 0)));
        if (everybody != null) {
            messages.sendConfiguredMessage(sender, "banlist-everybody", "{time}", time(everybody, now),
                    "{by}", everybody.by(), "{reason}", listReason(everybody));
        }
        players.forEach((id, ban) -> messages.sendConfiguredMessage(sender, "banlist-entry",
                "{player}", nameOf(id, ban),
                "{time}", time(ban, now), "{by}", ban.by(), "{reason}", listReason(ban)));
    }

    /**
     * The name a player was banned under. One written into the file by hand
     * may have none there: the name the server knows him by then, or his id.
     */
    private static String nameOf(UUID id, BanList.Ban ban) {
        if (ban.name() != null) {
            return ban.name();
        }
        String known = Bukkit.getOfflinePlayer(id).getName();
        return known != null ? known : id.toString();
    }

    /** The banned players by their id, each with his name, in the order they were banned. For the menu. */
    public Map<UUID, String> bannedPlayers() {
        Map<UUID, String> names = new LinkedHashMap<>();
        bans.players().forEach((id, ban) -> names.put(id, nameOf(id, ban)));
        return names;
    }

    /** The names of the banned players, for the tab completion of {@code /cam unban}. */
    public Iterable<String> bannedNames() {
        return bannedPlayers().values();
    }

    /** Whether this player is banned himself, for the menu. */
    public boolean isBanned(UUID playerId) {
        return bans.get(playerId) != null;
    }

    /** The ban of this player, or {@code null} while he is not banned. For the menu, which changes it. */
    public BanList.Ban banOf(UUID playerId) {
        return bans.get(playerId);
    }

    /** The ban of everybody, or {@code null} while there is none. For the menu, which changes it. */
    public BanList.Ban everybodyBan() {
        return bans.everybody();
    }

    /**
     * How the ban of this player stands, the way the texts put it - for how
     * long, and why - or {@code null} while he is not banned. For the menu.
     */
    public String banText(UUID playerId) {
        BanList.Ban ban = bans.get(playerId);
        return ban == null ? null : time(ban, System.currentTimeMillis()) + reason(ban);
    }

    /** How the ban of everybody stands, as {@link #banText} has it, or {@code null} while there is none. */
    public String everybodyBanText() {
        BanList.Ban ban = bans.everybody();
        return ban == null ? null : time(ban, System.currentTimeMillis()) + reason(ban);
    }

    /** Whether there is a ban of everybody, for the tab completion of {@code /cam unban}. */
    public boolean everybodyBanned() {
        return bans.everybody() != null;
    }

    /**
     * Reads the bans at the start and again after {@code /cam reload}, so that changes made in the file by
     * hand count.
     */
    @Override
    public void load() {
        bans.load();
    }

    /** Whether the sender may use the commands, and if not, tells him that it is not his right. */
    private boolean checkUse(CommandSender sender) {
        if (!mayUse(sender)) {
            messages.sendConfiguredMessage(sender, "no-permission");
            return false;
        }
        return true;
    }

    /** How long a ban still holds, the way the texts put it: "for 2h 0m 0s" or "for good". */
    private String time(BanList.Ban ban, long now) {
        return ban.forGood()
                ? messages.getMessage("ban-for-good")
                : messages.getMessage("ban-for").replace("{time}", CamTimeLimit.formatDuration(ban.secondsLeft(now)));
    }

    /** Why, the way the texts put it behind the time, or nothing when no reason was given. */
    private String reason(BanList.Ban ban) {
        return ban.reason().isEmpty() ? "" : messages.getMessage("ban-reason").replace("{reason}", ban.reason());
    }

    /**
     * {@code {time}} in the messages of a ban: as {@link #time} has it, but
     * nothing for a ban for good with a reason - "banned you from cam mode
     * because: ..." says enough then.
     */
    private String messageTime(BanList.Ban ban, long now) {
        return ban.forGood() && !ban.reason().isEmpty() ? "" : time(ban, now);
    }

    /**
     * {@code {reason}} in the messages of a ban: as {@link #reason} has it,
     * without the space in front where {@link #messageTime} leaves the time out.
     */
    private String messageReason(BanList.Ban ban) {
        return ban.forGood() ? reason(ban).stripLeading() : reason(ban);
    }

    /**
     * When a ban ends, as {@code ban-date} writes it, in the time zone of the
     * server; nothing for one for good. A pattern that is none falls back on
     * year, month, day, hour and minute.
     */
    private String date(BanList.Ban ban) {
        if (ban.forGood()) {
            return "";
        }
        ZonedDateTime when = Instant.ofEpochMilli(ban.until()).atZone(ZoneId.systemDefault());
        try {
            return DateTimeFormatter.ofPattern(messages.getMessage("ban-date")).format(when);
        } catch (IllegalArgumentException ex) {
            return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(when);
        }
    }

    /** Why, the way {@code /cam banlist} puts it behind who banned, or nothing when no reason was given. */
    private String listReason(BanList.Ban ban) {
        return ban.reason().isEmpty() ? "" : messages.getMessage("banlist-reason").replace("{reason}", ban.reason());
    }

    /** Who bans, for the texts: a player by his name, the console as {@code console-name}. */
    private String name(CommandSender sender) {
        return sender instanceof Player player ? player.getName() : messages.getMessage("console-name");
    }

    /**
     * The id of a banned player by his name: the name he was banned under,
     * or the one the server knows him by now. Asked in that order, so that a
     * player who changed his name can be unbanned under the old one.
     */
    private UUID bannedId(String name) {
        for (Map.Entry<UUID, BanList.Ban> entry : bans.players().entrySet()) {
            if (name.equalsIgnoreCase(nameOf(entry.getKey(), entry.getValue()))) {
                return entry.getKey();
            }
        }
        OfflinePlayer player = CamStats.find(name);
        return player != null ? player.getUniqueId() : null;
    }
}
