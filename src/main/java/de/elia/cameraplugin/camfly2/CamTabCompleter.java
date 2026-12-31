package de.elia.cameraplugin.camfly2;

import de.elia.cameraplugin.back.CamBack;
import de.elia.cameraplugin.ban.CamBan;
import de.elia.cameraplugin.list.CamList;
import de.elia.cameraplugin.list.CamListTeleport;
import de.elia.cameraplugin.nightvision.CamNightVision;
import de.elia.cameraplugin.photo.CamPhotoMode;
import de.elia.cameraplugin.photo.PhotoKind;
import de.elia.cameraplugin.sky.CamSky;
import de.elia.cameraplugin.spot.CamSpots;
import de.elia.cameraplugin.stats.CamStats;
import de.elia.cameraplugin.stop.CamStop;
import de.elia.cameraplugin.tour.CamTour;
import de.elia.cameraplugin.tour.TourBans;
import de.elia.cameraplugin.trail.CamTrail;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class CamTabCompleter implements TabCompleter {

    private final CameraPlugin plugin;
    private final CamList camList;
    private final CamStats stats;
    private final CamBack back;
    private final CamListTeleport listTeleport;
    private final CamStop stop;
    private final CamBan ban;
    private final CamTrail trail;
    private final CamSpots spots;
    private final CamPhotoMode photoMode;
    private final CamSky sky;

    public CamTabCompleter(CameraPlugin plugin) {
        this.plugin = plugin;
        this.camList = plugin.getCamList();
        this.stats = plugin.getStats();
        this.back = plugin.getBack();
        this.listTeleport = plugin.getListTeleport();
        this.stop = plugin.getStop();
        this.ban = plugin.getBan();
        this.trail = plugin.getTrail();
        this.spots = plugin.getSpots();
        this.photoMode = plugin.getPhotoMode();
        this.sky = plugin.getSky();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        // A player is offered the commands for admins only while
        // menu.admin-access lets them through as commands; the console always.
        boolean adminCommands = !(sender instanceof Player)
                || plugin.getSettings().menu().adminAccess().allowsCommands();
        boolean ownCommands = !(sender instanceof Player) || plugin.getSettings().menu().access().allowsCommands();
        boolean statsCommand = args.length > 1 && args[0].equalsIgnoreCase("stats") && (ownCommands || adminCommands);
        if (statsCommand && args.length == 2) {
            return statsWords(sender, args[1].toLowerCase(Locale.ROOT));
        }
        if (statsCommand && args.length == 3 && args[1].equalsIgnoreCase("player") && adminCommands) {
            return playerNames(sender, args[2].toLowerCase(Locale.ROOT));
        }
        if (statsCommand && args.length == 3 && args[1].equalsIgnoreCase("reset") && adminCommands
                && resetsOthers(sender)) {
            return onlineNames(args[2].toLowerCase(Locale.ROOT));
        }
        boolean tpCommand = args.length > 1 && args[0].equalsIgnoreCase("tp") && listTeleport.mayUse(sender)
                && adminCommands;
        if (tpCommand && args.length == 2) {
            return cameraNames(sender, args[1].toLowerCase(Locale.ROOT));
        }
        if (tpCommand && args.length == 3) {
            return startingWith(args[2].toLowerCase(Locale.ROOT), "camera", "body");
        }
        boolean banCommand = args.length > 1 && args[0].equalsIgnoreCase("ban") && ban.mayUse(sender)
                && adminCommands;
        if (banCommand && args.length == 2) {
            String partial = args[1].toLowerCase(Locale.ROOT);
            List<String> names = new ArrayList<>(startingWith(partial, "all"));
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(partial)) {
                    names.add(player.getName());
                }
            }
            return names;
        }
        if (banCommand && args.length == 3) {
            return startingWith(args[2].toLowerCase(Locale.ROOT), "30m", "1h", "1d", "7d");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("unban") && ban.mayUse(sender) && adminCommands) {
            String partial = args[1].toLowerCase(Locale.ROOT);
            List<String> names = new ArrayList<>();
            if (ban.everybodyBanned() && "all".startsWith(partial)) {
                names.add("all");
            }
            for (String name : ban.bannedNames()) {
                if (name.toLowerCase(Locale.ROOT).startsWith(partial)) {
                    names.add(name);
                }
            }
            return names;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("stop") && stop.mayUse(sender) && adminCommands) {
            String partial = args[1].toLowerCase(Locale.ROOT);
            List<String> names = new ArrayList<>(startingWith(partial, "all"));
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (plugin.isInCameraMode(player) && player.getName().toLowerCase(Locale.ROOT).startsWith(partial)) {
                    names.add(player.getName());
                }
            }
            return names;
        }
        boolean trailCommand = args.length > 1 && args[0].equalsIgnoreCase("trail") && trail.mayUse(sender)
                && adminCommands;
        if (trailCommand && args.length == 2) {
            String partial = args[1].toLowerCase(Locale.ROOT);
            List<String> names = new ArrayList<>();
            for (String name : trail.recordedNames()) {
                if (name.toLowerCase(Locale.ROOT).startsWith(partial)) {
                    names.add(name);
                }
            }
            return names;
        }
        if (trailCommand && args.length == 3) {
            return startingWith(args[2].toLowerCase(Locale.ROOT), trail.choicesFor(args[1]).toArray(new String[0]));
        }
        Player player = sender instanceof Player p && p.hasPermission("camplugin.use") ? p : null;
        // What the menu offers as well is only offered as a command while
        // menu.access lets the commands through.
        Player own = player != null && plugin.getSettings().menu().access().allowsCommands() ? player : null;
        boolean sharing = plugin.getSettings().spots().sharing();
        boolean spotCommand = args.length > 1 && args[0].equalsIgnoreCase("spot") && own != null && spots.isEnabled();
        // A name of a spot may have spaces: what he has typed of it, over
        // several words, is matched as one, see restOf.
        String spotWord = spotCommand ? args[1].toLowerCase(Locale.ROOT) : "";
        if (spotCommand && args.length == 2) {
            List<String> words = new ArrayList<>(
                    startingWith(spotWord, "set", "delete", "list"));
            if (sharing) {
                words.addAll(startingWith(spotWord, "share", "unshare"));
                if (!spots.openOffers(own).isEmpty()) {
                    words.addAll(startingWith(spotWord, "accept"));
                }
                if (!spots.declinableLabels(own).isEmpty()) {
                    words.addAll(startingWith(spotWord, "decline"));
                }
                if (!spots.likeableLabels(own).isEmpty()) {
                    words.addAll(startingWith(spotWord, "like"));
                }
            }
            words.addAll(restOf(spots.jumpNames(own), args, 1));
            words.addAll(restOf(spots.sharedLabels(own), args, 1));
            return words;
        }
        if (spotCommand && !CamSpots.WORDS.contains(spotWord)) {
            List<String> words = new ArrayList<>(restOf(spots.jumpNames(own), args, 1));
            words.addAll(restOf(spots.sharedLabels(own), args, 1));
            return words;
        }
        if (spotCommand && spotWord.equals("delete")) {
            return restOf(spots.names(own), args, 2);
        }
        if (spotCommand && sharing && spotWord.equals("accept")) {
            return restOf(spots.offerLabels(own), args, 2);
        }
        if (spotCommand && sharing && spotWord.equals("decline")) {
            return restOf(spots.declinableLabels(own), args, 2);
        }
        if (spotCommand && sharing && spotWord.equals("like")) {
            return restOf(spots.likeableLabels(own), args, 2);
        }
        if (spotCommand && sharing && (spotWord.equals("share") || spotWord.equals("unshare"))) {
            // The name, word by word - and once the words before this one
            // are the whole name of a spot of his, the player.
            List<String> words = new ArrayList<>(restOf(spots.names(own), args, 2));
            String spot = args.length > 3 ? String.join(" ", Arrays.copyOfRange(args, 2, args.length - 1)) : null;
            if (spot != null && isSpotOf(own, spot)) {
                String partial = args[args.length - 1];
                if (spotWord.equals("unshare")) {
                    words.addAll(matching(spots.sharedNames(own, spot), partial));
                } else {
                    List<String> names = new ArrayList<>(startingWith(partial.toLowerCase(Locale.ROOT), "all"));
                    for (Player other : Bukkit.getOnlinePlayers()) {
                        if (!other.equals(own) && plugin.getPhotoMode().sees(own, other)) {
                            names.add(other.getName());
                        }
                    }
                    words.addAll(matching(names, partial));
                }
            }
            return words;
        }
        CamTour tour = plugin.getTour();
        // One kept from leading invites nobody, whoever is near him.
        boolean leads = own != null && plugin.getTourModeration().may(own, TourBans.What.LEAD);
        if (args.length == 2 && CamCommand.isFollowWord(args[0]) && own != null && tour.isEnabled()) {
            List<String> words = new ArrayList<>();
            if (tour.viewWorks()) {
                words.add("view");
            }
            if (tour.guideOf(own) != null) {
                words.add("leave");
            } else {
                if (leads && !tour.candidates(own).isEmpty()) {
                    words.add("invite");
                }
                if (!tour.invitationsOf(own).isEmpty()) {
                    words.addAll(List.of("accept", "decline"));
                }
                if (tour.isGuiding(own)) {
                    words.addAll(List.of("kick", "end"));
                }
            }
            return startingWith(args[1].toLowerCase(Locale.ROOT), words.toArray(new String[0]));
        }
        if (args.length == 3 && CamCommand.isFollowWord(args[0]) && own != null && tour.isEnabled()) {
            List<Player> whom = switch (args[1].toLowerCase(Locale.ROOT)) {
                case "invite" -> leads ? tour.candidates(own) : List.of();
                case "accept", "decline" -> tour.invitationsOf(own);
                case "kick" -> tour.guestsOf(own);
                default -> List.of();
            };
            List<String> names = new ArrayList<>();
            // Everybody at once, while there is anybody to invite that way.
            if (args[1].equalsIgnoreCase("invite") && !tour.invitable(own).isEmpty()) {
                names.add(CamTour.ALL);
            }
            for (Player other : whom) {
                names.add(other.getName());
            }
            return matching(names, args[2]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("time") && own != null && sky.mayUseTime()) {
            return startingWith(args[1].toLowerCase(Locale.ROOT), CamSky.timeWords());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("weather") && own != null && sky.mayUseWeather()) {
            return startingWith(args[1].toLowerCase(Locale.ROOT), CamSky.weatherWords());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("photo") && own != null && photoMode.isEnabled()) {
            return startingWith(args[1].toLowerCase(Locale.ROOT), PhotoKind.words().toArray(new String[0]));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("nightvision") && own != null
                && plugin.getSettings().isNightVisionPlayerChoice()) {
            return startingWith(args[1].toLowerCase(Locale.ROOT), CamNightVision.words());
        }
        if (args.length != 1) {
            return Collections.emptyList();
        }
        String partial = args[0].toLowerCase(Locale.ROOT);
        List<String> completions = new ArrayList<>();
        // Only offered where they do something: back to a player in camera
        // mode, nightvision, photo, time, weather and spot while they are on -
        // what photo mode hides is picked before camera mode as well.
        if (own != null && back.mayUse(own) && "back".startsWith(partial)) {
            completions.add("back");
        }
        if (own != null && plugin.getSettings().isNightVisionPlayerChoice() && "nightvision".startsWith(partial)) {
            completions.add("nightvision");
        }
        if (own != null && photoMode.isEnabled() && "photo".startsWith(partial)) {
            completions.add("photo");
        }
        if (own != null && spots.isEnabled() && "spot".startsWith(partial)) {
            completions.add("spot");
        }
        if (own != null && sky.mayUseTime() && "time".startsWith(partial)) {
            completions.add("time");
        }
        if (own != null && sky.mayUseWeather() && "weather".startsWith(partial)) {
            completions.add("weather");
        }
        if (own != null && plugin.getResume().hasFlight(own) && "resume".startsWith(partial)) {
            completions.add("resume");
        }
        // Offered under its new name only; /cam tour goes all the same.
        if (own != null && plugin.getTour().isEnabled() && "follow".startsWith(partial)
                && (plugin.getTour().canLead(own) || !plugin.getTour().invitationsOf(own).isEmpty())) {
            completions.add("follow");
        }
        if (player != null && plugin.getMenu().isOpenable() && "menu".startsWith(partial)) {
            completions.add("menu");
        }
        if (adminCommands && camList.mayUse(sender) && "list".startsWith(partial)) {
            completions.add("list");
        }
        // The console is neither a player nor an operator, but may reload all
        // the same - so it is offered the reload as well.
        if ((!(sender instanceof Player) || sender.isOp()) && "reload".startsWith(partial)) {
            completions.add("reload");
        }
        if (((ownCommands && stats.showsAnything())
                || (adminCommands && ((stats.showsAnything() && stats.mayViewOthers(sender)) || resetsOthers(sender))))
                && "stats".startsWith(partial)) {
            completions.add("stats");
        }
        if (adminCommands && stop.mayUse(sender) && "stop".startsWith(partial)) {
            completions.add("stop");
        }
        if (adminCommands && ban.mayUse(sender)) {
            completions.addAll(startingWith(partial, "ban", "banlist", "unban"));
        }
        if (adminCommands && listTeleport.mayUse(sender) && "tp".startsWith(partial)) {
            completions.add("tp");
        }
        if (adminCommands && trail.mayUse(sender) && "trail".startsWith(partial)) {
            completions.add("trail");
        }
        return completions;
    }

    private static List<String> startingWith(String partial, String... words) {
        List<String> matches = new ArrayList<>();
        for (String word : words) {
            if (word.startsWith(partial)) {
                matches.add(word);
            }
        }
        return matches;
    }

    /** The words that begin like the partial one, capitals not counting. */
    private static List<String> matching(List<String> words, String partial) {
        String start = partial.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String word : words) {
            if (word.toLowerCase(Locale.ROOT).startsWith(start)) {
                matches.add(word);
            }
        }
        return matches;
    }

    /**
     * Names that may have spaces - of spots, {@code Owner:spot} -, completed
     * over the words of the command from one on: those that begin with all
     * he has typed of them, capitals not counting. As only the last word is
     * replaced, each comes from where that word begins - after
     * {@code /cam spot Mein H} the name {@code Mein Haus} comes as
     * {@code Haus}.
     */
    private static List<String> restOf(List<String> names, String[] args, int from) {
        String typed = String.join(" ", Arrays.copyOfRange(args, from, args.length));
        int cut = typed.length() - args[args.length - 1].length();
        List<String> matches = new ArrayList<>();
        for (String name : names) {
            if (name.length() >= typed.length() && name.regionMatches(true, 0, typed, 0, typed.length())) {
                matches.add(name.substring(cut));
            }
        }
        return matches;
    }

    /** Whether he has a spot of this name, capitals not counting. */
    private boolean isSpotOf(Player player, String name) {
        for (String own : spots.names(player)) {
            if (own.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    /** The players in camera mode, for {@code /cam tp <name>} - nobody's own. */
    private List<String> cameraNames(CommandSender sender, String partial) {
        List<String> names = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (plugin.isInCameraMode(player) && !player.equals(sender)
                    && player.getName().toLowerCase(Locale.ROOT).startsWith(partial)) {
                names.add(player.getName());
            }
        }
        return names;
    }

    /**
     * What may follow {@code /cam stats}: {@code player} for whoever may look
     * at somebody else, while there is anything to see, {@code reset} for a
     * player and for whoever may reset somebody else, while there are
     * statistics to reset.
     */
    private List<String> statsWords(CommandSender sender, String partial) {
        List<String> words = new ArrayList<>();
        boolean player = sender instanceof Player;
        if ((!player || plugin.getSettings().menu().adminAccess().allowsCommands())
                && stats.showsAnything() && stats.mayViewOthers(sender) && "player".startsWith(partial)) {
            words.add("player");
        }
        boolean own = player && plugin.getSettings().menu().access().allowsCommands()
                && plugin.getSettings().statistics().enabled();
        boolean others = (!player || plugin.getSettings().menu().adminAccess().allowsCommands())
                && resetsOthers(sender);
        if ((own || others) && "reset".startsWith(partial)) {
            words.add("reset");
        }
        return words;
    }

    /**
     * Whether {@code /cam stats reset <name>} does anything for him: with
     * the statistics on and the right to reset those of others.
     */
    private boolean resetsOthers(CommandSender sender) {
        return plugin.getSettings().statistics().enabled() && stats.mayResetOthers(sender);
    }

    /**
     * The players online, for {@code /cam stats player <name>} - offered
     * only to whoever may name somebody there.
     */
    private List<String> playerNames(CommandSender sender, String partial) {
        if (!stats.showsAnything() || !stats.mayViewOthers(sender)) {
            return Collections.emptyList();
        }
        return onlineNames(partial);
    }

    /** The names of the players online that begin like the partial one, for a command that names one. */
    private static List<String> onlineNames(String partial) {
        List<String> names = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().toLowerCase(Locale.ROOT).startsWith(partial)) {
                names.add(player.getName());
            }
        }
        return names;
    }
}
