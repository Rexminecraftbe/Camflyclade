package de.elia.cameraplugin.config;

import de.elia.cameraplugin.afk.AfkSettings;
import de.elia.cameraplugin.area.AreaRuleLevel;
import de.elia.cameraplugin.area.CamAreaRules;
import de.elia.cameraplugin.bedrock.BedrockSettings;
import de.elia.cameraplugin.body.BodyAlarmSettings;
import de.elia.cameraplugin.body.MovementSensitivity;
import de.elia.cameraplugin.cost.StartCostSettings;
import de.elia.cameraplugin.display.ActionBarSettings;
import de.elia.cameraplugin.display.NameMode;
import de.elia.cameraplugin.display.ParticleSettings;
import de.elia.cameraplugin.fire.CamFireGuard;
import de.elia.cameraplugin.menu.AdminButton;
import de.elia.cameraplugin.menu.MenuButton;
import de.elia.cameraplugin.menu.MenuSettings;
import de.elia.cameraplugin.mirrordamage.MirrorDamageSettings;
import de.elia.cameraplugin.ore.OreSettings;
import de.elia.cameraplugin.photo.PhotoSettings;
import de.elia.cameraplugin.resume.ResumeSettings;
import de.elia.cameraplugin.session.CameraModeSettings;
import de.elia.cameraplugin.sound.CamSound;
import de.elia.cameraplugin.sound.SoundSettings;
import de.elia.cameraplugin.spot.SpotSettings;
import de.elia.cameraplugin.start.CamSafetySettings;
import de.elia.cameraplugin.stats.StatsSettings;
import de.elia.cameraplugin.timelimit.TimeLimitSettings;
import de.elia.cameraplugin.tour.FollowSettings;
import org.bukkit.Bukkit;
import org.bukkit.block.data.BlockData;
import org.bukkit.boss.BarColor;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * What changed in the layout of {@code config.yml} since a file of an older
 * version was written, for {@link ConfigUpdater}.
 *
 * <p>Needed only where adding the missing keys would change what a file
 * means. A key that is simply new needs nothing here - the file is read with
 * its default until then, and gets the same default written into it. A key
 * whose absence means something does: a renamed one is read under its old
 * name as long as the new one is missing, and a new switch whose default
 * differs from what an older file did is read as that file did without it,
 * see {@link CamSettings}.</p>
 *
 * <p>Those are run on every file, {@link ConfigUpdater.Migration#ALWAYS}: the
 * file shows whether it needs them, just as {@link CamSettings} reads it
 * whatever its {@code config-version} says. That version is for a change the
 * file does not show - a value that comes to mean something else. Such a
 * change is run on files below its version; a file without
 * {@code config-version} counts as version 0, the files of every version
 * before there was one.</p>
 */
final class ConfigMigrations {

    private ConfigMigrations() {
    }

    /** The changes, in the order of their versions. */
    static final List<ConfigUpdater.Migration> CONFIG = config(ConfigMigrations::passableOnServer);

    /**
     * The changes, with what tells a block that can be walked through, see
     * {@link #oneWayEach}: the server knows its blocks, a test without one
     * says it itself.
     */
    static List<ConfigUpdater.Migration> config(Predicate<String> passable) {
        return List.of(
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, file -> {
                // /cam tour became /cam follow, and its section, its sounds
                // and its buttons in the menu were renamed with it.
                file.rename(CamSettings.OLD_FOLLOW_SECTION, CamSettings.FOLLOW_SECTION);
                file.rename("sounds.tour-invite", "follow-invite");
                file.rename("sounds.tour-reach", "follow-reach");
                // Its keys that still spoke of the guide and the guests of a
                // tour speak of the leader and his followers since the tenth
                // tidying up. Moved here, first, so that every change after it
                // finds them under the names of now.
                for (Map.Entry<String, String> name : FollowSettings.OLD_NAMES.entrySet()) {
                    file.move(CamSettings.FOLLOW_SECTION + "." + name.getKey(),
                            CamSettings.FOLLOW_SECTION + "." + name.getValue());
                }
                for (MenuButton button : MenuButton.values()) {
                    if (button.oldKey() != null) {
                        file.rename("menu.buttons." + button.oldKey(), button.key());
                    }
                }
                for (AdminButton button : AdminButton.values()) {
                    if (button.oldKey() != null) {
                        file.rename("menu.admin-buttons." + button.oldKey(), button.key());
                    }
                }
                // cam-trail.show-mode came with dynamic as its default. A file
                // from before, with show-seconds alone, showed every line that
                // long, and is read so as long as show-mode is missing.
                if (!file.has("cam-trail.show-mode") && file.has("cam-trail.show-seconds")) {
                    file.add("cam-trail.show-mode", "fixed");
                }
            }),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::tidyUp),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::fewerSwitches),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::noTraps),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, file -> oneWayEach(file, passable)),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::plainer),
            new ConfigUpdater.Migration(CamSettings.LEANER, ConfigMigrations::leanerValues),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::leaner),
            new ConfigUpdater.Migration(CamSettings.SLIMMER, ConfigMigrations::slimmerValues),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::slimmer),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::eachItsOwnWay),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::oneAfkTime),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::ownPicture),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::colours),
            new ConfigUpdater.Migration(ConfigParts.IN_PARTS, ConfigMigrations::glowInItsColour),
            new ConfigUpdater.Migration(ConfigParts.IN_PARTS, ConfigMigrations::inParts),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::inOrder),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::together),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::viewTogetherPlayersFirst),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::jumpsAndTeleports),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::eachInItsGroup),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::asInTheMenu),
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, ConfigMigrations::buttonsInOrder));
    }

    /**
     * The menu, the sounds and the switches of the messages have files of
     * their own: config.yml starts with what is where - a file from before
     * gets it once, one whose owner took it out later is left so -, and the
     * comments that spoke of where those stood say where they stand now,
     * where they still read as the jar had them.
     */
    private static void inParts(ConfigUpdater file) {
        file.addComment(ConfigParts.TABLE_OF_CONTENTS);
        for (Map.Entry<String, String> comment : IN_PARTS_COMMENTS.entrySet()) {
            file.rewordComment(comment.getKey(), comment.getValue());
        }
    }

    /**
     * The eleventh tidying up: everything where one looks for it. What the
     * others see of a camera player - who does, his invisibility, his outline
     * and his name - leaves {@code camera-mode} for a section of its own,
     * {@code appearance}, next to his particles, the camera head and the
     * fire; and the effects he may start with go to {@code cam-safety}, with
     * the rest of what keeps somebody from fleeing into camera mode. Run
     * last, as the newest names come last: one of before that a change ahead
     * of this one moved there already gives way to the one the file had in
     * {@code camera-mode}, see {@link #moveToAppearance}.
     *
     * <p>The sections of the jar stand in the order of the table of contents
     * since. An update does not sort a file of the owner anew, it only puts
     * what the file lacks next to its neighbours; the lines of the table of
     * contents and of the comments that named the old places say it anew,
     * where the file still has them as the jar had them.</p>
     */
    private static void inOrder(ConfigUpdater file) {
        for (String key : CameraModeSettings.APPEARANCE_KEYS) {
            file.move(CameraModeSettings.OLD_APPEARANCE + "." + key, CameraModeSettings.APPEARANCE + "." + key);
        }
        // The colour of the name of before goes along where it is not the
        // default and stays, see fewerSwitches.
        file.moveOutside(CameraModeSettings.OLD_APPEARANCE + ".name." + NameStyle.OLD_COLOR,
                CameraModeSettings.APPEARANCE + ".name." + NameStyle.OLD_COLOR);
        // Numbers became words in the first tidying up: here, where the key
        // stands now, so that its comment is the one of its new place.
        file.renameValue(CameraModeSettings.APPEARANCE + ".name-mode", value -> NameMode.oldValues().get(value));
        file.move(CamSafetySettings.OLD_START_WITH_EFFECTS, CamSafetySettings.START_WITH_EFFECTS);
        for (Map.Entry<String, String> comment : IN_ORDER_COMMENTS.entrySet()) {
            file.rewordComment(comment.getKey(), comment.getValue());
        }
    }

    /**
     * The twelfth tidying up: what belongs together stands together. The
     * time and the weather of one's own stand next to the night vision, as
     * a spot, {@code /cam resume} and a leader take the three along together;
     * the portals next to {@code cam-area}, whose dimensions they depend on;
     * where a camera player counts for the spawning of mobs next to
     * {@code progress-guard}, as both keep the camera from counting for the
     * player; and in {@code camera-mode} the mode of the distance ahead of
     * the distance, as every other mode stands ahead of its values. The group
     * that tells about {@code /cam stop} and {@code /cam ban} says so in its
     * name.
     *
     * <p>No key changes its name, and an update does not sort a file of the
     * owner anew: only the lines of the table of contents that name the old
     * places say it anew, where the file still has them as the jar had them.
     * Run after {@link #inOrder}, which says it anew for a file of before the
     * eleventh tidying up already.</p>
     */
    private static void together(ConfigUpdater file) {
        for (Map.Entry<String, String> comment : TOGETHER_COMMENTS.entrySet()) {
            file.rewordComment(comment.getKey(), comment.getValue());
        }
    }

    /**
     * The thirteenth tidying up: what a camera player sees for himself alone
     * stands together, and the players come before the admins. The photo mode
     * stands next to the time and the weather of one's own, as all of them
     * are a command that changes only what he himself sees; and the group of
     * the commands for players - spots, following, {@code /cam back} and
     * {@code /cam resume} - stands ahead of the one for the admins, as most
     * owners set those sooner than the list or the log.
     *
     * <p>No key changes its name, and an update does not sort a file of the
     * owner anew: only the lines of the table of contents say it anew, where
     * the file still has them as the jar had them - the two groups trade
     * places where both still read so, one below the other. Run after
     * {@link #together}, which gives a file of before the twelfth tidying up
     * the words of now already.</p>
     */
    private static void viewTogetherPlayersFirst(ConfigUpdater file) {
        for (List<String> before : PLAYERS_FIRST_BEFORE) {
            file.rewordComments(before, PLAYERS_FIRST);
        }
        for (Map.Entry<String, String> comment : VIEW_TOGETHER_COMMENTS.entrySet()) {
            file.rewordComment(comment.getKey(), comment.getValue());
        }
    }

    /**
     * The fourteenth tidying up: what moves a camera player elsewhere stands
     * together. The teleports stand under the protection, next to the
     * portals - both say what becomes of a camera player taken elsewhere -
     * and ahead of {@code cam-commands}, which keeps the homes and warps that
     * those teleports go to from being set at the camera. {@code /cam back}
     * and {@code /cam resume} stand next to the spots, as all three put the
     * camera down somewhere, ahead of following; the group of them says so in
     * its name, as {@code /cam time}, {@code /cam photo} and the others are
     * commands for players too. And in {@code follow} the look of the leader
     * stands next to his view, as it holds for every leader, not only for
     * the one out of camera mode that the switches below are for.
     *
     * <p>No key changes its name, and an update does not sort a file of the
     * owner anew: only the lines of the table of contents say it anew, where
     * the file still has them as the jar had them. Run after
     * {@link #viewTogetherPlayersFirst}, which gives a file of before the
     * thirteenth tidying up the words of now already.</p>
     */
    private static void jumpsAndTeleports(ConfigUpdater file) {
        for (Map.Entry<String, String> comment : JUMPS_AND_TELEPORTS_COMMENTS.entrySet()) {
            file.rewordComment(comment.getKey(), comment.getValue());
        }
    }

    /**
     * The fifteenth tidying up: each in its group. The fire stands with what
     * a camera player sees for himself, next to the photo mode - a burning
     * camera shows its flames on his own screen first, and the fire around
     * him is hidden from him alone -, so that the look is only what the
     * others see of him. Whether mobs look at him moves from
     * {@code camera-mode}, which is about how far the camera gets, to that
     * look, as a mob that turns its head to an invisible camera shows the
     * others where it is. AFK stands with the overview, ahead of the
     * statistics it is for, as it ends no flight unless {@code afk.end} says
     * so, and the limits are those of {@code flight-limit} alone. Within the
     * sections, {@code flight-speed} names the slowest and the fastest speed
     * ahead of the speed at the start that lies between them, and
     * {@code follow} has what is about inviting one after the other, ahead of
     * what holds while following.
     *
     * <p>Only the key of the mobs changes its place, with its value as it is.
     * An update does not sort a file of the owner anew: the lines of the
     * table of contents and of the comment of {@code appearance} say it
     * anew, where the file still has them as the jar had them. Run after
     * {@link #jumpsAndTeleports}, which gives a file of before the fourteenth
     * tidying up the words of now already.</p>
     */
    private static void eachInItsGroup(ConfigUpdater file) {
        file.move(CameraModeSettings.OLD_MOBS_LOOK, CameraModeSettings.MOBS_LOOK);
        for (Map.Entry<String, String> comment : EACH_IN_ITS_GROUP_COMMENTS.entrySet()) {
            file.rewordComment(comment.getKey(), comment.getValue());
        }
    }

    /**
     * The sixteenth tidying up: as in the menu. What a camera player sees for
     * himself stands in the order of its buttons - the photo mode, the time,
     * the weather, the night vision -, and {@code /cam back} and
     * {@code /cam resume} stand ahead of the spots, as the buttons and the
     * line of {@code menu.access} have them. The commands of the admins over
     * {@code cam-list} and in the line of {@code menu.admin-access} name
     * {@code /cam list} first, as the admin page of the menu does, with
     * {@code tp}, which its buttons are, right after it.
     *
     * <p>No key changes its name, and an update does not sort a file of the
     * owner anew: only the lines of the table of contents and of those two
     * comments say it anew, where the file still has them as the jar had them
     * - the commands over {@code cam-list} trade places where all four still
     * read so, one below the other. Run after {@link #eachInItsGroup}, which
     * gives a file of before the fifteenth tidying up the words of now
     * already.</p>
     */
    private static void asInTheMenu(ConfigUpdater file) {
        file.rewordComments(ADMIN_COMMANDS_BEFORE, ADMIN_COMMANDS);
        for (Map.Entry<String, String> comment : AS_IN_THE_MENU_COMMENTS.entrySet()) {
            file.rewordComment(comment.getKey(), comment.getValue());
        }
    }

    /**
     * The seventeenth tidying up: on the first page of the menu back, resume,
     * spots and follow stand from the left in the order of their buttons in
     * menu.yml, of the line of {@code menu.access} and of the sections in
     * config.yml - out of the box. Until then they stood the other way round,
     * follow leftmost, see {@link MenuButton#oldDefaultSlot()}.
     *
     * <p>A file keeps the slots it has. Only one that lacks the slot of some
     * of the four while another of them still stands at its old place - the
     * owner took a line out - gets their old slots for the missing ones: at
     * its new place a button would take the place of one still at its old
     * one. {@link de.elia.cameraplugin.menu.MenuSettings} reads such a file
     * the same way, should the update not be able to change it.</p>
     */
    private static void buttonsInOrder(ConfigUpdater file) {
        boolean oldPlaces = false;
        for (MenuButton button : MenuButton.values()) {
            if (button.oldDefaultSlot() >= 0 && isNumber(file.value(menuSlot(button)), button.oldDefaultSlot())) {
                oldPlaces = true;
            }
        }
        if (!oldPlaces) {
            return;
        }
        for (MenuButton button : MenuButton.values()) {
            if (button.oldDefaultSlot() >= 0) {
                file.add(menuSlot(button), String.valueOf(button.oldDefaultSlot()));
            }
        }
    }

    /** Where the slot of a button of the first page of the menu stands. */
    static String menuSlot(MenuButton button) {
        return "menu.buttons." + button.key() + ".slot";
    }

    /**
     * Moves a key of what the others see of a camera player from a name it
     * had in {@code camera-mode} early on to its place in {@code appearance} -
     * unless the file has it under the name it had in {@code camera-mode}
     * until the eleventh tidying up as well. That one is the newer, which
     * {@link #inOrder} moves; the old one only goes, as it went until then.
     */
    private static void moveToAppearance(ConfigUpdater file, String old, String key) {
        if (file.has(CameraModeSettings.OLD_APPEARANCE + "." + key)) {
            file.remove(old);
        } else {
            file.move(old, CameraModeSettings.APPEARANCE + "." + key);
        }
    }

    /**
     * Whether the server knows a block of that name that can be walked
     * through. Without a server - in the tests - none counts as one: what a
     * block is, only the server can say.
     */
    private static boolean passableOnServer(String block) {
        if (Bukkit.getServer() == null) {
            return false;
        }
        BlockData data = SettingValues.parseBlock(block);
        return data != null && !data.getMaterial().isSolid();
    }

    /**
     * Settings that are no settings any more, and the ones that have another
     * name, another place or other values since the file was tidied up.
     */
    private static void tidyUp(ConfigUpdater file) {
        // Fixed in the code now: technical values, and the ways of before
        // that the menu had a switch for.
        for (String gone : REMOVED) {
            file.remove(gone);
        }
        // Keys with underscores got hyphens like all the others - and those of
        // what the others see of him went into appearance in the eleventh
        // tidying up, see inOrder.
        moveToAppearance(file, "camera-mode.player_visibility_mode", "player-visibility");
        // Its name with hyphens went in the third tidying up as well, see noTraps.
        moveToAppearance(file, "camera-mode.allow_invisibility_potion", "invisible");
        file.move("camera-mode.allow_lava_flight", "camera-mode.allow-lava-flight");
        file.move("camera-mode.allow_water_flight", "camera-mode.allow-water-flight");
        file.move("camera-mode.allow_powder_snow_flight", "camera-mode.allow-powder-snow-flight");
        // One wait between the messages at every border, where there were
        // three - fixed in the code since the seventh tidying up, see slimmer.
        file.remove("cam-area.warning-cooldown");
        file.remove("portals.warning-cooldown");
        // Numbers became words - those of name-mode where it stands since the
        // eleventh tidying up, see inOrder.
        file.renameValue("body.movement-sensitivity", value -> MovementSensitivity.oldValues().get(value));
        file.renameValue("cam-area.level", value -> AreaRuleLevel.oldValues().get(value));
        // action-bar.display: false of before is start-only, see leanerValues:
        // since the sixth tidying up false means something else.
        // The cooldown counts for every flight-limit, so it left time-limit
        // for a section of its own. The colour of the bossbar was the same
        // for both bars until then. Its switch went later, in the sixth
        // tidying up: off - as it was out of the box -, the seconds go with
        // it, and the section gets 0 of them, see leaner.
        if (isTrue(file.value(TimeLimitSettings.OLDER_COOLDOWN_SWITCH))) {
            file.move("time-limit.cooldown-seconds", "cooldown.seconds");
        } else {
            file.remove("time-limit.cooldown-seconds");
        }
        file.move("time-limit.show-bossbar-cooldown", "cooldown.show-bossbar");
        file.copy("time-limit.bossbar-color", "cooldown.bossbar-color");
        // One storage at the top for everything, where a file from before had
        // one in each section: see leaner, which takes out every one of them.
    }

    /**
     * The second tidying up: switches that two keys held where one does, and
     * fine tuning that is fixed in the code now.
     */
    private static void fewerSwitches(ConfigUpdater file) {
        for (String gone : FIXED_NOW) {
            file.remove(gone);
        }
        // max-distance-enabled became the value false of max-distance-mode.
        if ("false".equalsIgnoreCase(file.value(CameraModeSettings.OLD_DISTANCE_SWITCH))) {
            setOrAdd(file, "camera-mode.max-distance-mode", "false");
        }
        file.remove(CameraModeSettings.OLD_DISTANCE_SWITCH);
        // The colour of a name is the colour code at the start of its text. A
        // color key that names the default colour goes; another one stays,
        // and is read as before, see NameStyle.
        for (String[] name : NAME_COLORS) {
            String path = name[0] + "." + NameStyle.OLD_COLOR;
            String color = file.value(path);
            if (color != null && color.trim().replace(' ', '_').equalsIgnoreCase(name[1])) {
                file.remove(path);
            }
        }
        // Four switches for what the followers see of the items of the leader
        // became one. On only where all four were: each shows something of
        // his items that he may not want shown, and the one switch shows all.
        boolean allDetails = true;
        for (String detail : OLD_ITEM_DETAILS) {
            allDetails &= "true".equalsIgnoreCase(file.value(detail));
        }
        if (allDetails) {
            file.add("follow.mirror-item-details", "true");
        }
        for (String detail : OLD_ITEM_DETAILS) {
            file.remove(detail);
        }
        // A sound is switched off with volume 0, it had a switch enabled as well.
        for (String sound : SoundSettings.SOUNDS) {
            String path = SoundSettings.SECTION + "." + sound;
            if ("false".equalsIgnoreCase(file.value(path + "." + CamSound.OLD_SWITCH))) {
                setOrAdd(file, path + ".volume", "0.0");
            }
            file.remove(path + "." + CamSound.OLD_SWITCH);
        }
    }

    /**
     * The third tidying up: no border that is none, no switch that only hides
     * a button or locks a player in with his spots, and a name that says what
     * the key does.
     */
    private static void noTraps(ConfigUpdater file) {
        for (String gone : NO_TRAPS) {
            file.remove(gone);
        }
        moveToAppearance(file, CameraModeSettings.OLD_INVISIBLE, "invisible");
        // No border at all was border-mode: false, or a wall built nowhere
        // around the player, border-radius: 0. The same is said by
        // max-distance-mode: false - nothing holds the camera at the distance -
        // and cam-area.level: start - nothing holds it at the areas in flight,
        // nor behind a portal. What stays is shut lava, water and powder snow,
        // which stopped the step as push-back does.
        String mode = file.value(BORDER_MODE);
        boolean off = CameraModeSettings.OLD_BORDER_OFF.equalsIgnoreCase(mode);
        boolean noRadius = atMostZero(file.value(BORDER_RADIUS));
        if (off || (noRadius && (mode == null || "barrier".equalsIgnoreCase(mode)))) {
            noBorder(file);
        }
        // A radius of 0 is none any more; under push-back it builds nothing anyway.
        if (noRadius) {
            setOrAdd(file, BORDER_RADIUS, "5");
        }
    }

    /**
     * Writes what a border that held nobody back meant: nothing holds the
     * camera at the distance - {@code max-distance-mode: false} - nor at the
     * areas in flight or behind a portal - {@code cam-area.level: start}. What
     * stays is shut lava, water and powder snow, which stopped the step as
     * push-back does. A signal and a level that does not hold in flight stay
     * as they are.
     */
    private static void noBorder(ConfigUpdater file) {
        setOrAdd(file, BORDER_MODE, "push-back");
        String distance = file.value(DISTANCE_MODE);
        if (distance == null || "fixed".equalsIgnoreCase(distance)) {
            setOrAdd(file, DISTANCE_MODE, "false");
        }
        String level = file.value(AREA_LEVEL);
        if (level == null || AreaRuleLevel.START_AND_FLIGHT.getConfigName().equalsIgnoreCase(level)) {
            setOrAdd(file, AREA_LEVEL, AreaRuleLevel.START.getConfigName());
        }
    }

    /**
     * The fourth tidying up: one way to say each thing. A switch went where
     * a value of 0 or an empty list says the same, a wall of a block that can
     * be walked through - no border at all - is said as such, and what nobody
     * switches is fixed in the code.
     */
    private static void oneWayEach(ConfigUpdater file, Predicate<String> passable) {
        for (String gone : FIXED_IN_FOURTH) {
            file.remove(gone);
        }
        // For trying out what Bedrock players get, out of the file like
        // mirror-damage.debug: the default goes, another value stays and is read.
        if ("bedrock".equalsIgnoreCase(file.value(BedrockSettings.SCOPE))) {
            file.remove(BedrockSettings.SCOPE);
        }
        // A wall of air, water or grass held nobody back: no border, said as
        // border-mode: false said it. The wall itself is of the barrier now.
        String block = file.value(CameraModeSettings.BORDER_BLOCK);
        if (block != null && passable.test(block)) {
            String mode = file.value(BORDER_MODE);
            if (mode == null || "barrier".equalsIgnoreCase(mode)) {
                noBorder(file);
            }
            setOrAdd(file, CameraModeSettings.BORDER_BLOCK, CameraModeSettings.SOLID_DEFAULT);
        }
        // cam-safety: the wait off is delay 0, the lock by nearness off is nearby-radius 0.
        if (file.has(CamSafetySettings.OLD_SWITCH) || file.has(CamSafetySettings.OLD_NEARBY_SWITCH)) {
            boolean on = !isFalse(file.value(CamSafetySettings.OLD_SWITCH));
            boolean nearby = isTrue(file.value(CamSafetySettings.OLD_NEARBY_SWITCH));
            if (!on) {
                setOrAdd(file, "cam-safety.delay", "0");
            }
            if (!on || !nearby) {
                setOrAdd(file, NEARBY_RADIUS, "0.0");
            } else if (!file.has(NEARBY_RADIUS)) {
                file.add(NEARBY_RADIUS, "16.0");
            }
        }
        file.remove(CamSafetySettings.OLD_SWITCH);
        file.remove(CamSafetySettings.OLD_NEARBY_SWITCH);
        // The alarm about players off is player-radius 0.
        if (file.has(BodyAlarmSettings.OLD_PLAYER_SWITCH)) {
            if (!isTrue(file.value(BodyAlarmSettings.OLD_PLAYER_SWITCH))) {
                setOrAdd(file, PLAYER_RADIUS, "0.0");
            } else if (!file.has(PLAYER_RADIUS)) {
                file.add(PLAYER_RADIUS, "10.0");
            }
        }
        file.remove(BodyAlarmSettings.OLD_PLAYER_SWITCH);
        // No particles are 0 of them each tick, no warning before the end no second of it.
        if (isFalse(file.value(ParticleSettings.OLD_SWITCH))) {
            setOrAdd(file, "camera-particles.particles-per-tick", "0");
        }
        file.remove(ParticleSettings.OLD_SWITCH);
        if (isFalse(file.value(CamSettings.OLD_END_WARNING_SWITCH))) {
            setOrAdd(file, "end-warning.seconds", "[]");
        }
        file.remove(CamSettings.OLD_END_WARNING_SWITCH);
        // A list of cam-area that is switched off is an empty one. The lists of
        // structures and worlds were off out of the box, with an example in
        // them; switched on in a file that lacks them, they had the example.
        areaList(file, CamAreaRules.OLD_SWITCHES.get(0), true, List.of("cam-area.forbidden-biomes"),
                List.of("[lush_caves, dripstone_caves, deep_dark, sulfur_caves]"));
        areaList(file, CamAreaRules.OLD_SWITCHES.get(1), false,
                List.of("cam-area.forbidden-structures-box", "cam-area.forbidden-structures-components"),
                List.of("[monument, swamp_hut, pillager_outpost]",
                        "[mansion, fortress, ancient_city, trial_chambers, bastion_remnant, end_city]"));
        areaList(file, CamAreaRules.OLD_SWITCHES.get(2), false, List.of("cam-area.forbidden-worlds"),
                List.of("[lobby]"));
        // A range of 0 sent no mob to the body: that is mob-target: false.
        if (atMostZero(file.value(MOB_TARGET_RADIUS))) {
            if ("custom".equalsIgnoreCase(file.value(MOB_TARGET))) {
                setOrAdd(file, MOB_TARGET, "false");
            }
            setOrAdd(file, MOB_TARGET_RADIUS, "16.0");
        }
        // Every command in camera mode is the blacklist with nothing on it.
        if (CamSettings.OLD_ALL_COMMANDS.equalsIgnoreCase(file.value(CAM_COMMANDS_MODE))) {
            setOrAdd(file, CAM_COMMANDS_MODE, "blacklist");
            setOrAdd(file, "cam-commands.list", "[]");
        }
    }

    /**
     * The fifth tidying up: names that say what a key does, one switch where
     * several said one thing, the units of the rest of the file, and switches
     * that only hid a button or that nobody had reason to change.
     */
    private static void plainer(ConfigUpdater file) {
        for (String gone : FIXED_IN_FIFTH) {
            file.remove(gone);
        }
        // fireguard.enabled kept the camera from burning, and took the hiding
        // of the fire around him with it: off, neither happened. Where the
        // file has the new name already, the old one only goes.
        if (!file.has(CamFireGuard.HIDE_BURNING) && isFalse(file.value(CamFireGuard.OLD_SWITCH))) {
            setOrAdd(file, "fireguard.hide-fire", "false");
        }
        file.move(CamFireGuard.OLD_SWITCH, CamFireGuard.HIDE_BURNING);
        // The only switch of player-settings went to the speed it is about.
        // A storage of its own went in the sixth tidying up, see oneStorage.
        file.move(CamSettings.OLD_REMEMBER_FLIGHT_SPEED, CamSettings.REMEMBER_FLIGHT_SPEED);
        // One switch for both hands of the leader, and one each for the time
        // of day, the weather and the night vision that /cam resume brings
        // back and that a follower gets from the leader.
        merge(file, inFollow(FollowSettings.OLD_HAND_SWITCHES), MIRROR_HANDS);
        merge(file, inFollow(FollowSettings.OLD_GUIDE_SWITCHES), GUIDE_LOOK);
        merge(file, ResumeSettings.OLD_LOOK_SWITCHES, ResumeSettings.LOOK);
        // The start line of the action bar in seconds like every other time, where it was in ticks.
        if (file.has(ActionBarSettings.OLD_ON_DURATION) && !file.has(ActionBarSettings.ON_SECONDS)) {
            String seconds = ticksToSeconds(file.value(ActionBarSettings.OLD_ON_DURATION));
            if (seconds == null) {
                // No number: read as such under the new name, and reported there.
                file.move(ActionBarSettings.OLD_ON_DURATION, ActionBarSettings.ON_SECONDS);
            } else {
                setOrAdd(file, ActionBarSettings.ON_SECONDS, seconds);
            }
        }
        file.remove(ActionBarSettings.OLD_ON_DURATION);
        // The warning of afk-end in seconds before the end, where it was a
        // percent: since the ninth tidying up both times of AFK players are
        // one section, which takes the percent along, see oneAfkTime.
    }

    /**
     * What means something else since the sixth tidying up, for a file from
     * before it, {@link CamSettings#LEANER}. {@code action-bar.display: false}
     * was the line at the start alone, {@code start-only} now: false shows
     * nothing at all since. And a section whose switch {@code enabled} the
     * file lacks was off, as the switch was out of the box - since the switch
     * is gone its value alone says it, and says off with 0.
     */
    private static void leanerValues(ConfigUpdater file) {
        file.renameValue("action-bar.display",
                value -> ActionBarSettings.OLD_DISPLAY_VALUES.get(value.toLowerCase(Locale.ROOT)));
        if (!file.has(TimeLimitSettings.OLD_COOLDOWN_SWITCH) && !file.has(TimeLimitSettings.OLDER_COOLDOWN_SWITCH)) {
            setOrAdd(file, COOLDOWN_SECONDS, "0");
        }
        if (!file.has(CamSettings.OLD_START_DELAY_SWITCH)) {
            setOrAdd(file, START_DELAY_SECONDS, "0");
        }
        if (!file.has(StartCostSettings.OLD_SWITCH)) {
            nothingToPay(file);
        }
    }

    /**
     * The sixth tidying up: a value of 0 or {@code false} where a switch
     * {@code enabled} said the same, the swing of the leader's arm with his
     * hands and his frost with his effects, one storage for everything, the
     * notches of the bossbars fixed in the code - and the switch of
     * {@code /cam stop}, which its right says.
     */
    private static void leaner(ConfigUpdater file) {
        for (String gone : FIXED_IN_SIXTH) {
            file.remove(gone);
        }
        // The whole action bar off is the value false of what it shows.
        if (isFalse(file.value(ActionBarSettings.OLD_SWITCH))) {
            setOrAdd(file, "action-bar.display", ActionBarSettings.OFF);
        }
        file.remove(ActionBarSettings.OLD_SWITCH);
        // The cooldown off is 0 seconds of it - under time-limit it had its
        // switch at first, see tidyUp. On, it keeps its seconds, or gets the
        // ones it had without them.
        String cooldown = file.has(TimeLimitSettings.OLD_COOLDOWN_SWITCH)
                ? file.value(TimeLimitSettings.OLD_COOLDOWN_SWITCH)
                : file.value(TimeLimitSettings.OLDER_COOLDOWN_SWITCH);
        if (isFalse(cooldown)) {
            setOrAdd(file, COOLDOWN_SECONDS, "0");
        } else if (isTrue(cooldown) && !file.has(COOLDOWN_SECONDS)) {
            file.add(COOLDOWN_SECONDS, "120");
        }
        file.remove(TimeLimitSettings.OLD_COOLDOWN_SWITCH);
        file.remove(TimeLimitSettings.OLDER_COOLDOWN_SWITCH);
        // The wait before the start off is 0 seconds of it. On, it waited at
        // least a second, and 3 without a number of its own.
        String delay = file.value(CamSettings.OLD_START_DELAY_SWITCH);
        if (isFalse(delay)) {
            setOrAdd(file, START_DELAY_SECONDS, "0");
        } else if (isTrue(delay) && !file.has(START_DELAY_SECONDS)) {
            file.add(START_DELAY_SECONDS, "3");
        } else if (isTrue(delay) && atMostZero(file.value(START_DELAY_SECONDS))) {
            setOrAdd(file, START_DELAY_SECONDS, "1");
        }
        file.remove(CamSettings.OLD_START_DELAY_SWITCH);
        // A start that costs nothing is one with nothing to pay.
        if (isFalse(file.value(StartCostSettings.OLD_SWITCH))) {
            nothingToPay(file);
        }
        file.remove(StartCostSettings.OLD_SWITCH);
        // The swing of the leader's arm goes with his hands, his frost with
        // his effects: on only where both were, as nothing is shown that was off.
        fold(file, CamSettings.FOLLOW_SECTION + "." + FollowSettings.OLD_SWING_SWITCH, MIRROR_HANDS);
        fold(file, CamSettings.FOLLOW_SECTION + "." + FollowSettings.OLD_FROST_SWITCH, MIRROR_EFFECTS);
        oneStorage(file);
    }

    /**
     * What means something else since the seventh tidying up, for a file from
     * before it, {@link CamSettings#SLIMMER}: 0 hearts or durability points
     * a hit in the way "custom" took nothing, which the way {@code false}
     * says - 0 is no longer allowed there. A file without the switch of
     * {@code afk-end} or of the AFK time of {@code statistics} had it off as
     * well, which the ninth tidying up takes along, see oneAfkTime.
     */
    private static void slimmerValues(ConfigUpdater file) {
        nothingInsteadOfZero(file, MirrorDamageSettings.HEARTS, "mirror-damage.damage-mode", "0.5");
        nothingInsteadOfZero(file, MirrorDamageSettings.ARMOR_DAMAGE, "mirror-damage.damage-armor-mode",
                String.valueOf(MirrorDamageSettings.MIN_CUSTOM_ARMOR_DAMAGE));
    }

    /**
     * The seventh tidying up: a value of 0 where a switch {@code enabled} or
     * {@code skip-afk-time} said the same, the item on the leader's head with
     * his effects, the one option of a spot straight under
     * {@code viewpoints}, and what nobody had reason to change fixed in the
     * code - with the switch of {@code /cam ban}, which its right says.
     */
    private static void slimmer(ConfigUpdater file) {
        for (String gone : FIXED_IN_SEVENTH) {
            file.remove(gone);
        }
        // The switches of the end of AFK players and of their time in the
        // statistics: since the ninth tidying up both are one section, which
        // takes them along, see oneAfkTime.
        // The item on the leader's head goes with his effects: on only where
        // both were, as nothing is shown that was off.
        fold(file, CamSettings.FOLLOW_SECTION + "." + FollowSettings.OLD_HEAD_SWITCH, MIRROR_EFFECTS);
        // The only option left under viewpoints.options went up a level.
        file.move(SpotSettings.OLD_MOVE, SpotSettings.MOVE);
    }

    /**
     * The eighth tidying up: one way to switch off each thing. What the
     * players get at through the menu has a switch of its own, which
     * {@code menu.access: false} said for all of them at once; and who of the
     * admins gets at {@code /cam list}, {@code /cam tp}, the statistics of
     * others and the rest, the rights say - which {@code false} of
     * {@code menu.admin-access}, {@code cam-list.access} and
     * {@code statistics.view-others}, and {@code cam-list.teleport}, said for
     * every player at once.
     */
    private static void eachItsOwnWay(ConfigUpdater file) {
        for (String gone : FIXED_IN_EIGHTH) {
            file.remove(gone);
        }
        // Everything menu.access offers the players off is the switch of each
        // of them off - and there was no /cam menu either, as there is none
        // with command.
        boolean menuOff = isFalse(file.value(SettingValues.MENU_ACCESS));
        if (menuOff) {
            for (String feature : SettingValues.MENU_FEATURES) {
                setOrAdd(file, feature, "false");
            }
        }
        file.renameValue(SettingValues.MENU_ACCESS, value -> MenuSettings.OLD_ACCESS_OFF.get(lower(value)));
        String admins = file.value(MenuSettings.ADMIN_ACCESS);
        if (menuOff && (admins == null || isFalse(admins) || admins.equalsIgnoreCase("menu"))) {
            // Without /cam menu the admins had no way in by the menu either:
            // their commands, as the reader takes menu without a menu.
            setOrAdd(file, MenuSettings.ADMIN_ACCESS, "command");
        } else {
            // No player for the admins is whom nobody gives the right.
            file.renameValue(MenuSettings.ADMIN_ACCESS,
                    value -> MenuSettings.OLD_ADMIN_ACCESS_OFF.get(lower(value)));
        }
        file.renameValue(CamSettings.CAM_LIST_ACCESS, value -> SettingValues.OLD_ACCESS_VALUES.get(lower(value)));
        file.renameValue(StatsSettings.VIEW_OTHERS, value -> SettingValues.OLD_ACCESS_VALUES.get(lower(value)));
    }

    /**
     * The ninth tidying up: one time after which a camera player is AFK,
     * where there were two - {@code afk-end.seconds}, after which camera mode
     * ended, and {@code statistics.afk-seconds}, after which his time stopped
     * counting. Both go into the section {@code afk}, as
     * {@link AfkSettings#merged} puts them together: did camera mode end, its
     * time with {@code end: true}, otherwise the one of the statistics.
     *
     * <p>Takes along what came before: the switches of both, which the
     * seventh tidying up took out - off, a time is 0; on, it keeps its
     * seconds, or gets the ones it had without them; without one in a file
     * from before {@link CamSettings#SLIMMER} it was off -, and the warning
     * in percent of before the fifth.</p>
     */
    private static void oneAfkTime(ConfigUpdater file) {
        boolean statistics = file.has(AfkSettings.OLD_STATISTICS_SECONDS) || file.has(AfkSettings.OLD_STATISTICS_SWITCH);
        if (!file.has(AfkSettings.OLD_END_SECTION) && !statistics) {
            return;
        }
        if (file.has(AfkSettings.SECTION)) {
            // The file has the new section already: the old keys only go.
            for (String old : OLD_AFK_KEYS) {
                file.remove(old);
            }
            return;
        }
        boolean older = file.fileVersion() < CamSettings.SLIMMER;
        int end = oldAfkSeconds(file, AfkSettings.OLD_END_SWITCH, AfkSettings.OLD_END_SECONDS,
                AfkSettings.OLD_END_DEFAULT, older);
        int counted = oldAfkSeconds(file, AfkSettings.OLD_STATISTICS_SWITCH, AfkSettings.OLD_STATISTICS_SECONDS,
                AfkSettings.OLD_STATISTICS_DEFAULT, older);
        // The warning in seconds before the end, where it was a percent of
        // afk-end.seconds before the fifth tidying up. A file of then with
        // seconds but without the percent warned at 80 percent.
        Integer warning = null;
        boolean endSeconds = file.has(AfkSettings.OLD_END_SECONDS)
                && !atMostZero(file.value(AfkSettings.OLD_END_SECONDS));
        if ((file.has(AfkSettings.OLD_WARNING_PERCENT) || endSeconds) && !file.has(AfkSettings.OLD_WARNING)) {
            int seconds = wholeNumber(file.value(AfkSettings.OLD_END_SECONDS), AfkSettings.OLD_END_DEFAULT);
            int percent = wholeNumber(file.value(AfkSettings.OLD_WARNING_PERCENT),
                    AfkSettings.OLD_WARNING_PERCENT_DEFAULT);
            warning = AfkSettings.warningBefore(seconds, Math.max(0, percent));
        }
        if (end > 0) {
            // Written first: the section comes with it, and the times move into it.
            file.add(AfkSettings.END, "true");
            carry(file, AfkSettings.OLD_END_SECONDS, AfkSettings.SECONDS, end);
            file.remove(AfkSettings.OLD_STATISTICS_SECONDS);
        } else {
            carry(file, counted > 0 || !file.has(AfkSettings.OLD_END_SECONDS) ? AfkSettings.OLD_STATISTICS_SECONDS
                    : AfkSettings.OLD_END_SECONDS, AfkSettings.SECONDS, counted);
            file.remove(AfkSettings.OLD_END_SECONDS);
            file.remove(AfkSettings.OLD_STATISTICS_SECONDS);
        }
        if (warning != null) {
            setOrAdd(file, AfkSettings.WARNING, String.valueOf(warning));
        } else {
            file.move(AfkSettings.OLD_WARNING, AfkSettings.WARNING);
        }
        for (String old : OLD_AFK_KEYS) {
            file.remove(old);
        }
    }

    /**
     * The tenth tidying up: what the server had no reason to decide for
     * everybody. What photo mode hides, {@code photo-mode.hide-players},
     * {@code hide-bodies}, {@code hide-mobs} and {@code hide-items}, each
     * player picks for himself now. The ores of the cave biomes alone,
     * {@code hide-ores.where: biomes} with its list, go - the caves of
     * {@code where: caves} hold them all. The names in {@code follow} that
     * still spoke of the tour went with the first change, so that every
     * change after it finds them as they are called now.
     */
    private static void ownPicture(ConfigUpdater file) {
        for (String gone : FIXED_IN_TENTH) {
            file.remove(gone);
        }
    }

    /** The colours of the bossbars, see {@link #colours}. */
    private static final List<String> BOSSBAR_COLORS = List.of("time-limit.bossbar-color", "battery.bossbar-color",
            "cooldown.bossbar-color");

    /** The particle of the outline for Bedrock as the jar had it until {@link #glowInItsColour}: white. */
    private static final String OLD_GLOW_PARTICLE = "end_rod";

    /**
     * What came with the colour of the outline. The colours of the bossbars
     * stand in small letters, as the file writes every other value:
     * {@code BLUE} is {@code blue} now. Read they are either way; a value
     * that is no colour of a bossbar stays as it is, for the reader to
     * report.
     */
    private static void colours(ConfigUpdater file) {
        for (String path : BOSSBAR_COLORS) {
            file.renameValue(path, value -> Arrays.stream(BarColor.values())
                    .anyMatch(color -> color.name().equalsIgnoreCase(value)) ? lower(value) : null);
        }
    }

    /**
     * What came with the colour of the outline as well: the outline for
     * Bedrock is dust in that colour, where it was the white of the jar. Only
     * in a file from before {@link ConfigParts#IN_PARTS}, the first version
     * after it: in one of now the white is what its owner wants.
     */
    private static void glowInItsColour(ConfigUpdater file) {
        file.renameValue(BedrockSettings.GLOW_PARTICLE,
                value -> OLD_GLOW_PARTICLE.equalsIgnoreCase(value.trim()) ? BedrockSettings.OUTLINE : null);
    }

    /**
     * One of the two times of AFK players of before the ninth tidying up, as
     * the reader of then had it: 0 for off. With its switch of before the
     * seventh as that says - on, the seconds it has, the least allowed for 0
     * or less, {@code otherwise} without any -, without one off in a file from
     * before {@link CamSettings#SLIMMER}.
     */
    private static int oldAfkSeconds(ConfigUpdater file, String oldSwitch, String seconds, int otherwise,
                                     boolean older) {
        if (file.has(oldSwitch)) {
            if (!isTrue(file.value(oldSwitch))) {
                return 0;
            }
            if (!file.has(seconds)) {
                return otherwise;
            }
            return atMostZero(file.value(seconds)) ? AfkSettings.MIN_SECONDS
                    : wholeNumber(file.value(seconds), otherwise);
        }
        if (older) {
            return 0;
        }
        return Math.max(0, wholeNumber(file.value(seconds), 0));
    }

    /**
     * Brings a number to its new place: with the key, its comment from the
     * built-in file and its value as it stands, where that is the number -
     * written anew where it is another or the file lacks the key.
     */
    private static void carry(ConfigUpdater file, String path, String newPath, int value) {
        if (file.has(path) && wholeNumber(file.value(path), value - 1) == value) {
            file.move(path, newPath);
        } else {
            setOrAdd(file, newPath, String.valueOf(value));
            file.remove(path);
        }
    }

    private static String lower(String value) {
        return value.toLowerCase(Locale.ROOT);
    }

    /**
     * Where a hit in the way "custom" took 0 or less, the way says
     * {@code false} - nothing - and the number gets one that is allowed.
     */
    private static void nothingInsteadOfZero(ConfigUpdater file, String amount, String mode, String allowed) {
        if (atMostZero(file.value(amount))) {
            if ("custom".equalsIgnoreCase(file.value(mode))) {
                setOrAdd(file, mode, "false");
            }
            setOrAdd(file, amount, allowed);
        }
    }

    /** Writes a start that costs nothing: no experience, no money, no items. */
    private static void nothingToPay(ConfigUpdater file) {
        setOrAdd(file, "start-cost.xp", "0");
        setOrAdd(file, "start-cost.money", "0.0");
        if (!file.holdsNothing(START_COST_ITEMS)) {
            setOrAdd(file, START_COST_ITEMS, "{}");
        }
    }

    /**
     * Takes a switch out that shows a part of what another one shows now:
     * off, the other one is off as well, as no part is shown that was off.
     */
    private static void fold(ConfigUpdater file, String part, String whole) {
        if (isFalse(file.value(part)) && !isFalse(file.value(whole))) {
            setOrAdd(file, whole, "false");
        }
        file.remove(part);
    }

    /**
     * One storage for everything: a storage of a section's own goes, see
     * {@link SettingValues#OWN_STORAGE}. What one of them kept on the disk
     * stays there - the one at the top says file then, where it said memory.
     * A file from before there was one at the top, whose sections kept
     * everything in memory, gets memory there. Otherwise what was in memory
     * alone is kept on the disk from now on, as the top says; nothing is lost
     * by that. The same as {@link SettingValues#storage} reads a file the
     * update could not change.
     */
    private static void oneStorage(ConfigUpdater file) {
        boolean kept = false;
        boolean inMemory = false;
        for (String own : SettingValues.OWN_STORAGE) {
            if (file.has(own)) {
                boolean memory = SettingValues.isMemory(file.value(own));
                kept |= !memory;
                inMemory |= memory;
            }
        }
        if (kept && SettingValues.isMemory(file.value(SettingValues.STORAGE))) {
            setOrAdd(file, SettingValues.STORAGE, "file");
        } else if (inMemory && !kept && !file.has(SettingValues.STORAGE)) {
            file.add(SettingValues.STORAGE, "memory");
        }
        for (String own : SettingValues.OWN_STORAGE) {
            file.remove(own);
        }
    }

    /**
     * Puts one switch in the place of several that each showed a part of the
     * same: on only where all of them were, as no part is shown that was
     * off - which takes the parts that were on with it. Where the file has
     * the new one already, the old ones only go.
     */
    private static void merge(ConfigUpdater file, List<String> oldSwitches, String newSwitch) {
        boolean any = false;
        boolean all = true;
        for (String old : oldSwitches) {
            any |= file.has(old);
            all &= !isFalse(file.value(old));
        }
        if (any && !all && !file.has(newSwitch)) {
            setOrAdd(file, newSwitch, "false");
        }
        for (String old : oldSwitches) {
            file.remove(old);
        }
    }

    /** The keys of the section {@code follow} with these names. */
    private static List<String> inFollow(List<String> names) {
        return names.stream().map(name -> CamSettings.FOLLOW_SECTION + "." + name).toList();
    }

    /**
     * A number of ticks as seconds, without trailing zeros: 60 is 3, 50 is
     * 2.5 - or {@code null} for what is no number of 0 or more.
     */
    static String ticksToSeconds(String ticks) {
        if (ticks == null) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(ticks.trim());
            if (value.signum() < 0) {
                return null;
            }
            return value.divide(BigDecimal.valueOf(20)).stripTrailingZeros().toPlainString();
        } catch (NumberFormatException | ArithmeticException notANumber) {
            return null;
        }
    }

    /** A whole number as the file has it, or {@code otherwise} for none or another value. */
    private static int wholeNumber(String value, int otherwise) {
        if (value == null) {
            return otherwise;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException notANumber) {
            return otherwise;
        }
    }

    /**
     * Takes the switch of lists of {@code cam-area} out: off, the lists are
     * empty now; on, they stay - and get the example they had out of the box
     * where the file lacks them.
     */
    private static void areaList(ConfigUpdater file, String oldSwitch, boolean onByDefault, List<String> lists,
                                 List<String> example) {
        if (file.has(oldSwitch)) {
            boolean on = onByDefault ? !isFalse(file.value(oldSwitch)) : isTrue(file.value(oldSwitch));
            for (int i = 0; i < lists.size(); i++) {
                if (!on) {
                    setOrAdd(file, lists.get(i), "[]");
                } else if (!file.has(lists.get(i))) {
                    file.add(lists.get(i), example.get(i));
                }
            }
        }
        file.remove(oldSwitch);
    }

    /** Whether a value is the truth value false, the way YAML reads it. */
    private static boolean isFalse(String value) {
        return "false".equalsIgnoreCase(value);
    }

    /** Whether a value is the truth value true, the way YAML reads it. */
    private static boolean isTrue(String value) {
        return "true".equalsIgnoreCase(value);
    }

    /** Whether a value is this number, as the reader takes it: 11.0 is 11. */
    private static boolean isNumber(String value, int number) {
        if (value == null) {
            return false;
        }
        try {
            return Double.parseDouble(value.trim()) == number;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    /** Whether a value is a number of 0 or less. */
    private static boolean atMostZero(String value) {
        if (value == null) {
            return false;
        }
        try {
            return Double.parseDouble(value.trim()) <= 0.0;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    /**
     * Gives a key a value of its own, for a setting another key said
     * something about until it went: written anew where the file has it,
     * added where it lacks it.
     */
    private static void setOrAdd(ConfigUpdater file, String path, String value) {
        file.assign(path, value);
    }

    /**
     * The texts that said what a player picks is kept until he leaves, on
     * {@code storage: memory}, each with what it said out of the box until
     * the eighth tidying up and what it says since.
     */
    private static final Map<String, List<String>> UNTIL_RESTART = Map.of(
            "nightvision-set-memory", List.of("&aNight vision in cam mode: {mode} (until you log out).",
                    "&aNight vision in cam mode: {mode} (until the server restarts)."),
            "time-set-memory", List.of("&aCam time: {time} (only you see it, until you log out).",
                    "&aCam time: {time} (only you see it, until the server restarts)."),
            "weather-set-memory", List.of("&aCam weather: {weather} (only you see it, until you log out).",
                    "&aCam weather: {weather} (only you see it, until the server restarts)."));

    /**
     * The texts of photo mode that named everything it hides, each with what
     * it said out of the box until the tenth tidying up and what it says
     * since - as it is to stand in the file, in quotes. Since then each
     * player picks what it hides.
     */
    private static final Map<String, List<String>> OWN_PICTURE_TEXTS = Map.of(
            "photo-started", List.of("&aPhoto mode on: players, bodies, mobs and items hidden.",
                    "\"&aPhoto mode on: {hidden} hidden.\""),
            "menu-photo-lore", List.of("&7Hides players, bodies,\n&7mobs and items.",
                    "\"&7Hides what is in the way\\n&7of a picture, for you alone.\""));

    /**
     * The lines of the comment of {@code player.name-format} in the language
     * file that named the keys of {@code appearance} under {@code camera-mode},
     * as they came until the eleventh tidying up and as they read since.
     */
    static final Map<String, String> IN_ORDER_LANGUAGE_COMMENTS = Map.of(
            "# The name over the camera player (camera-mode.name-visible), \\n starting a new line. Its colour is "
                    + "the colour code",
            "# The name over the camera player (appearance.name-visible), \\n starting a new line. Its colour is "
                    + "the colour code",
            "# at its start; without one it has the colour of the outline (camera-mode.outline-color), white without "
                    + "an outline.",
            "# at its start; without one it has the colour of the outline (appearance.outline-color), white without "
                    + "an outline.");

    /**
     * The line of the comment of {@code config-update-failed} in the language
     * file that counted three reasons for {@code {error}}, of the four that
     * stand below it, as it came until then - and as it reads since.
     */
    static final Map<String, String> FOUR_REASONS_COMMENT = Map.of(
            "# The file lacks entries but could not be completed; {error} is one of the three below.",
            "# The file lacks entries but could not be completed; {error} is one of the four below.");

    /**
     * The lines of the comment over {@code signal-quality-excellent} in the
     * language file that sent the reader to {@code signal.levels} in
     * config.yml, which went into the code, as they came until the eighteenth
     * tidying up - and as they read since, with the levels themselves.
     */
    static final List<String> SIGNAL_LEVELS_COMMENT_BEFORE = List.of(
            "# {quality} in actionbar-signal, each with the ping icon of as many bars: excellent (five), good, "
                    + "medium, weak from the",
            "# percent signal.levels in config.yml names for them, below that very weak (one), and none once the "
                    + "signal is gone",
            "# (the red cross).");
    static final List<String> SIGNAL_LEVELS_COMMENT = List.of(
            "# {quality} in actionbar-signal, each with the ping icon of as many bars: excellent (five) from 80 "
                    + "percent on, good",
            "# from 60, medium from 40 and weak from 20, below that very weak (one), and none once the signal is "
                    + "gone (the red",
            "# cross).");

    /**
     * The text of {@code stats-usage}, with what it said out of the box until
     * the eighteenth tidying up and what it says since: {@code stats player}
     * ahead of {@code stats reset}, as everywhere else - the usage of
     * {@code /cam}, the comment of {@code statistics}, the line of
     * {@code menu.admin-access}, the rights in plugin.yml and the suggestions
     * of the tab key.
     */
    static final List<String> STATS_USAGE = List.of(
            "&eUse /cam stats, /cam stats reset [name] or /cam stats player <name>.",
            "&eUse /cam stats, /cam stats player <name> or /cam stats reset [name].");

    /**
     * {@code menu-spots-empty-public-lore} as it was, naming a right-click on
     * the book that does nothing else than a left-click since a new spot has
     * a page of its own, and as it reads now.
     */
    static final List<String> EMPTY_PUBLIC_LORE = List.of(
            "&7Right-click the book on the right\n&7to save a public one.",
            "&7Click the book on the right\n&7and pick public to save one.");

    /**
     * The changes of {@code lang/en.yml}: the texts of the ways of the spot
     * menu that went with {@code viewpoints.create-page} and
     * {@code viewpoints.options.enabled} - the note of
     * {@code signal.levels}, and the page of options with nothing on it,
     * which there is no more since deleting a spot has no switch - the note
     * that {@code /cam stop} is switched off, which it cannot be since the
     * sixth tidying up, and the ones that {@code /cam ban} and
     * {@code /cam follow invite all} are, which they cannot be since the
     * seventh - and the texts that said what a player picks is kept until he
     * leaves, which {@code storage: memory} keeps until a restart since the
     * eighth, and those of photo mode that named everything it hides, which
     * each player picks since the tenth - and the comment that named two keys
     * of {@code appearance} where they stood until the eleventh, and the one
     * that counted the reasons of {@code config-update-failed} wrong - and,
     * since the eighteenth, the comment that sent the reader to
     * {@code signal.levels}, and {@code stats-usage}, which named
     * {@code stats reset} ahead of {@code stats player} - and the text that
     * told of a right-click for a public spot.
     */
    static final List<ConfigUpdater.Migration> LANGUAGE = List.of(
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, file -> {
                for (String text : List.of("menu-admin-spot-actions", "menu-admin-spot-actions-bedrock",
                        "menu-admin-spot-actions-shared", "menu-admin-spot-actions-shared-bedrock",
                        "menu-new-spot-lore-public", "menu-new-spot-lore-public-bedrock", "menu-pick-spot-delete",
                        "menu-pick-spot-offline", "menu-pick-spot-private", "menu-pick-spot-public",
                        "menu-pick-spot-share", "menu-pick-spot-take-down", "menu-public-own-actions",
                        "menu-public-own-actions-bedrock", "menu-spot-actions", "menu-spot-actions-bedrock",
                        "menu-spot-actions-share", "menu-spot-actions-share-bedrock", "menu-spot-name-public",
                        "menu-spot-name-public-form")) {
                    file.remove("messages." + text);
                }
                // The note on signal.levels that did not go down, which went
                // with the levels into the code.
                file.remove("messages.config-not-descending");
                file.remove("messages.menu-spot-options-none");
                file.remove("messages.menu-spot-options-none-lore");
                // /cam stop has no switch any more, only its right.
                file.remove("messages.stop-off");
                // Nor /cam ban and /cam follow all since the seventh.
                for (String text : List.of("ban-off", "tour-invite-all-off")) {
                    file.remove("messages." + text);
                }
                // Since the eighth storage: memory keeps what a player picks
                // until a restart, not only until he leaves: a text that
                // still says so as it did out of the box says it anew. One
                // of his own stays.
                for (Map.Entry<String, List<String>> text : UNTIL_RESTART.entrySet()) {
                    file.renameValue("messages." + text.getKey(), value -> value.equals(text.getValue().get(0))
                            ? "\"" + text.getValue().get(1) + "\"" : null);
                }
                // Since the tenth photo mode hides what each player picks: a
                // text that still names all of it as it did out of the box
                // says it anew. One of his own stays.
                for (Map.Entry<String, List<String>> text : OWN_PICTURE_TEXTS.entrySet()) {
                    file.renameValue("messages." + text.getKey(),
                            value -> value.equals(text.getValue().get(0)) ? text.getValue().get(1) : null);
                }
                // Since the eleventh what the others see of a camera player has
                // a section of its own in config.yml: the comment that names two
                // of its keys says where, as long as it reads as it came.
                for (Map.Entry<String, String> comment : IN_ORDER_LANGUAGE_COMMENTS.entrySet()) {
                    file.rewordComment(comment.getKey(), comment.getValue());
                }
                // The comment of config-update-failed counts the reasons below
                // it right, as long as it reads as it came.
                for (Map.Entry<String, String> comment : FOUR_REASONS_COMMENT.entrySet()) {
                    file.rewordComment(comment.getKey(), comment.getValue());
                }
                // Since the eighteenth the comment of the levels of the signal
                // names them, now that config.yml has no signal.levels, and
                // stats-usage names stats player ahead of stats reset - each
                // only as long as it reads as it came. One of his own stays.
                file.rewordComments(SIGNAL_LEVELS_COMMENT_BEFORE, SIGNAL_LEVELS_COMMENT);
                file.renameValue("messages.stats-usage",
                        value -> value.equals(STATS_USAGE.get(0)) ? "\"" + STATS_USAGE.get(1) + "\"" : null);
                file.renameValue("messages.menu-spots-empty-public-lore",
                        value -> value.equals(EMPTY_PUBLIC_LORE.get(0))
                                ? "\"" + EMPTY_PUBLIC_LORE.get(1).replace("\n", "\\n") + "\"" : null);
            }));

    /**
     * The comment of {@code config-updated} in {@code message-settings.yml}
     * as it reads since the twentieth tidying up: the texts of the updater
     * stand around config-updated in the language file, in the order they
     * come - and as it read until then, when they stood behind it. A
     * language file that is not new keeps its order, and the words of now
     * hold for either.
     */
    static final List<String> UPDATER_SWITCH_COMMENT = List.of(
            "# Die Hinweise des Updaters - eine Datei ergänzt, etwas umbenannt, herausgenommen oder "
                    + "verschoben (config-updated und",
            "# die Texte daneben in der Sprachdatei) - im Chat dessen, der neu geladen hat. In der Konsole "
                    + "stehen sie immer.");
    static final List<String> UPDATER_SWITCH_COMMENT_BEFORE = List.of(
            UPDATER_SWITCH_COMMENT.get(0),
            "# die Texte dahinter in der Sprachdatei) - im Chat dessen, der neu geladen hat. In der Konsole "
                    + "stehen sie immer.");

    /**
     * The comments of {@code config-notes} and {@code config-updated} in
     * {@code message-settings.yml}, in English as they came along from the
     * language file - also into a file of the switches taken over from an
     * older one - and in German as they read now, each line for line.
     */
    static final Map<List<String>, List<String>> GERMAN_SWITCH_COMMENTS = Map.of(
            List.of("# The notes on settings that have no effect (config-no-effect), in the chat of who reloaded. "
                            + "In the console they",
                    "# always stand."),
            List.of("# Die Hinweise auf Einstellungen ohne Wirkung (config-no-effect) im Chat dessen, der neu "
                            + "geladen hat. In der Konsole",
                    "# stehen sie immer."),
            List.of("# The notes when config.yml or lang/en.yml was completed or a setting in it renamed "
                            + "(config-updated and",
                    "# those after it), in the chat of who reloaded. In the console they always stand."),
            UPDATER_SWITCH_COMMENT);

    /**
     * The changes of {@code message-settings.yml}, the switches of the
     * messages, which stood in the language file until they got a file of
     * their own: the switch of the name of a public spot, which went with
     * the ways of the spot menu, and those of the notes that {@code /cam stop}
     * is switched off, since the sixth tidying up, and {@code /cam ban} and
     * {@code /cam follow invite all}, since the seventh. A file that is taken
     * over from an older language file still has them. And the comments of
     * {@code config-notes} and {@code config-updated}, which came along from
     * the language file in English, in German like the rest of the file -
     * and that of {@code config-updated} without the texts "behind" it, since
     * the twentieth tidying up.
     */
    static final List<ConfigUpdater.Migration> SWITCHES = List.of(
            new ConfigUpdater.Migration(ConfigUpdater.Migration.ALWAYS, file -> {
                for (String text : List.of("menu-spot-name-public", "stop-off", "ban-off", "tour-invite-all-off")) {
                    file.remove(Messages.SWITCHES + "." + text);
                }
                // As long as they read as they came: one of his own stays.
                for (Map.Entry<List<String>, List<String>> comment : GERMAN_SWITCH_COMMENTS.entrySet()) {
                    file.rewordComments(comment.getKey(), comment.getValue());
                }
                file.rewordComments(UPDATER_SWITCH_COMMENT_BEFORE, UPDATER_SWITCH_COMMENT);
            }));

    /**
     * Takes the switches of the messages out of {@code lang/en.yml}, once
     * they are safe in a file of their own, see {@link ConfigFile}: left
     * there, they would look as if they still applied.
     */
    static final ConfigUpdater.Migration SWITCHES_MOVED_OUT = new ConfigUpdater.Migration(
            ConfigUpdater.Migration.ALWAYS, file -> file.remove(Messages.SWITCHES));

    /**
     * The lines of comments that spoke of the menu, the sounds and the
     * switches of the messages as standing in config.yml and in the language
     * file, as the jar had them until those got files of their own - and as
     * they read since.
     */
    static final Map<String, String> IN_PARTS_COMMENTS = Map.of(
            "# Fehlende Einstellungen trägt das Plugin beim Start und bei /cam reload selbst ein (die alte Datei liegt "
                    + "dann als config.yml.bak daneben); eigene Werte und Kommentare bleiben.",
            "# Fehlende Einstellungen trägt das Plugin beim Start und bei /cam reload selbst ein, auch in die Dateien "
                    + "daneben (die alte Datei liegt dann in plugins/CamFly/backups); eigene Werte und Kommentare "
                    + "bleiben.",
            "# Warnungen und Meldungen, die in der Sprachdatei unter message-settings auf actionbar stehen, kommen auch "
                    + "bei false.",
            "# Warnungen und Meldungen, die in der message-settings.yml auf actionbar stehen, kommen auch bei false.",
            "# Alarm, wenn dem Körper Gefahr droht: ein Ton (sounds.body-alarm) und eine Zeile in der Action-Bar",
            "# Alarm, wenn dem Körper Gefahr droht: ein Ton (body-alarm in der sounds.yml) und eine Zeile in der "
                    + "Action-Bar",
            "# Anstupsen: Ein anderer Spieler klickt den Körper mit Rechtsklick an, und der Spieler im Cam-Modus hört "
                    + "sounds.nudge.",
            "# Anstupsen: Ein anderer Spieler klickt den Körper mit Rechtsklick an, und der Spieler im Cam-Modus hört "
                    + "den Ton nudge aus der sounds.yml.",
            "# Warnung kurz vor dem Ende durch Zeitlimit oder Akku: ein Ton (sounds.end-warning) und eine Zeile in der "
                    + "Action-Bar",
            "# Warnung kurz vor dem Ende durch Zeitlimit oder Akku: ein Ton (end-warning in der sounds.yml) und eine "
                    + "Zeile in der Action-Bar",
            "# Skin des Kopfs (auch des Menü-Knopfs camera_head): Adresse von textures.minecraft.net, die lange Zahl am "
                    + "Ende oder der Base64-\"Value\" von Seiten wie minecraft-heads.com",
            "# Skin des Kopfs (auch des Menü-Knopfs camera_head in der menu.yml): Adresse von textures.minecraft.net, "
                    + "die lange Zahl am Ende oder der Base64-\"Value\" von Seiten wie minecraft-heads.com",
            "# Jeder Knopf tut dasselbe wie sein Befehl; was in dieser Datei aus ist, fehlt im Menü.",
            "# Jeder Knopf tut dasselbe wie sein Befehl; was in der config.yml aus ist, fehlt im Menü.");

    /**
     * The line of the table of contents for the camera and the flight, as the
     * jar has it since the sixteenth tidying up: with the photo mode, without
     * the teleports, with the fire, see {@link #eachInItsGroup}, and what a
     * camera player sees for himself in the order of the menu, see
     * {@link #asInTheMenu}.
     */
    private static final String CAMERA_NOW = "#   Kamera & Flug ....... camera-mode, signal, flight-speed, "
            + "photo-mode, cam-time, cam-weather, night-vision, fireguard, action-bar";

    /** The line of the table of contents for the look since the fifteenth tidying up, without the fire. */
    private static final String LOOK_NOW = "#   Aussehen ............ appearance, camera-particles, camera-head";

    /** The line of the table of contents for the limits since the fifteenth tidying up, without AFK. */
    private static final String LIMITS_NOW = "#   Limits .............. flight-limit, time-limit, battery, end-warning";

    /** The line of the table of contents for the protection since the fourteenth tidying up, with the teleports. */
    private static final String SAFETY_NOW = "#   Schutz .............. cam-area, portals, teleports, cam-commands, "
            + "anti-scouting, hide-ores, progress-guard, mob-spawning";

    /**
     * The line of the table of contents for the jumps and the following, the
     * group of the commands for players until the fourteenth tidying up - in
     * the order of the menu since the sixteenth, see {@link #asInTheMenu}.
     */
    private static final String PLAYERS_NOW = "#   Springen & Folgen ... back-command, resume-command, viewpoints, follow";

    /**
     * The line of the table of contents for the admins and the overview, as
     * the jar had it from the twelfth tidying up on until the fifteenth.
     */
    private static final String ADMINS_BEFORE = "#   Admin & Überblick ... cam-list, statistics, cam-log, cam-trail";

    /** The same since the fifteenth tidying up, with AFK, see {@link #eachInItsGroup}. */
    private static final String ADMINS = "#   Admin & Überblick ... cam-list, afk, statistics, cam-log, cam-trail";

    /**
     * The lines of comments that named the places of before the eleventh
     * tidying up, see {@link #inOrder}, as the jar had them until then - and
     * as they read now: the groups of the table of contents that changed,
     * the comment of {@code cam-safety}, which says more than the fight now,
     * and the one that named the colour of the outline. The groups that the
     * twelfth to the sixteenth tidying up changed again go straight to their
     * words of now, see {@link #TOGETHER_COMMENTS},
     * {@link #VIEW_TOGETHER_COMMENTS}, {@link #JUMPS_AND_TELEPORTS_COMMENTS},
     * {@link #EACH_IN_ITS_GROUP_COMMENTS} and {@link #AS_IN_THE_MENU_COMMENTS}.
     */
    static final Map<String, String> IN_ORDER_COMMENTS = Map.of(
            "#   Aussehen ............ camera-particles, camera-head, fireguard",
            LOOK_NOW,
            "#   Starten & Beenden ... cam-safety, start-delay, start-cost, exit-key, exit-click-guard",
            "#   Starten & Beenden ... cam-safety, cooldown, start-delay, start-cost, exit-key, exit-click-guard",
            "#   Limits .............. flight-limit, time-limit, battery, end-warning, afk, cooldown",
            LIMITS_NOW,
            "#   Funktionen .......... cam-list, statistics, cam-log, viewpoints, follow, cam-trail",
            ADMINS,
            "#   Befehle ............. back-command, resume-command, photo-mode, cam-time, cam-weather",
            PLAYERS_NOW,
            "# Kein Cam-Modus direkt nach einem Kampf - damit niemand in den Cam-Modus flüchtet.",
            "# Damit niemand in den Cam-Modus flüchtet: kein Start direkt nach einem Kampf, mit anderen Spielern in "
                    + "der Nähe oder mit schädlichen Effekten.",
            "#   outline     = Staub in der Farbe des Umrisses (camera-mode.outline-color)",
            "#   outline     = Staub in der Farbe des Umrisses (appearance.outline-color)");

    /**
     * The lines of the table of contents that named the places of before the
     * twelfth tidying up, see {@link #together}, as the jar had them from the
     * eleventh tidying up on - and as they read now: the groups that the
     * thirteenth to the sixteenth tidying up changed again go straight to
     * their words, see {@link #VIEW_TOGETHER_COMMENTS},
     * {@link #JUMPS_AND_TELEPORTS_COMMENTS}, {@link #EACH_IN_ITS_GROUP_COMMENTS}
     * and {@link #AS_IN_THE_MENU_COMMENTS}. A file of before the eleventh has its
     * own words in two of the groups, which {@link #IN_ORDER_COMMENTS} brings
     * to these straight away.
     */
    static final Map<String, String> TOGETHER_COMMENTS = Map.of(
            "#   Kamera & Flug ....... camera-mode, signal, portals, teleports, flight-speed, night-vision, action-bar",
            CAMERA_NOW,
            "#   Körper .............. body, body-alarm, nudge, mirror-damage, mob-spawning",
            "#   Körper .............. body, body-alarm, nudge, mirror-damage",
            "#   Schutz .............. cam-area, cam-commands, anti-scouting, hide-ores, progress-guard",
            SAFETY_NOW,
            "#   Überblick ........... cam-list, statistics, cam-log, cam-trail",
            ADMINS,
            "#   Befehle für Spieler . viewpoints, follow, back-command, resume-command, photo-mode, cam-time, "
                    + "cam-weather",
            PLAYERS_NOW);

    /**
     * The lines of the table of contents that named the places of before the
     * thirteenth tidying up, see {@link #viewTogetherPlayersFirst}, as the jar
     * had them from the twelfth tidying up on - and as they read now: in the
     * words of the fourteenth to the sixteenth tidying up straight away, see
     * {@link #JUMPS_AND_TELEPORTS_COMMENTS}, {@link #EACH_IN_ITS_GROUP_COMMENTS}
     * and {@link #AS_IN_THE_MENU_COMMENTS}.
     */
    static final Map<String, String> VIEW_TOGETHER_COMMENTS = Map.of(
            "#   Kamera & Flug ....... camera-mode, signal, teleports, flight-speed, night-vision, cam-time, "
                    + "cam-weather, action-bar",
            CAMERA_NOW,
            "#   Befehle für Spieler . viewpoints, follow, back-command, resume-command, photo-mode",
            PLAYERS_NOW);

    /**
     * The groups of the admins and of the players in the table of contents,
     * one below the other, as the jar had them from the twelfth tidying up on
     * - and as a file of before has them once {@link #IN_ORDER_COMMENTS} or
     * {@link #TOGETHER_COMMENTS} gave both their words of now.
     */
    static final List<List<String>> PLAYERS_FIRST_BEFORE = List.of(
            List.of(ADMINS_BEFORE,
                    "#   Befehle für Spieler . viewpoints, follow, back-command, resume-command, photo-mode"),
            List.of(ADMINS, PLAYERS_NOW));

    /**
     * The two groups as they stand since the thirteenth tidying up: the
     * players first - in the words of the fourteenth to the sixteenth
     * tidying up.
     */
    static final List<String> PLAYERS_FIRST = List.of(PLAYERS_NOW, ADMINS);

    /**
     * The lines of the table of contents that named the places of before the
     * fourteenth tidying up, see {@link #jumpsAndTeleports}, as the jar had
     * them from the thirteenth tidying up on - and as they read since: the
     * teleports from the camera and the flight to the protection, and the
     * commands for players as the jumps and the following, in their order.
     * A file of before the thirteenth tidying up gets the words of now from
     * the older ones straight away.
     */
    static final Map<String, String> JUMPS_AND_TELEPORTS_COMMENTS = Map.of(
            "#   Kamera & Flug ....... camera-mode, signal, teleports, flight-speed, night-vision, cam-time, "
                    + "cam-weather, photo-mode, action-bar",
            CAMERA_NOW,
            "#   Schutz .............. cam-area, portals, cam-commands, anti-scouting, hide-ores, progress-guard, "
                    + "mob-spawning",
            SAFETY_NOW,
            "#   Befehle für Spieler . viewpoints, follow, back-command, resume-command",
            PLAYERS_NOW);

    /**
     * The lines of comments that named the places of before the fifteenth
     * tidying up, see {@link #eachInItsGroup}, as the jar had them from the
     * fourteenth tidying up on - and as they read since: the fire from the
     * look to the camera and the flight, AFK from the limits to the overview,
     * and the comment of {@code appearance}, which names the mobs as well. A
     * file of before the fourteenth tidying up gets the words of now from the
     * older ones straight away.
     */
    static final Map<String, String> EACH_IN_ITS_GROUP_COMMENTS = Map.of(
            "#   Kamera & Flug ....... camera-mode, signal, flight-speed, night-vision, cam-time, cam-weather, "
                    + "photo-mode, action-bar",
            CAMERA_NOW,
            "#   Aussehen ............ appearance, camera-particles, camera-head, fireguard",
            LOOK_NOW,
            "#   Limits .............. flight-limit, time-limit, battery, end-warning, afk",
            LIMITS_NOW,
            ADMINS_BEFORE,
            ADMINS,
            "# Wie andere den Spieler im Cam-Modus sehen: wer ihn sieht, Unsichtbarkeit, Umriss und Name",
            "# Wie andere den Spieler im Cam-Modus sehen: wer ihn sieht, Unsichtbarkeit, Umriss, Name und ob Mobs "
                    + "ihn anschauen");

    /**
     * The lines of comments that named things in another order before the
     * sixteenth tidying up, see {@link #asInTheMenu}, as the jar had them
     * until then - and as they read since: the groups of the camera and of the
     * jumps in the order of the menu, and the line of
     * {@code menu.admin-access} in the order of the admin page. A file of
     * before the fifteenth tidying up gets the words of now for the groups
     * from the older tables straight away.
     */
    static final Map<String, String> AS_IN_THE_MENU_COMMENTS = Map.of(
            "#   Kamera & Flug ....... camera-mode, signal, flight-speed, night-vision, cam-time, cam-weather, "
                    + "photo-mode, fireguard, action-bar",
            CAMERA_NOW,
            "#   Springen & Folgen ... viewpoints, back-command, resume-command, follow",
            PLAYERS_NOW,
            "# Wie Admins an list, stats player, stats reset, stop, ban, unban, banlist, trail und tp kommen - Werte "
                    + "wie bei access.",
            "# Wie Admins an list, tp, stop, ban, unban, banlist, stats player, stats reset und trail kommen - Werte "
                    + "wie bei access.");

    /**
     * The commands of the admins over {@code cam-list}, one below the other,
     * as the jar had them until the sixteenth tidying up, see
     * {@link #asInTheMenu}: {@code /cam list} last.
     */
    static final List<String> ADMIN_COMMANDS_BEFORE = List.of(
            "#   /cam stop <Name|all>                 = den Cam-Modus eines Spielers oder aller beenden "
                    + "(camplugin.stop)",
            "#   /cam ban <Name|all> [Zeit] [Grund]   = aus dem Cam-Modus sperren, Zeit z. B. 30m, 2h, 1d - ohne Zeit "
                    + "für immer (camplugin.ban)",
            "#   /cam unban <Name|all> | banlist      = eine Sperre aufheben oder alle Sperren anzeigen "
                    + "(camplugin.ban)",
            "#   /cam list                            = wer gerade im Cam-Modus ist, mit Knöpfen zum Hinteleportieren "
                    + "(camplugin.teleport) und Beenden");

    /** The same lines since: {@code /cam list} first, as on the admin page of the menu. */
    static final List<String> ADMIN_COMMANDS = List.of(ADMIN_COMMANDS_BEFORE.get(3), ADMIN_COMMANDS_BEFORE.get(0),
            ADMIN_COMMANDS_BEFORE.get(1), ADMIN_COMMANDS_BEFORE.get(2));

    /** What is no setting any more. */
    private static final List<String> REMOVED = List.of(
            "action-bar.off-duration",
            "fireguard.tick-interval", "fireguard.radius-horizontal", "fireguard.radius-up", "fireguard.radius-down",
            "crash-protection",
            "portals.remember-blocked", "portals.remember-blocked-count", "portals.forget-changed",
            "portals.forget-radius",
            "cam-area.structures-cache-chunks",
            "viewpoints.create-page", "viewpoints.options.enabled");

    /**
     * The sections of the names that had a colour of their own, each with the
     * default colour it had then. Over the camera that has been the colour of
     * the outline since, see {@code CameraModeSettings}: a key that named
     * white only said what the file said anyway.
     */
    private static final String[][] NAME_COLORS = {{"camera-mode.name", "white"}, {"body.name", "yellow"}};

    /** The four switches that {@code follow.mirror-item-details} took the place of. */
    private static final List<String> OLD_ITEM_DETAILS = List.of("follow.mirror-count", "follow.mirror-enchantments",
            "follow.mirror-durability", "follow.mirror-name");

    /** What is no setting any more since the second tidying up: fine tuning fixed in the code. */
    private static final List<String> FIXED_NOW = List.of(
            "exit-click-guard.seconds", "web-map.bluemap", "web-map.dynmap", "web-map.squaremap", "bedrock.map-icons",
            "body.mob-target-heads", "menu.ban-shift-step", "signal.levels");

    /**
     * What is no setting any more since the third tidying up: the switch that
     * only hid the stop button of {@code /cam list}, and the one that could
     * keep a player from ever deleting a spot.
     */
    private static final List<String> NO_TRAPS = List.of("cam-list.stop", "viewpoints.options.delete");

    /**
     * What is no setting any more since the fourth tidying up, fixed in the
     * code: the menu that keeps itself up to date, the commands behind the
     * buttons in the chat of Bedrock, the way of a follower in the statistics
     * and the Unbreaking enchantment against the wear of the armour.
     */
    private static final List<String> FIXED_IN_FOURTH = List.of("menu.live-update", "bedrock.chat-commands",
            "statistics.count-follow-distance", "mirror-damage.respect-unbreaking");

    /**
     * What is no setting any more since the fifth tidying up: the switches
     * on the page of options of a spot that only hid a button - renaming, the
     * icon and sharing come on the page of a new spot all the same, and
     * sharing has viewpoints.sharing -, and the distance the body may be
     * moved, which nobody had reason to change.
     */
    private static final List<String> FIXED_IN_FIFTH = List.of("viewpoints.options.rename",
            "viewpoints.options.icon", "viewpoints.options.share", "body.move-threshold");

    /**
     * What is no setting any more since the sixth tidying up, fixed in the
     * code: the switch of {@code /cam stop}, which its right
     * {@code camplugin.stop} says alone, and the notches of the bossbars.
     */
    private static final List<String> FIXED_IN_SIXTH = List.of("stop-command.enabled",
            "time-limit.bossbar-notches", "battery.bossbar-notches", "cooldown.bossbar-notches");

    /**
     * What is no setting any more since the seventh tidying up, fixed in the
     * code: the wait between the messages at a border - and its name of
     * before the first tidying up -, the switch of
     * {@code /cam follow invite all}, which a leader always has now - it
     * invites no one he could not invite one by one -, and the switch of
     * {@code /cam ban}, which its right {@code camplugin.ban} says alone, like
     * that of {@code /cam stop}.
     */
    private static final List<String> FIXED_IN_SEVENTH = List.of("camera-mode.warning-cooldown",
            "camera-mode.distance-warning-cooldown", "follow.invite-all", "cam-ban.enabled");

    /**
     * What is no setting any more since the eighth tidying up: the switch of
     * {@code /cam tp}, which its right {@code camplugin.teleport} says alone,
     * like those of {@code /cam stop} and {@code /cam ban}.
     */
    private static final List<String> FIXED_IN_EIGHTH = List.of("cam-list.teleport");

    /**
     * What is no setting any more since the tenth tidying up: what photo mode
     * hides, which each player picks for himself, and the ores of the cave
     * biomes alone, {@code hide-ores.where: biomes} with its list.
     */
    private static final List<String> FIXED_IN_TENTH = Stream.concat(
            PhotoSettings.OLD_KEYS.stream(), OreSettings.OLD_KEYS.stream()).toList();

    /** The keys of AFK players of before the ninth tidying up that are left once their values have moved. */
    private static final List<String> OLD_AFK_KEYS = List.of(AfkSettings.OLD_END_SWITCH,
            AfkSettings.OLD_WARNING_PERCENT, AfkSettings.OLD_STATISTICS_SWITCH, AfkSettings.OLD_END_SECONDS,
            AfkSettings.OLD_WARNING, AfkSettings.OLD_STATISTICS_SECONDS);
    private static final String COOLDOWN_SECONDS = "cooldown.seconds";
    private static final String START_DELAY_SECONDS = "start-delay.seconds";
    private static final String START_COST_ITEMS = "start-cost.items";
    private static final String MIRROR_EFFECTS = "follow.mirror-effects";
    private static final String MIRROR_HANDS = "follow.mirror-hands";
    private static final String GUIDE_LOOK = CamSettings.FOLLOW_SECTION + "." + FollowSettings.LEADER_LOOK;
    private static final String NEARBY_RADIUS = "cam-safety.nearby-radius";
    private static final String PLAYER_RADIUS = "body-alarm.player-radius";
    private static final String MOB_TARGET = "body.mob-target";
    private static final String MOB_TARGET_RADIUS = "body.mob-target-radius";
    private static final String CAM_COMMANDS_MODE = "cam-commands.mode";
    private static final String BORDER_MODE = "camera-mode.border-mode";
    private static final String BORDER_RADIUS = "camera-mode.border-radius";
    private static final String DISTANCE_MODE = "camera-mode.max-distance-mode";
    private static final String AREA_LEVEL = "cam-area.level";
}
