package de.elia.cameraplugin.tour;

import de.elia.cameraplugin.config.CamSettings;
import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.SettingValues;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The section {@code follow} of the config file, for {@code /cam follow}:
 * how far a follower may fall behind, how many there may be, and what of the
 * leader they see. Called {@code tour} before, which an older file still reads
 * as. See {@link CamSettings#follow()}.
 */
public final class FollowSettings {

    /**
     * The two switches {@code follow.mirror-hands} took the place of, one for
     * each hand. The update of the file merges them; only a file it could not
     * change still has them, and is read as it was written - on only where
     * both were, like the update does.
     */
    public static final List<String> OLD_HAND_SWITCHES = List.of("mirror-main-hand", "mirror-off-hand");

    /**
     * The three switches {@code follow.leader-look} took the place of, for the
     * guide's time of day, weather and night vision. Merged and read the same
     * way as {@link #OLD_HAND_SWITCHES}.
     */
    public static final List<String> OLD_GUIDE_SWITCHES = List.of("guide-time", "guide-weather", "guide-night-vision");

    /**
     * The switch of the swing of the leader's arm, which goes with his hands
     * now, {@code follow.mirror-hands}. The update of the file folds it into
     * that one; only a file it could not change still has it, and is read as
     * it was written - the hands on only where both were, like the update does.
     */
    public static final String OLD_SWING_SWITCH = "mirror-swing";

    /**
     * The switch of the leader's frost, which goes with his effects now,
     * {@code follow.mirror-effects}. Folded and read the same way as
     * {@link #OLD_SWING_SWITCH}.
     */
    public static final String OLD_FROST_SWITCH = "mirror-frost";

    /**
     * The switch of the item on the leader's head, whose rim - a carved
     * pumpkin's, say - goes with his effects now, as his frost does,
     * {@code follow.mirror-effects}. Folded and read the same way as
     * {@link #OLD_SWING_SWITCH}.
     */
    public static final String OLD_HEAD_SWITCH = "mirror-head";

    /** How many followers one leader takes at once, {@code follow.max-followers}. */
    public static final String MAX_FOLLOWERS = "max-followers";
    /** Whether a follower sees through the eyes of the leader, {@code follow.leader-view}. */
    public static final String LEADER_VIEW = "leader-view";
    /** How the names stand over a leader out of camera mode, {@code follow.leader-name}. */
    public static final String LEADER_NAME = "leader-name";
    /** Whether a follower has the leader's time of day, weather and night vision, {@code follow.leader-look}. */
    public static final String LEADER_LOOK = "leader-look";

    /**
     * The keys of the section that still had the words of {@code /cam tour}
     * until the tenth tidying up - guide for the leader, guests for the
     * followers -, each with its new name. The update of the file moves them;
     * only a file it could not change still has them, and is read as it was
     * written.
     */
    public static final Map<String, String> OLD_NAMES = oldNames();

    private static Map<String, String> oldNames() {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("max-guests", MAX_FOLLOWERS);
        names.put("guide-view", LEADER_VIEW);
        names.put("guide-name", LEADER_NAME);
        names.put("guide-look", LEADER_LOOK);
        return Collections.unmodifiableMap(names);
    }

    /**
     * The widest {@code follow.radius}: about as far as the server sends other
     * players to a client, and a guest is to be seen close by anyway.
     */
    private static final double MAX_TOUR_RADIUS = 128.0;

    /** The longest {@code follow.out-of-reach-seconds} accepts, like {@code signal.lost-seconds}. */
    private static final int MAX_TOUR_OUT_OF_REACH_SECONDS = 60;

    /** The most followers {@code follow.max-followers} lets one leader take. */
    private static final int MAX_TOUR_GUESTS = 100;

    /**
     * The longest {@code follow.invitation-seconds} and
     * {@code follow.invite-cooldown-seconds} accept: an hour.
     */
    private static final int MAX_TOUR_INVITATION_SECONDS = 3600;

    /** The shortest {@code follow.invitation-seconds} accepts: time enough to read it and click. */
    private static final int MIN_TOUR_INVITATION_SECONDS = 5;

    /** Whether {@code /cam follow} lets a camera player show others round, {@code follow.enabled}. */
    private boolean tourEnabled;
    /** How close a camera has to be to be invited, {@code follow.radius}. */
    private double tourRadius;
    /** How long a guest may be out of reach before his tour ends, {@code follow.out-of-reach-seconds}. */
    private int tourOutOfReachSeconds;
    /** Whether a guest sees through the eyes of his guide, {@code follow.leader-view}. */
    private boolean tourGuideView;
    /** How close a player out of camera mode has to be to the guide to come along, {@code follow.start-distance}. */
    private double tourStartDistance;
    /** How many guests one tour takes at once, {@code follow.max-followers}; 0 for no limit. */
    private int tourMaxGuests;
    /** How long an invitation holds, {@code follow.invitation-seconds}. */
    private int tourInvitationSeconds;
    /** How long before a guide may invite the same player again, {@code follow.invite-cooldown-seconds}. */
    private int tourInviteCooldownSeconds;
    /** Whether a player out of camera mode may show others round as well, {@code follow.lead-without-cam}. */
    private boolean tourLeadWithoutCam;
    /**
     * Whether the names of a tour take the place of the name tag of a guide
     * out of camera mode, {@code follow.leader-name: replace}, rather than
     * standing over it, {@code above}.
     */
    private boolean tourGuideNameReplaces;
    /** Whether the guests of a guide out of camera mode see his hearts as theirs, {@code follow.mirror-health}. */
    private boolean tourMirrorHealth;
    /**
     * Whether they see the items in his hands in theirs, and their arm with
     * his item swing when his does, {@code follow.mirror-hands}.
     */
    private boolean tourMirrorHands;
    /**
     * Whether they see his effects, his frost and the item on his head as
     * theirs, {@code follow.mirror-effects}.
     */
    private boolean tourMirrorEffects;
    /** Whether they see his experience bar and level as theirs, {@code follow.mirror-experience}. */
    private boolean tourMirrorExperience;
    /**
     * Whether they see all there is to his items - how many are in a stack,
     * their enchantments, their wear and the names he gave them -,
     * {@code follow.mirror-item-details}.
     */
    private boolean tourMirrorItemDetails;
    /** Whether guests in the guide's view are held turned between the ticks too, {@code follow.fine-hold}. */
    private boolean tourFineHold;
    /**
     * Whether the guests see the guide's time of day and weather and have his
     * night vision, {@code follow.leader-look}.
     */
    private boolean tourGuideLook;

    /** {@code cam-time.enabled}, without which the leader's time is not shown either. */
    private final boolean camTimeEnabled;
    /** {@code cam-weather.enabled}, without which the leader's weather is not shown either. */
    private final boolean camWeatherEnabled;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public FollowSettings(ConfigReader config, boolean camTimeEnabled, boolean camWeatherEnabled) {
        this.camTimeEnabled = camTimeEnabled;
        this.camWeatherEnabled = camWeatherEnabled;
        // The section of /cam follow, which was called tour before: an older
        // file is read as it was written.
        String follow = config.renamed(CamSettings.FOLLOW_SECTION, CamSettings.OLD_FOLLOW_SECTION);
        tourEnabled = SettingValues.menuFeature(config, follow + ".enabled");
        tourRadius = config.getDouble(follow + ".radius", 16.0, 1.0, MAX_TOUR_RADIUS);
        tourOutOfReachSeconds = config.getInt(follow + ".out-of-reach-seconds", 5, 1,
                MAX_TOUR_OUT_OF_REACH_SECONDS);
        tourGuideView = config.getBoolean(renamed(config, follow, LEADER_VIEW), true);
        tourStartDistance = config.getDouble(follow + ".start-distance", 16.0, 0.0, CamSettings.MAX_START_DISTANCE);
        tourMaxGuests = config.getInt(renamed(config, follow, MAX_FOLLOWERS), 5, 0, MAX_TOUR_GUESTS);
        tourInvitationSeconds = config.getInt(follow + ".invitation-seconds", 60, MIN_TOUR_INVITATION_SECONDS,
                MAX_TOUR_INVITATION_SECONDS);
        tourInviteCooldownSeconds = config.getInt(follow + ".invite-cooldown-seconds", 60, 0,
                MAX_TOUR_INVITATION_SECONDS);
        tourLeadWithoutCam = config.getBoolean(follow + ".lead-without-cam", true);
        tourGuideNameReplaces = config.getChoice(renamed(config, follow, LEADER_NAME), "replace", "replace", "above")
                .equalsIgnoreCase("replace");
        tourMirrorHealth = config.getBoolean(follow + ".mirror-health", true);
        tourMirrorHands = config.getBoolean(follow + ".mirror-hands", true);
        if (!config.isSet(follow + ".mirror-hands")) {
            for (String hand : OLD_HAND_SWITCHES) {
                tourMirrorHands &= config.getBoolean(follow + "." + hand, true);
            }
        }
        tourMirrorHands &= config.getBoolean(follow + "." + OLD_SWING_SWITCH, true);
        tourMirrorEffects = config.getBoolean(follow + ".mirror-effects", true);
        tourMirrorEffects &= config.getBoolean(follow + "." + OLD_FROST_SWITCH, true);
        tourMirrorEffects &= config.getBoolean(follow + "." + OLD_HEAD_SWITCH, true);
        tourMirrorExperience = config.getBoolean(follow + ".mirror-experience", false);
        tourMirrorItemDetails = config.getBoolean(follow + ".mirror-item-details", false);
        tourFineHold = config.getBoolean(follow + ".fine-hold", true);
        String look = renamed(config, follow, LEADER_LOOK);
        tourGuideLook = config.getBoolean(look, true);
        if (!config.isSet(look)) {
            for (String old : OLD_GUIDE_SWITCHES) {
                tourGuideLook &= config.getBoolean(follow + "." + old, true);
            }
        }
    }

    /**
     * Where a key of the section is read that had another name until the
     * tenth tidying up, see {@link #OLD_NAMES}: under its new name, or under
     * the old one while the file has only that.
     */
    private static String renamed(ConfigReader config, String section, String key) {
        for (Map.Entry<String, String> name : OLD_NAMES.entrySet()) {
            if (name.getValue().equals(key)) {
                return config.renamed(section + "." + key, section + "." + name.getKey());
            }
        }
        return section + "." + key;
    }

    /** Whether {@code /cam follow} is there. */
    public boolean enabled() {
        return tourEnabled;
    }

    /** How close, camera to camera, a player has to be to be invited to a tour, in blocks. */
    public double radius() {
        return tourRadius;
    }

    /** How long the guide may be out of a guest's reach before the tour ends for him, in seconds. */
    public int outOfReachSeconds() {
        return tourOutOfReachSeconds;
    }

    /** Whether a guest may see through the eyes of his guide, where the server lets it. */
    public boolean guideView() {
        return tourGuideView;
    }

    /**
     * How close, in blocks, a player out of camera mode has to be to the
     * guide's camera to accept an invitation, which starts camera mode for
     * him; 0 while only who is in camera mode may come along.
     */
    public double startDistance() {
        return tourStartDistance;
    }

    /** How many guests one tour takes at once; 0 for no limit. */
    public int maxGuests() {
        return tourMaxGuests;
    }

    /** How long an invitation holds, in seconds. */
    public int invitationSeconds() {
        return tourInvitationSeconds;
    }

    /** How long after inviting a player a guide may not invite him again, in seconds; 0 at once. */
    public int inviteCooldownSeconds() {
        return tourInviteCooldownSeconds;
    }

    /** Whether a player out of camera mode may show others round as well, while he builds, say. */
    public boolean leadWithoutCam() {
        return tourLeadWithoutCam;
    }

    /**
     * Whether the names of a tour take the place of the name tag of a guide
     * out of camera mode; otherwise they stand over it.
     */
    public boolean guideNameReplacing() {
        return tourGuideNameReplaces;
    }

    /** Whether the guests of a guide out of camera mode see his hearts on their screen. */
    public boolean mirrorHealth() {
        return tourMirrorHealth;
    }

    /**
     * Whether they see the items in his hands in theirs, the main hand and the
     * off hand - and their arm with his item swing when his does.
     */
    public boolean mirrorHands() {
        return tourMirrorHands;
    }

    /**
     * Whether the guests see the guide's effects as theirs, his frost, and the
     * item on his head - a carved pumpkin, say - on theirs.
     */
    public boolean mirrorEffects() {
        return tourMirrorEffects;
    }

    /** Whether the guests see the guide's experience bar and level as theirs. */
    public boolean mirrorExperience() {
        return tourMirrorExperience;
    }

    /**
     * Whether the guests see all there is to the guide's items: how many are
     * in the stacks in his hands - in their hotbar, and in his where they see
     * through his eyes -, which enchantments they have, how worn they are and
     * the names he gave them, at an anvil say. Otherwise each of them looks as
     * one, only glinting where it is enchanted, as new and with the item's own
     * name, as the game calls it. One switch for the four since there were
     * four, {@code mirror-count}, {@code -enchantments}, {@code -durability}
     * and {@code -name}.
     */
    public boolean mirrorItemDetails() {
        return tourMirrorItemDetails;
    }

    /** Whether guests who see through the guide's eyes are held turned between the ticks too. */
    public boolean fineHold() {
        return tourFineHold;
    }

    /**
     * Whether the guests see the time of day of their guide: the one he
     * sees in camera mode, the time of the world while he is out of it. With
     * {@code follow.leader-look}, and only while {@code cam-time} lets anybody
     * have a time of his own.
     */
    public boolean guideTime() {
        return tourGuideLook && camTimeEnabled;
    }

    /**
     * Whether the guests see the weather of their guide, the way
     * {@link #guideTime()} has it: with {@code follow.leader-look}, while
     * {@code cam-weather} is on.
     */
    public boolean guideWeather() {
        return tourGuideLook && camWeatherEnabled;
    }

    /**
     * Whether the guests have the night vision of their guide: the mode that
     * holds for him in camera mode, none while he is out of it. With
     * {@code follow.leader-look}.
     */
    public boolean guideNightVision() {
        return tourGuideLook;
    }
}
