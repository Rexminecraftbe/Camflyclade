package de.elia.cameraplugin.config;

import de.elia.cameraplugin.afk.AfkSettings;
import de.elia.cameraplugin.bedrock.BedrockSettings;
import de.elia.cameraplugin.cost.StartCostSettings;
import de.elia.cameraplugin.display.ActionBarSettings;
import de.elia.cameraplugin.fire.CamFireGuard;
import de.elia.cameraplugin.menu.AdminButton;
import de.elia.cameraplugin.menu.MenuButton;
import de.elia.cameraplugin.menu.MenuSettings;
import de.elia.cameraplugin.mirrordamage.MirrorDamageSettings;
import de.elia.cameraplugin.ore.OreSettings;
import de.elia.cameraplugin.photo.PhotoSettings;
import de.elia.cameraplugin.resume.ResumeSettings;
import de.elia.cameraplugin.session.CameraModeSettings;
import de.elia.cameraplugin.sound.SoundSettings;
import de.elia.cameraplugin.spot.SpotSettings;
import de.elia.cameraplugin.start.CamSafetySettings;
import de.elia.cameraplugin.stats.StatsSettings;
import de.elia.cameraplugin.timelimit.TimeLimitSettings;
import de.elia.cameraplugin.tour.FollowSettings;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * The config file and the language file the jar brings along, as
 * {@link ConfigFile} handles them on every start and {@code /cam reload}:
 * {@link ConfigUpdater} has to be able to give each key back to a server
 * owner's file that lacks it, with its comment, and without changing a value.
 */
class BundledFilesTest {

    /** Of the language file every so many keys are taken out, besides the first and last of each section. */
    private static final int LANGUAGE_SAMPLE = 20;

    /**
     * The setting the tenth tidying up brings, which every file from before
     * it gets: the texture of the camera head.
     */
    private static final String HEAD_TEXTURE = "camera-head.texture";

    /**
     * The colour of the outline, which came after the tenth tidying up. A
     * file from before gets it with the section {@code appearance} since the
     * eleventh, which the first key moved there brings whole: it is no longer
     * among the keys added, see {@link #inOrderRenamed}.
     */
    private static final String OUTLINE_COLOR = CameraModeSettings.APPEARANCE + ".outline-color";

    /** What the eleventh tidying up moves in a file as the jar had it until then, see {@link EleventhTidyUp#renamed}. */
    private static Map<String, String> inOrderRenamed(String file) {
        return EleventhTidyUp.renamed(BuiltIn.text(file));
    }

    /**
     * These renames and those of the eleventh and the fifteenth tidying up in
     * this file, see {@link #inOrderRenamed} and {@link FifteenthTidyUp#renamed}.
     */
    private static Map<String, String> withInOrder(Map<String, String> renamed, String file) {
        Map<String, String> all = new LinkedHashMap<>(renamed);
        all.putAll(inOrderRenamed(file));
        return FifteenthTidyUp.with(all, BuiltIn.text(file));
    }

    /**
     * Where the web map shows a player in camera mode, which came after the
     * colour of the outline: every file from before gets it, after the look
     * of /cam resume and before the section of following.
     */
    private static final String CAM_PLAYERS = "web-map.cam-players";

    /**
     * What came with the colour of the outline, in a file as the jar had it
     * until then: the colours of the bossbars in small letters, and the
     * outline for Bedrock as dust in the colour of the outline in place of
     * the white of the jar.
     */
    private static final Map<String, List<String>> COLOURS = Map.of(
            "time-limit.bossbar-color", List.of("BLUE", "blue"),
            "battery.bossbar-color", List.of("GREEN", "green"),
            "cooldown.bossbar-color", List.of("BLUE", "blue"),
            BedrockSettings.GLOW_PARTICLE, List.of("end_rod", BedrockSettings.OUTLINE));

    /** These values and those that came with the colour of the outline, see {@link #COLOURS}. */
    private static Map<String, List<String>> withColours(Map<String, List<String>> values) {
        Map<String, List<String>> all = new LinkedHashMap<>(values);
        all.putAll(COLOURS);
        return all;
    }

    @ParameterizedTest
    @ValueSource(strings = {BuiltIn.CONFIG, BuiltIn.MENU, BuiltIn.SOUNDS, BuiltIn.SWITCHES, BuiltIn.LANGUAGE})
    void builtInFileIsReadableAndItsLayoutUnderstood(String file) {
        String text = BuiltIn.text(file);

        BuiltIn.yaml(text);
        // Otherwise no file of a server owner would ever be completed.
        assertTrue(YamlOutline.of(lines(text)).isReliable(), "the updater cannot follow the layout of " + file);
    }

    @ParameterizedTest
    @ValueSource(strings = {BuiltIn.CONFIG, BuiltIn.SWITCHES, BuiltIn.LANGUAGE})
    void builtInFileLacksNothing(String file) {
        // config.yml as the updater sees it, with the files of its parts.
        String text = file.equals(BuiltIn.CONFIG) ? BuiltIn.config() : BuiltIn.text(file);

        ConfigUpdater.Result result = ConfigUpdater.update(text, text, ownKeys(file), migrations(file));

        assertFalse(result.changed(), "the file in the jar would be changed by its own update: " + result.added());
        assertNull(result.failure());
    }

    @Test
    void switchesOfTheMessagesAreTruthValuesOrActionbar() {
        ConfigReader reader = new ConfigReader(BuiltIn.yaml(BuiltIn.text(BuiltIn.SWITCHES)));

        // What Messages#check reports on every start.
        reader.checkSwitchSection("message-settings", Messages.ACTION_BAR, Set.of("enabled"));

        assertEquals(List.of(), describe(reader.getWarnings()));
    }

    /** The line of a value in the table over a setting, like "#   signal = ...": the value itself. */
    private static final java.util.regex.Pattern LINE_OF_A_VALUE =
            java.util.regex.Pattern.compile("\\s*#   ([a-z0-9-]+)\\s+= .*");

    @ParameterizedTest
    @ValueSource(strings = {BuiltIn.CONFIG, BuiltIn.MENU, BuiltIn.SOUNDS})
    void defaultsAreValuesTheirCommentsName(String file) {
        // A default with a typo, like ture for true, would have every server start with a note about it.
        String text = BuiltIn.text(file);
        YamlOutline outline = YamlOutline.of(lines(text));
        YamlConfiguration now = BuiltIn.yaml(text);
        YamlConfiguration before = BuiltIn.yaml(BuiltIn.configBeforeTwentyFirstTidyUp());
        List<String> wrong = new ArrayList<>();
        for (YamlOutline.Node node : keys(outline)) {
            // A switch may be on or off, whatever its comment says, and a list has values of its own.
            if (!node.children.isEmpty() || now.isList(node.path)
                    || now.isBoolean(node.path) && before.isBoolean(node.path)) {
                continue;
            }
            String value = String.valueOf(now.get(node.path));
            List<String> allowed = outline.lines().subList(outline.commentStart(node), node.line).stream()
                    .map(LINE_OF_A_VALUE::matcher).filter(java.util.regex.Matcher::matches)
                    .map(line -> line.group(1)).toList();
            // Without a table of values a switch is true or false and nothing else.
            if (allowed.isEmpty() ? before.isBoolean(node.path) : !allowed.contains(value)) {
                wrong.add(node.path + ": " + value);
            }
        }

        assertEquals(List.of(), wrong, file + ": no value of the setting");
    }

    @Test
    void forbiddenAreasOfTheJarHaveNamesAndStandInOneListOnly() {
        YamlConfiguration config = BuiltIn.yaml(BuiltIn.text(BuiltIn.CONFIG));
        YamlConfiguration language = BuiltIn.yaml(BuiltIn.text(BuiltIn.LANGUAGE));
        List<String> structures = new ArrayList<>(config.getStringList("cam-area.forbidden-structures-box"));
        structures.addAll(config.getStringList("cam-area.forbidden-structures-components"));

        // The language file names every structure and every biome of the game: a typo is none of them.
        assertEquals(List.of(), structures.stream()
                .filter(structure -> !language.contains("structure-names." + structure)).toList());
        assertEquals(List.of(), config.getStringList("cam-area.forbidden-biomes").stream()
                .filter(biome -> !language.contains("biome-names." + biome)).toList());
        // One that stands in both lists, or twice in one, is forbidden by neither.
        assertEquals(structures.stream().distinct().toList(), structures);
    }

    @TestFactory
    Stream<DynamicTest> everyKeyOfTheConfigFileComesBack() {
        String text = BuiltIn.config();
        YamlOutline outline = YamlOutline.of(lines(text));
        YamlConfiguration expected = BuiltIn.yaml(text);
        return keys(outline).stream()
                .filter(node -> !inOwnKeys(node.parent.path, CamSettings.UNLISTED_KEYS))
                // An older file without it gets fixed, see showModeOfAnOlderFileStaysFixed.
                .filter(node -> !node.path.equals("cam-trail.show-mode"))
                .map(node -> DynamicTest.dynamicTest(node.path,
                        () -> assertComesBack(BuiltIn.CONFIG, text, expected, outline, node)));
    }

    @TestFactory
    Stream<DynamicTest> keysOfTheLanguageFileComeBack() {
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        YamlOutline outline = YamlOutline.of(lines(text));
        YamlConfiguration expected = BuiltIn.yaml(text);
        List<YamlOutline.Node> all = keys(outline);
        List<YamlOutline.Node> sample = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            YamlOutline.Node node = all.get(i);
            List<YamlOutline.Node> siblings = node.parent.children;
            if (node.parent == outline.root() || i % LANGUAGE_SAMPLE == 0
                    || node == siblings.getFirst() || node == siblings.getLast()) {
                sample.add(node);
            }
        }
        return sample.stream().map(node -> DynamicTest.dynamicTest(node.path,
                () -> assertComesBack(BuiltIn.LANGUAGE, text, expected, outline, node)));
    }

    @TestFactory
    Stream<DynamicTest> switchesOfTheMessagesComeBack() {
        String text = BuiltIn.text(BuiltIn.SWITCHES);
        YamlOutline outline = YamlOutline.of(lines(text));
        YamlConfiguration expected = BuiltIn.yaml(text);
        List<YamlOutline.Node> all = keys(outline);
        List<YamlOutline.Node> sample = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            YamlOutline.Node node = all.get(i);
            List<YamlOutline.Node> siblings = node.parent.children;
            if (node.parent == outline.root() || i % LANGUAGE_SAMPLE == 0
                    || node == siblings.getFirst() || node == siblings.getLast()) {
                sample.add(node);
            }
        }
        return sample.stream().map(node -> DynamicTest.dynamicTest(node.path,
                () -> assertComesBack(BuiltIn.SWITCHES, text, expected, outline, node)));
    }

    @Test
    void showModeOfAnOlderFileStaysFixed() {
        String text = BuiltIn.config();
        List<String> lines = lines(text);
        YamlOutline outline = YamlOutline.of(lines);
        YamlOutline.Node showMode = outline.node("cam-trail.show-mode");
        assertTrue(outline.node("cam-trail.show-seconds") != null);

        ConfigUpdater.Result result = ConfigUpdater.update(without(lines, outline, showMode), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertEquals(List.of("cam-trail.show-mode"), result.added());
        assertEquals("fixed", BuiltIn.yaml(result.text()).getString("cam-trail.show-mode"));
    }

    @Test
    void fileFromBeforeFollowGetsItsKeysUnderTheNewNames() {
        String text = BuiltIn.config();
        List<String> lines = lines(text);
        // The new path of each key and its name in a file from the time of /cam tour.
        Map<String, String> oldNames = new LinkedHashMap<>();
        oldNames.put(CamSettings.FOLLOW_SECTION, CamSettings.OLD_FOLLOW_SECTION);
        oldNames.put("sounds.follow-invite", "tour-invite");
        oldNames.put("sounds.follow-reach", "tour-reach");
        for (MenuButton button : MenuButton.values()) {
            if (button.oldKey() != null) {
                oldNames.put("menu.buttons." + button.key(), button.oldKey());
            }
        }
        for (AdminButton button : AdminButton.values()) {
            if (button.oldKey() != null) {
                oldNames.put("menu.admin-buttons." + button.key(), button.oldKey());
            }
        }
        for (Map.Entry<String, String> name : oldNames.entrySet()) {
            YamlOutline.Node node = YamlOutline.of(lines).node(name.getKey());
            assertTrue(node != null, "not in the config file: " + name.getKey());
            String line = lines.get(node.line);
            lines.set(node.line, line.substring(0, node.keyStart) + name.getValue() + line.substring(node.keyEnd));
        }

        ConfigUpdater.Result result = ConfigUpdater.update(String.join("\n", lines), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(List.of(), result.added());
        assertEquals(oldNames.size(), result.renamed().size());
        for (Map.Entry<String, String> name : oldNames.entrySet()) {
            String newPath = name.getKey();
            int dot = newPath.lastIndexOf('.');
            String oldPath = dot < 0 ? name.getValue() : newPath.substring(0, dot + 1) + name.getValue();
            assertEquals(newPath, result.renamed().get(oldPath));
        }
        assertEquals(text, result.text());
    }

    /** The config file as the jar had it last with /cam tour, whose section and sounds got new names with /cam follow. */
    private static final String BEFORE_FOLLOW = "config-before-follow.yml";

    @Test
    void fileFromTheTimeOfTourKeepsWhatItsOwnerSet() {
        String old = BuiltIn.text(BEFORE_FOLLOW)
                .replace("  max-guests: 5\n", "  max-guests: 9\n")
                .replace("  guide-view: true\n", "  guide-view: false\n")
                .replace("  tour-invite:\n    enabled: true\n", "  tour-invite:\n    enabled: false\n");
        YamlConfiguration before = BuiltIn.yaml(old);
        assertEquals(9, before.getInt("tour.max-guests"));
        assertFalse(before.getBoolean("tour.guide-view", true));
        assertFalse(before.getBoolean("sounds.tour-invite.enabled", true));

        ConfigUpdater.Result result = ConfigUpdater.update(old, BuiltIn.config(),
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        YamlConfiguration after = BuiltIn.yaml(result.text());
        assertEquals(9, after.getInt("follow.max-followers"));
        assertFalse(after.getBoolean("follow.leader-view", true));
        assertFalse(after.contains("tour"));
        assertFalse(after.contains("sounds.tour-invite"));
        assertFalse(after.contains("follow.max-guests"));
        // Run again, nothing is left to do.
        assertFalse(ConfigUpdater.update(result.text(), BuiltIn.config(), CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG).changed());
    }

    /** The config file as the jar had it before it was tidied up: what every server has until its first start with this one. */
    private static final String BEFORE_TIDY_UP = "config-before-tidy-up.yml";

    @Test
    void fileFromBeforeTheTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();

        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.text(BEFORE_TIDY_UP), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        // The four switches of the items of the leader were all off, which the one that took their place is
        // anyway. Around them what the fifth tidying up writes anew.
        assertEquals(List.of("action-bar.on-seconds", AfkSettings.SECTION, SettingValues.STORAGE,
                HEAD_TEXTURE, ResumeSettings.LOOK, "follow.leader-look", "follow.mirror-hands",
                "follow.mirror-item-details", CAM_PLAYERS), result.added());
        assertTrue(result.removed().containsAll(List.of("crash-protection", "action-bar.off-duration",
                "viewpoints.create-page", "viewpoints.options.enabled", "portals.forget-radius",
                "cam-area.warning-cooldown", "time-limit.storage", "viewpoints.storage")), result.removed().toString());
        // The cooldown was off: its switch and its seconds go, the section has 0 of them.
        assertTrue(result.removed().containsAll(List.of(TimeLimitSettings.OLDER_COOLDOWN_SWITCH,
                "time-limit.cooldown-seconds")), result.removed().toString());
        assertFalse(result.renamed().containsKey(TimeLimitSettings.OLDER_COOLDOWN_SWITCH));
        // Straight to where it stands since the eleventh tidying up.
        assertEquals("appearance.player-visibility", result.renamed().get("camera-mode.player_visibility_mode"));
        assertEquals(List.of("2", "always"), result.values().get("cam-area.level"));
        // Every default of before is still in the file, under its new name - an update changes no value.
        YamlConfiguration expected = BuiltIn.withOldMenuSlots(BuiltIn.yaml(BuiltIn.oldDefaults(result.added())));
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // Done once: the next start finds nothing to do.
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void languageFileFromBeforeTheTidyUpLosesTheTextsOfTheOldWaysOfTheMenu() {
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        String before = text
                .replace("  menu-spot-actions-options: ", "  menu-spot-actions: \"old\"\n  menu-spot-actions-options: ");

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(List.of("messages.menu-spot-actions"), result.removed());
        assertEquals(text, result.text());
    }

    @Test
    void fileFromBeforeTheTidyUpKeepsWhatTheOwnerSet() {
        String text = BuiltIn.config();
        String before = BuiltIn.text(BEFORE_TIDY_UP)
                .replace("  player_visibility_mode: true", "  player_visibility_mode: cam")
                .replace("  allow_lava_flight: true", "  allow_lava_flight: false")
                .replace("  name-mode: 1", "  name-mode: 2")
                .replace("  movement-sensitivity: 1", "  movement-sensitivity: 0")
                .replace("  display: distance", "  display: false")
                .replace("  distance-warning-cooldown: 3", "  distance-warning-cooldown: 7")
                .replace("  cooldowns-enabled: false", "  cooldowns-enabled: true")
                .replace("  cooldown-seconds: 120", "  cooldown-seconds: 30")
                .replace("  bossbar-color: BLUE", "  bossbar-color: RED")
                .replace("  level: 2", "  level: 1")
                // viewpoints.storage and time-limit.storage, each by the line above it
                .replace("#            Aufrufe\n  storage: file", "#            Aufrufe\n  storage: memory")
                .replace("sind alle vorbei\n  storage: file", "sind alle vorbei\n  storage: memory");
        assertEquals(2, before.split("storage: memory", -1).length - 1, "the test no longer finds its lines");

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals("cam", actual.getString("appearance.player-visibility"));
        assertFalse(actual.getBoolean("camera-mode.allow-lava-flight"));
        assertEquals("ride", actual.getString("appearance.name-mode"));
        assertEquals("fixed", actual.getString("body.movement-sensitivity"));
        assertEquals("start-only", actual.getString("action-bar.display"));
        // The one wait at the borders went into the code in the seventh tidying up, whatever it was.
        assertFalse(actual.contains("camera-mode.warning-cooldown"));
        assertFalse(actual.contains("camera-mode.distance-warning-cooldown"));
        assertFalse(actual.contains(TimeLimitSettings.OLD_COOLDOWN_SWITCH));
        assertFalse(actual.contains(TimeLimitSettings.OLDER_COOLDOWN_SWITCH));
        assertEquals(30, actual.getInt("cooldown.seconds"));
        // In small letters, like the colours of the bossbars since the colour of the outline.
        assertEquals("red", actual.getString("time-limit.bossbar-color"));
        assertEquals("red", actual.getString("cooldown.bossbar-color"));
        assertEquals("start", actual.getString("cam-area.level"));
        // One storage for everything: the other sections kept theirs on the disk, and so it stays there.
        assertEquals("file", actual.getString("storage"));
        for (String own : SettingValues.OWN_STORAGE) {
            assertFalse(actual.contains(own), own);
        }
    }

    /**
     * The config file as the jar had it before the second tidying up, which
     * merged switches and fixed fine tuning in the code: what every server
     * has until its first start with this one.
     */
    private static final String BEFORE_FEWER_SWITCHES = "config-before-fewer-switches.yml";

    @Test
    void fileFromBeforeFewerSwitchesSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();

        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.text(BEFORE_FEWER_SWITCHES), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(List.of("action-bar.on-seconds", AfkSettings.SECTION, HEAD_TEXTURE,
                ResumeSettings.LOOK, "follow.leader-look", "follow.mirror-hands", "follow.mirror-item-details",
                CAM_PLAYERS), result.added());
        assertTrue(result.removed().containsAll(List.of("exit-click-guard.seconds", "web-map.bluemap",
                "web-map.dynmap", "web-map.squaremap", "bedrock.map-icons", "body.mob-target-heads", "menu.ban-shift-step",
                "signal.levels", "camera-mode.max-distance-enabled", "camera-mode.name.color", "body.name.color",
                "sounds.start.enabled", "sounds.follow-reach.enabled", "follow.mirror-count", "follow.mirror-name")),
                result.removed().toString());
        assertEquals(valuesSinceFourth(), result.values());
        // Renamed in the third, the fifth, the seventh and the eleventh tidying up, which run on it as well.
        assertEquals(withInOrder(renamedSinceThird(), BEFORE_FEWER_SWITCHES), result.renamed());
        // Every default of before is still in the file: an update changes no value.
        YamlConfiguration expected = BuiltIn.withOldMenuSlots(BuiltIn.yaml(BuiltIn.oldDefaults(result.added())));
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // Done once: the next start finds nothing to do.
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void fileFromBeforeFewerSwitchesKeepsWhatTheOwnerSet() {
        String text = BuiltIn.config();
        String before = BuiltIn.text(BEFORE_FEWER_SWITCHES)
                .replace("  max-distance-enabled: true", "  max-distance-enabled: false")
                .replace("  max-distance-mode: fixed", "  max-distance-mode: signal")
                .replace("    color: yellow", "    color: red")
                .replace("    enabled: true\n    sound: block.beacon.activate",
                        "    enabled: false\n    sound: block.beacon.activate")
                .replace("    enabled: true\n    sound: block.note_block.chime\n    volume: 1.0",
                        "    enabled: false\n    sound: block.note_block.chime\n    volume: 0.5")
                .replace("  mirror-count: false", "  mirror-count: true")
                .replace("  show-max-seconds: 300", "  show-max-seconds: 120")
                .replace("exit-click-guard:\n  enabled: true", "exit-click-guard:\n  enabled: false");
        assertTrue(before.contains("color: red") && before.contains("volume: 0.5")
                && before.contains("exit-click-guard:\n  enabled: false"), "the test no longer finds its lines");

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        // Switched off, max-distance is the value false of the mode now, whatever mode it had.
        assertEquals("false", actual.getString("camera-mode.max-distance-mode"));
        assertFalse(actual.contains("camera-mode.max-distance-enabled"));
        assertEquals(List.of("signal", "false"), result.values().get("camera-mode.max-distance-mode"));
        // A colour other than the default stays, and is read as before; the default one goes.
        assertEquals("red", actual.getString("body.name.color"));
        assertFalse(actual.contains("camera-mode.name.color"));
        // A sound switched off is one with volume 0.
        assertEquals(0.0, actual.getDouble("sounds.start.volume"));
        assertEquals(0.0, actual.getDouble("sounds.nudge.volume"));
        assertFalse(actual.contains("sounds.start.enabled"));
        assertEquals(1.0, actual.getDouble("sounds.end.volume"));
        // One of the four details shown is not all four: the one switch stays off.
        assertFalse(actual.getBoolean("follow.mirror-item-details"));
        assertFalse(actual.contains("follow.mirror-count"));
        // What can still be set stays as it was set; of exit-click-guard only the time goes, fixed now.
        assertEquals(120, actual.getInt("cam-trail.show-max-seconds"));
        assertFalse(actual.getBoolean("exit-click-guard.enabled", true));
        assertFalse(actual.contains("exit-click-guard.seconds"));
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void allFourDetailsOfTheItemsShownAreTheOneSwitchOn() {
        String text = BuiltIn.config();
        String before = BuiltIn.text(BEFORE_FEWER_SWITCHES)
                .replace("  mirror-count: false", "  mirror-count: true")
                .replace("  mirror-enchantments: false", "  mirror-enchantments: true")
                .replace("  mirror-durability: false", "  mirror-durability: true")
                .replace("  mirror-name: false", "  mirror-name: true");

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertTrue(actual.getBoolean("follow.mirror-item-details"));
        for (String old : List.of("mirror-count", "mirror-enchantments", "mirror-durability", "mirror-name")) {
            assertFalse(actual.contains("follow." + old), old);
        }
    }

    /**
     * The config file as the jar had it before the third tidying up, which
     * took out the border that is none, the switches that only hid a button
     * or kept a player from deleting his spots, and gave
     * {@code allow-invisibility-potion} a name that says what it does.
     */
    private static final String BEFORE_THIRD_TIDY_UP = "config-before-third-tidy-up.yml";

    @Test
    void fileFromBeforeTheThirdTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();

        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.text(BEFORE_THIRD_TIDY_UP), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(FIFTH_TIDY_UP_ADDED, result.added());
        List<String> removed = new ArrayList<>(List.of("cam-list.stop", "viewpoints.options.delete"));
        removed.addAll(FOURTH_TIDY_UP_REMOVED);
        removed.addAll(FIFTH_TIDY_UP_REMOVED);
        removed.addAll(SIXTH_TIDY_UP_REMOVED);
        removed.addAll(SEVENTH_TIDY_UP_REMOVED);
        removed.addAll(EIGHTH_TIDY_UP_REMOVED);
        removed.addAll(NINTH_TIDY_UP_REMOVED_PERCENT);
        removed.addAll(TENTH_TIDY_UP_REMOVED);
        assertEquals(removed, result.removed());
        assertEquals(withInOrder(renamedSinceThird(), BEFORE_THIRD_TIDY_UP), result.renamed());
        // The border of the file out of the box is one that holds: nothing about it changes. What does are
        // the switches that were off, in the fourth, the sixth and the seventh tidying up that run on it as well.
        assertEquals(valuesSinceFourth(), result.values());
        // Every default of before is still in the file: an update changes no value.
        YamlConfiguration expected = BuiltIn.withOldMenuSlots(BuiltIn.yaml(BuiltIn.oldDefaults(result.added())));
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // Done once: the next start finds nothing to do.
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void invisibilitySwitchedOffStaysOffUnderItsNewName() {
        YamlConfiguration actual = afterThirdTidyUp(
                "  allow-invisibility-potion: true", "  allow-invisibility-potion: false");

        assertFalse(actual.getBoolean("appearance.invisible", true));
        assertFalse(actual.contains(CameraModeSettings.OLD_INVISIBLE));
    }

    @Test
    void invisibilityWithUnderscoresGetsTheNewNameAtOnce() {
        String text = BuiltIn.config();
        String before = BuiltIn.text(BEFORE_TIDY_UP)
                .replace("  allow_invisibility_potion: true", "  allow_invisibility_potion: false");
        assertTrue(before.contains("allow_invisibility_potion: false"), "the test no longer finds its line");

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals("appearance.invisible", result.renamed().get("camera-mode.allow_invisibility_potion"));
        assertFalse(BuiltIn.yaml(result.text()).getBoolean("appearance.invisible", true));
    }

    @Test
    void borderModeFalseBecomesNoDistanceAndAreasOnlyAtTheStart() {
        ConfigUpdater.Result result = thirdTidyUp("  border-mode: barrier", "  border-mode: false");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        // Shut lava, water and powder snow stopped the step as push-back does.
        assertEquals("push-back", actual.getString("camera-mode.border-mode"));
        assertEquals("false", actual.getString("camera-mode.max-distance-mode"));
        assertEquals("start", actual.getString("cam-area.level"));
        assertEquals(List.of("false", "push-back"), result.values().get("camera-mode.border-mode"));
        assertEquals(List.of("fixed", "false"), result.values().get("camera-mode.max-distance-mode"));
        assertEquals(List.of("always", "start"), result.values().get("cam-area.level"));
        assertEquals(5, actual.getInt("camera-mode.border-radius"));
    }

    @Test
    void borderModeFalseLeavesTheSignalAndALevelThatDoesNotHoldInFlight() {
        YamlConfiguration actual = afterThirdTidyUp(
                "  border-mode: barrier", "  border-mode: false",
                "  max-distance-mode: fixed", "  max-distance-mode: signal",
                "  level: always", "  level: false");

        assertEquals("push-back", actual.getString("camera-mode.border-mode"));
        assertEquals("signal", actual.getString("camera-mode.max-distance-mode"));
        assertEquals("false", actual.getString("cam-area.level"));
    }

    @Test
    void wallBuiltNowhereIsNoBorderAsWell() {
        ConfigUpdater.Result result = thirdTidyUp("  border-radius: 5", "  border-radius: 0");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        assertEquals("push-back", actual.getString("camera-mode.border-mode"));
        assertEquals("false", actual.getString("camera-mode.max-distance-mode"));
        assertEquals("start", actual.getString("cam-area.level"));
        assertEquals(List.of("0", "5"), result.values().get("camera-mode.border-radius"));
    }

    @Test
    void radiusZeroUnderPushBackOnlyGetsAValue() {
        ConfigUpdater.Result result = thirdTidyUp("  border-radius: 5", "  border-radius: 0.0",
                "  border-mode: barrier", "  border-mode: push-back");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        // push-back held without a wall: it still does, and the distance and the areas hold with it.
        assertEquals("push-back", actual.getString("camera-mode.border-mode"));
        assertEquals("fixed", actual.getString("camera-mode.max-distance-mode"));
        assertEquals("always", actual.getString("cam-area.level"));
        assertEquals(5, actual.getInt("camera-mode.border-radius"));
        assertEquals(List.of("0.0", "5"), result.values().get("camera-mode.border-radius"));
        for (String path : List.of("camera-mode.border-mode", "camera-mode.max-distance-mode", "cam-area.level")) {
            assertFalse(result.values().containsKey(path), path);
        }
    }

    @Test
    void borderModeFalseWithoutTheSectionOfTheAreasBringsItWithLevelStart() {
        String text = BuiltIn.config();
        String before = BuiltIn.text(BEFORE_THIRD_TIDY_UP).replace("  border-mode: barrier", "  border-mode: false");
        YamlOutline outline = YamlOutline.of(lines(before));
        before = without(lines(before), outline, outline.node("cam-area"));

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        List<String> added = new ArrayList<>(List.of("cam-area"));
        added.addAll(FIFTH_TIDY_UP_ADDED);
        assertEquals(added, result.added());
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals("start", actual.getString("cam-area.level"));
        // The rest of the section as the jar has it.
        YamlConfiguration jar = BuiltIn.yaml(text);
        for (String path : jar.getConfigurationSection("cam-area").getKeys(true)) {
            if (!path.equals("level") && !jar.isConfigurationSection("cam-area." + path)) {
                assertEquals(jar.get("cam-area." + path), actual.get("cam-area." + path), path);
            }
        }
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void languageFileLosesThePageOfOptionsWithNothingOnIt() {
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        String before = text.replace("  menu-spot-options-rename: ",
                "  menu-spot-options-none: \"&7Nothing to change\"\n"
                        + "  menu-spot-options-none-lore: \"&7The server allows no options here.\"\n"
                        + "  menu-spot-options-rename: ");

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(List.of("messages.menu-spot-options-none", "messages.menu-spot-options-none-lore"),
                result.removed());
        assertEquals(text, result.text());
    }

    /**
     * The config file from before the third tidying up with these lines
     * changed, each pair the line and what it becomes, after the update.
     */
    private static ConfigUpdater.Result thirdTidyUp(String... replacements) {
        String before = BuiltIn.text(BEFORE_THIRD_TIDY_UP);
        for (int i = 0; i < replacements.length; i += 2) {
            assertEquals(1, before.split(replacements[i], -1).length - 1,
                    "the test does not find its line once: " + replacements[i]);
            before = before.replace(replacements[i], replacements[i + 1]);
        }
        String text = BuiltIn.config();
        ConfigUpdater.Result result = ConfigUpdater.update(before, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);
        assertNull(result.failure());
        // Done once: the next start finds nothing to do.
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
        return result;
    }

    private static YamlConfiguration afterThirdTidyUp(String... replacements) {
        return BuiltIn.yaml(thirdTidyUp(replacements).text());
    }

    /**
     * The config file as the jar had it before the fourth tidying up, which
     * took out the switches that a value of 0 or an empty list says as well,
     * fixed the ones nobody switches, and lets the wall be of solid blocks
     * only.
     */
    private static final String BEFORE_FOURTH_TIDY_UP = "config-before-fourth-tidy-up.yml";

    /** What the fourth tidying up takes out of a file as the jar had it, in this order. */
    private static final List<String> FOURTH_TIDY_UP_REMOVED = List.of("menu.live-update",
            "bedrock.chat-commands", "statistics.count-follow-distance", "mirror-damage.respect-unbreaking",
            "bedrock.apply-to", "cam-safety.enabled", "cam-safety.nearby-players", "body-alarm.players",
            "camera-particles.enabled", "end-warning.enabled", "cam-area.biomes-enabled",
            "cam-area.structures-enabled", "cam-area.worlds-enabled");

    /**
     * What it writes in such a file: the radius and the lists that their
     * switch had off out of the box, off now by their value.
     */
    private static final Map<String, List<String>> FOURTH_TIDY_UP_VALUES = Map.of(
            "cam-safety.nearby-radius", List.of("16.0", "0.0"),
            "body-alarm.player-radius", List.of("10.0", "0.0"),
            "cam-area.forbidden-structures-box", List.of("[monument, swamp_hut, pillager_outpost]", "[]"),
            "cam-area.forbidden-structures-components",
            List.of("[mansion, fortress, ancient_city, trial_chambers, bastion_remnant, end_city]", "[]"),
            "cam-area.forbidden-worlds", List.of("[lobby]", "[]"));

    @Test
    void fileFromBeforeTheFourthTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();

        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.text(BEFORE_FOURTH_TIDY_UP), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        // The fifth to the seventh tidying up run on it as well.
        assertEquals(FIFTH_TIDY_UP_ADDED, result.added());
        List<String> removed = new ArrayList<>(FOURTH_TIDY_UP_REMOVED);
        removed.addAll(FIFTH_TIDY_UP_REMOVED);
        removed.addAll(SIXTH_TIDY_UP_REMOVED);
        removed.addAll(SEVENTH_TIDY_UP_REMOVED);
        removed.addAll(EIGHTH_TIDY_UP_REMOVED);
        removed.addAll(NINTH_TIDY_UP_REMOVED_PERCENT);
        removed.addAll(TENTH_TIDY_UP_REMOVED);
        assertEquals(removed, result.removed());
        assertEquals(withInOrder(renamedSinceFifth(), BEFORE_FOURTH_TIDY_UP), result.renamed());
        assertEquals(valuesSinceFourth(), result.values());
        // Every default of before is still in the file: an update changes no value.
        YamlConfiguration expected = BuiltIn.withOldMenuSlots(BuiltIn.yaml(BuiltIn.oldDefaults(result.added())));
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // Done once: the next start finds nothing to do.
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void wallOfABlockToWalkThroughIsNoBorder() {
        ConfigUpdater.Result result = fourthTidyUp("  border-block: barrier", "  border-block: air");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        // A wall of air held nobody back: as border-mode: false, which it is now said as.
        assertEquals("push-back", actual.getString("camera-mode.border-mode"));
        assertEquals("false", actual.getString("camera-mode.max-distance-mode"));
        assertEquals("start", actual.getString("cam-area.level"));
        assertEquals("barrier", actual.getString("camera-mode.border-block"));
        assertEquals(List.of("air", "barrier"), result.values().get("camera-mode.border-block"));
    }

    @Test
    void wallOfABlockToWalkThroughUnderPushBackOnlyGetsTheBarrier() {
        YamlConfiguration actual = afterFourthTidyUp("  border-block: barrier", "  border-block: air",
                "  border-mode: barrier", "  border-mode: push-back");

        // push-back held without a wall: it still does, and the distance and the areas hold with it.
        assertEquals("push-back", actual.getString("camera-mode.border-mode"));
        assertEquals("fixed", actual.getString("camera-mode.max-distance-mode"));
        assertEquals("always", actual.getString("cam-area.level"));
        assertEquals("barrier", actual.getString("camera-mode.border-block"));
    }

    @Test
    void wallOfASolidBlockStays() {
        YamlConfiguration actual = afterFourthTidyUp("  border-block: barrier", "  border-block: glass");

        assertEquals("glass", actual.getString("camera-mode.border-block"));
        assertEquals("barrier", actual.getString("camera-mode.border-mode"));
        assertEquals("fixed", actual.getString("camera-mode.max-distance-mode"));
    }

    @Test
    void camSafetySwitchedOffIsNoWaitAndNoLock() {
        YamlConfiguration actual = afterFourthTidyUp(
                "cam-safety:\n  enabled: true", "cam-safety:\n  enabled: false",
                "  nearby-players: false", "  nearby-players: true");

        assertEquals(0, actual.getInt("cam-safety.delay", -1));
        assertEquals(0.0, actual.getDouble("cam-safety.nearby-radius", -1.0));
        assertFalse(actual.contains("cam-safety.enabled"));
        assertFalse(actual.contains("cam-safety.nearby-players"));
    }

    @Test
    void lockByNearnessSwitchedOnKeepsItsRadius() {
        YamlConfiguration actual = afterFourthTidyUp("  nearby-players: false", "  nearby-players: true",
                "  nearby-radius: 16.0", "  nearby-radius: 24.0");

        assertEquals(5, actual.getInt("cam-safety.delay"));
        assertEquals(24.0, actual.getDouble("cam-safety.nearby-radius"));
    }

    @Test
    void lockByNearnessSwitchedOnWithoutARadiusGetsTheOldDefault() {
        YamlConfiguration actual = afterFourthTidyUp("  nearby-players: false", "  nearby-players: true",
                "  nearby-radius: 16.0\n", "");

        assertEquals(16.0, actual.getDouble("cam-safety.nearby-radius"));
    }

    @Test
    void alarmAboutPlayersSwitchedOnKeepsItsRadius() {
        YamlConfiguration actual = afterFourthTidyUp("Vanish)\n  players: false", "Vanish)\n  players: true");

        assertEquals(10.0, actual.getDouble("body-alarm.player-radius"));
        assertFalse(actual.contains("body-alarm.players"));
    }

    @Test
    void particlesAndTheWarningSwitchedOffAreNoneOfThem() {
        ConfigUpdater.Result result = fourthTidyUp(
                "camera-particles:\n  # Partikel an (true) oder aus (false)\n  enabled: true",
                "camera-particles:\n  # Partikel an (true) oder aus (false)\n  enabled: false",
                "end-warning:\n  enabled: true", "end-warning:\n  enabled: false");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        assertEquals(0.0, actual.getDouble("camera-particles.particles-per-tick", -1.0));
        assertEquals(List.of(), actual.getList("end-warning.seconds"));
        assertEquals(List.of("[30, 10]", "[]"), result.values().get("end-warning.seconds"));
        assertFalse(actual.contains("camera-particles.enabled"));
        assertFalse(actual.contains("end-warning.enabled"));
    }

    @Test
    void listsOfTheAreasSwitchedOnStayAndSwitchedOffAreEmpty() {
        YamlConfiguration actual = afterFourthTidyUp("  biomes-enabled: true", "  biomes-enabled: false",
                "  structures-enabled: false", "  structures-enabled: true",
                "  worlds-enabled: false", "  worlds-enabled: true");

        assertEquals(List.of(), actual.getStringList("cam-area.forbidden-biomes"));
        assertEquals(List.of("monument", "swamp_hut", "pillager_outpost"),
                actual.getStringList("cam-area.forbidden-structures-box"));
        assertEquals(List.of("mansion", "fortress", "ancient_city", "trial_chambers", "bastion_remnant", "end_city"),
                actual.getStringList("cam-area.forbidden-structures-components"));
        assertEquals(List.of("lobby"), actual.getStringList("cam-area.forbidden-worlds"));
    }

    @Test
    void listOfStructuresSwitchedOnThatTheFileLacksGetsTheOldExample() {
        ConfigUpdater.Result result = fourthTidyUp("  structures-enabled: false", "  structures-enabled: true",
                "  forbidden-structures-box:\n    - monument\n    - swamp_hut\n    - pillager_outpost\n", "",
                "  forbidden-worlds: [lobby]\n", "");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        assertEquals(List.of("monument", "swamp_hut", "pillager_outpost"),
                actual.getStringList("cam-area.forbidden-structures-box"));
        // Switched off, a list the file lacks is the empty one of the jar.
        assertEquals(List.of(), actual.getStringList("cam-area.forbidden-worlds"));
    }

    @Test
    void mobsAfterTheBodyFromNoDistanceAreNoneOfThem() {
        ConfigUpdater.Result result = fourthTidyUp("  mob-target: false", "  mob-target: custom",
                "  mob-target-radius: 16.0", "  mob-target-radius: 0");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        assertEquals("false", actual.getString("body.mob-target"));
        assertEquals(16.0, actual.getDouble("body.mob-target-radius"));
        assertEquals(List.of("custom", "false"), result.values().get("body.mob-target"));
    }

    @Test
    void everyCommandIsTheBlacklistWithNothingOnIt() {
        YamlConfiguration actual = afterFourthTidyUp("  mode: blacklist\n\n  # Befehle ohne /",
                "  mode: all\n\n  # Befehle ohne /");

        assertEquals("blacklist", actual.getString("cam-commands.mode"));
        assertEquals(List.of(), actual.getStringList("cam-commands.list"));
    }

    @Test
    void bedrockForEveryoneStaysAndIsRead() {
        YamlConfiguration actual = afterFourthTidyUp("  apply-to: bedrock", "  apply-to: all",
                "  chat-commands: true", "  chat-commands: false");

        assertEquals("all", actual.getString(BedrockSettings.SCOPE));
        // The commands behind the buttons in the chat are fixed now, whatever the file said.
        assertFalse(actual.contains("bedrock.chat-commands"));
    }

    /**
     * The config file from before the fourth tidying up with these lines
     * changed, each pair the line and what it becomes, after the update - by a
     * server on which air is the block that can be walked through.
     */
    private static ConfigUpdater.Result fourthTidyUp(String... replacements) {
        String before = BuiltIn.text(BEFORE_FOURTH_TIDY_UP);
        for (int i = 0; i < replacements.length; i += 2) {
            assertEquals(1, before.split(java.util.regex.Pattern.quote(replacements[i]), -1).length - 1,
                    "the test does not find its line once: " + replacements[i]);
            before = before.replace(replacements[i], replacements[i + 1]);
        }
        List<ConfigUpdater.Migration> migrations = ConfigMigrations.config("air"::equalsIgnoreCase);
        String text = BuiltIn.config();
        ConfigUpdater.Result result = ConfigUpdater.update(before, text, CamSettings.UNLISTED_KEYS, migrations);
        assertNull(result.failure());
        // Done once: the next start finds nothing to do.
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, migrations).changed());
        return result;
    }

    private static YamlConfiguration afterFourthTidyUp(String... replacements) {
        return BuiltIn.yaml(fourthTidyUp(replacements).text());
    }

    /**
     * The config file as the jar had it before the fifth tidying up, which
     * gave {@code fireguard.enabled} a name that says what it does, moved the
     * one switch of {@code player-settings} to the flight speed, made one
     * switch of the two hands of the leader and one each of the three for the
     * time of day, the weather and the night vision of {@code /cam resume}
     * and of the leader, gave the start line of the action
     * bar and the warning of {@code afk-end} in seconds, and fixed the
     * switches that only hid a button and the distance the body may be moved.
     */
    private static final String BEFORE_FIFTH_TIDY_UP = "config-before-fifth-tidy-up.yml";

    /** What the fifth tidying up takes out of a file as the jar had it, in this order. */
    private static final List<String> FIFTH_TIDY_UP_REMOVED = List.of("viewpoints.options.rename",
            "viewpoints.options.icon", "viewpoints.options.share", "body.move-threshold", "follow.mirror-main-hand",
            "follow.mirror-off-hand", "follow.guide-time", "follow.guide-weather", "follow.guide-night-vision",
            "resume-command.time", "resume-command.weather", "resume-command.night-vision", "action-bar.on-duration");

    /** What it moves to another name or place, with the value as it was. */
    private static final Map<String, String> FIFTH_TIDY_UP_RENAMED = Map.of(
            CamFireGuard.OLD_SWITCH, CamFireGuard.HIDE_BURNING,
            CamSettings.OLD_REMEMBER_FLIGHT_SPEED, CamSettings.REMEMBER_FLIGHT_SPEED);

    /**
     * What it writes in such a file under a new name, in this order: the two
     * times in seconds, and the one switch each in place of several - the
     * one of the look of the leader under the name of the tenth tidying up.
     * The warning of the AFK end in seconds comes with the section of the
     * ninth tidying up, which is written whole, see
     * {@link #NINTH_TIDY_UP_ADDED}; the texture of the camera head of the
     * tenth stands between them, where the file has it.
     */
    private static final List<String> FIFTH_TIDY_UP_ADDED = List.of("action-bar.on-seconds",
            AfkSettings.SECTION, HEAD_TEXTURE, ResumeSettings.LOOK, "follow.leader-look",
            "follow.mirror-hands", CAM_PLAYERS);

    /**
     * What the fifth, the seventh and the tenth tidying up rename in a file
     * from before all of them - which had no look of the guide yet.
     */
    private static Map<String, String> renamedSinceFifth() {
        Map<String, String> renamed = new LinkedHashMap<>(FIFTH_TIDY_UP_RENAMED);
        renamed.putAll(SEVENTH_TIDY_UP_RENAMED);
        renamed.putAll(TENTH_TIDY_UP_RENAMED);
        renamed.remove(TENTH_GUIDE_LOOK);
        return renamed;
    }

    /** What the third, the fifth, the seventh and the tenth tidying up rename in a file from before all of them. */
    private static Map<String, String> renamedSinceThird() {
        Map<String, String> renamed = renamedSinceFifth();
        renamed.put(CameraModeSettings.OLD_INVISIBLE, "appearance.invisible");
        return renamed;
    }

    @Test
    void fileFromBeforeTheFifthTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();

        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.text(BEFORE_FIFTH_TIDY_UP), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(FIFTH_TIDY_UP_ADDED, result.added());
        List<String> removed = new ArrayList<>(FIFTH_TIDY_UP_REMOVED);
        removed.addAll(SIXTH_TIDY_UP_REMOVED);
        removed.addAll(SEVENTH_TIDY_UP_REMOVED);
        removed.addAll(EIGHTH_TIDY_UP_REMOVED);
        removed.addAll(NINTH_TIDY_UP_REMOVED_PERCENT);
        removed.addAll(TENTH_TIDY_UP_REMOVED);
        assertEquals(removed, result.removed());
        assertEquals(withInOrder(renamedSinceFifth(), BEFORE_FIFTH_TIDY_UP), result.renamed());
        // The sixth and the seventh tidying up run on it as well.
        assertEquals(valuesSinceSixth(), result.values());
        // Every default of before is still in the file: 60 ticks are 3 seconds, and 80 percent of 300
        // seconds leave 60 before the end.
        YamlConfiguration expected = BuiltIn.withOldMenuSlots(BuiltIn.yaml(BuiltIn.oldDefaults(result.added())));
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        assertFalse(actual.contains("player-settings"));
        // Done once: the next start finds nothing to do.
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void fireguardSwitchedOffNeitherHidesTheBurningNorTheFire() {
        YamlConfiguration actual = afterFifthTidyUp("fireguard:\n  enabled: true", "fireguard:\n  enabled: false");

        assertFalse(actual.getBoolean(CamFireGuard.HIDE_BURNING, true));
        assertFalse(actual.getBoolean("fireguard.hide-fire", true));
        assertFalse(actual.contains(CamFireGuard.OLD_SWITCH));
    }

    @Test
    void fireguardOnKeepsTheFireHiddenAsItWasSet() {
        YamlConfiguration actual = afterFifthTidyUp("  hide-fire: true", "  hide-fire: false");

        assertTrue(actual.getBoolean(CamFireGuard.HIDE_BURNING, false));
        assertFalse(actual.getBoolean("fireguard.hide-fire", true));
    }

    @Test
    void flightSpeedNotRememberedStaysSoAtTheFlightSpeed() {
        YamlConfiguration actual = afterFifthTidyUp("  flight-speed: true", "  flight-speed: false");

        assertFalse(actual.getBoolean(CamSettings.REMEMBER_FLIGHT_SPEED, true));
        assertFalse(actual.contains("player-settings"));
    }

    @Test
    void storageOfThePlayerSettingsOfTheirOwnGoesWithTheirSection() {
        YamlConfiguration actual = afterFifthTidyUp("  flight-speed: true",
                "  flight-speed: false\n  storage: memory");

        assertFalse(actual.getBoolean(CamSettings.REMEMBER_FLIGHT_SPEED, true));
        // The one storage at the top keeps them on the disk, as everything else: nothing is lost by that.
        assertFalse(actual.contains("player-settings"));
        assertEquals("file", actual.getString(SettingValues.STORAGE));
    }

    @Test
    void oneHandOffIsBothHandsOff() {
        ConfigUpdater.Result result = fifthTidyUp("  mirror-off-hand: true", "  mirror-off-hand: false");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        assertFalse(actual.getBoolean("follow.mirror-hands", true));
        assertFalse(actual.contains("follow.mirror-main-hand"));
        assertFalse(actual.contains("follow.mirror-off-hand"));
    }

    @Test
    void guideNightVisionOffIsTheWholeLookOfTheGuideOff() {
        YamlConfiguration actual = afterFifthTidyUp("  guide-night-vision: true", "  guide-night-vision: false");

        assertFalse(actual.getBoolean("follow.leader-look", true));
        for (String old : FollowSettings.OLD_GUIDE_SWITCHES) {
            assertFalse(actual.contains("follow." + old), old);
        }
        // /cam resume keeps its own.
        assertTrue(actual.getBoolean(ResumeSettings.LOOK, false));
    }

    @Test
    void resumeWithoutTheWeatherBringsNothingOfTheLookBack() {
        YamlConfiguration actual = afterFifthTidyUp("  weather: true", "  weather: false");

        assertFalse(actual.getBoolean(ResumeSettings.LOOK, true));
        for (String old : ResumeSettings.OLD_LOOK_SWITCHES) {
            assertFalse(actual.contains(old), old);
        }
        assertTrue(actual.getBoolean("follow.leader-look", false));
    }

    @Test
    void startLineOfTheActionBarComesInSeconds() {
        YamlConfiguration actual = afterFifthTidyUp("  on-duration: 60", "  on-duration: 50");

        assertEquals(2.5, actual.getDouble(ActionBarSettings.ON_SECONDS));
        assertFalse(actual.contains(ActionBarSettings.OLD_ON_DURATION));
    }

    @Test
    void startLineThatIsNoNumberKeepsItsValueUnderTheNewName() {
        ConfigUpdater.Result result = fifthTidyUp("  on-duration: 60", "  on-duration: long");

        assertEquals("long", BuiltIn.yaml(result.text()).getString(ActionBarSettings.ON_SECONDS));
        assertEquals(ActionBarSettings.ON_SECONDS, result.renamed().get(ActionBarSettings.OLD_ON_DURATION));
    }

    @Test
    void warningOfAfkEndComesAsManySecondsBeforeTheEnd() {
        YamlConfiguration actual = afterFifthTidyUp("  seconds: 300\n", "  seconds: 12\n",
                "  warning-percent: 80", "  warning-percent: 50");

        assertEquals(6, actual.getInt(AfkSettings.WARNING));
        assertFalse(actual.contains(AfkSettings.OLD_WARNING_PERCENT));
        assertFalse(actual.contains(AfkSettings.OLD_END_SECTION));
    }

    @Test
    void warningOfAfkEndSwitchedOffStaysOff() {
        YamlConfiguration actual = afterFifthTidyUp("  warning-percent: 80", "  warning-percent: 0");

        assertEquals(0, actual.getInt(AfkSettings.WARNING, -1));
    }

    @Test
    void afkEndWithoutThePercentWarnsAsItDidAtEightyPercent() {
        YamlConfiguration actual = afterFifthTidyUp("  seconds: 300\n", "  seconds: 120\n",
                "  warning-percent: 80\n", "");

        assertEquals(24, actual.getInt(AfkSettings.WARNING));
    }

    @Test
    void switchesThatOnlyHidAButtonGoAndMoveStays() {
        YamlConfiguration actual = afterFifthTidyUp("    rename: true", "    rename: false",
                "    move: false", "    move: true", "  move-threshold: 0.05", "  move-threshold: 0.5");

        assertFalse(actual.contains("viewpoints.options.rename"));
        assertFalse(actual.contains("viewpoints.options.share"));
        assertFalse(actual.contains("body.move-threshold"));
        // Up a level since the seventh tidying up.
        assertTrue(actual.getBoolean(SpotSettings.MOVE));
        assertFalse(actual.contains("viewpoints.options"));
    }

    @Test
    void secondsOfTheWarningOfAfkEndFromThePercent() {
        assertEquals(60, AfkSettings.warningBefore(300, 80));
        assertEquals(6, AfkSettings.warningBefore(12, 50));
        assertEquals(7, AfkSettings.warningBefore(13, 50));
        assertEquals(1, AfkSettings.warningBefore(10, 99));
        // One percent of less than 100 seconds is no whole second: the warning comes a second after he stopped.
        assertEquals(29, AfkSettings.warningBefore(30, 1));
        assertEquals(0, AfkSettings.warningBefore(300, 0));
    }

    @Test
    void ticksAsSeconds() {
        assertEquals("3", ConfigMigrations.ticksToSeconds("60"));
        assertEquals("2.5", ConfigMigrations.ticksToSeconds("50"));
        assertEquals("0.35", ConfigMigrations.ticksToSeconds("7"));
        assertEquals("0", ConfigMigrations.ticksToSeconds("0"));
        assertNull(ConfigMigrations.ticksToSeconds("-20"));
        assertNull(ConfigMigrations.ticksToSeconds("long"));
    }

    /**
     * The config file from before the fifth tidying up with these lines
     * changed, each pair the line and what it becomes, after the update.
     */
    private static ConfigUpdater.Result fifthTidyUp(String... replacements) {
        return updated(BEFORE_FIFTH_TIDY_UP, replacements);
    }

    /**
     * An older config file with these lines changed, each pair the line and
     * what it becomes, after the update - which leaves nothing to do for the
     * next one.
     */
    private static ConfigUpdater.Result updated(String file, String... replacements) {
        String before = BuiltIn.text(file);
        for (int i = 0; i < replacements.length; i += 2) {
            assertEquals(1, before.split(java.util.regex.Pattern.quote(replacements[i]), -1).length - 1,
                    "the test does not find its line once: " + replacements[i]);
            before = before.replace(replacements[i], replacements[i + 1]);
        }
        String text = BuiltIn.config();
        ConfigUpdater.Result result = ConfigUpdater.update(before, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);
        assertNull(result.failure());
        // Done once: the next start finds nothing to do.
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
        return result;
    }

    private static YamlConfiguration afterFifthTidyUp(String... replacements) {
        return BuiltIn.yaml(fifthTidyUp(replacements).text());
    }

    /**
     * The config file as the jar had it before the sixth tidying up, which
     * said with a value of 0 or false what a switch {@code enabled} said,
     * folded the swing and the frost of the leader into his hands and his
     * effects, kept one storage for everything, fixed the notches of the
     * bossbars in the code, and left {@code /cam stop} to its right.
     */
    private static final String BEFORE_SIXTH_TIDY_UP = "config-before-sixth-tidy-up.yml";

    /** What the sixth tidying up takes out of a file as the jar had it, in this order. */
    private static final List<String> SIXTH_TIDY_UP_REMOVED = List.of("stop-command.enabled",
            "time-limit.bossbar-notches", "battery.bossbar-notches", "cooldown.bossbar-notches",
            ActionBarSettings.OLD_SWITCH, TimeLimitSettings.OLD_COOLDOWN_SWITCH, CamSettings.OLD_START_DELAY_SWITCH,
            StartCostSettings.OLD_SWITCH, "follow." + FollowSettings.OLD_SWING_SWITCH,
            "follow." + FollowSettings.OLD_FROST_SWITCH);

    /**
     * What it writes in such a file: the cooldown and the wait before the
     * start, which their switch had off out of the box, off now by 0 seconds.
     */
    private static final Map<String, List<String>> SIXTH_TIDY_UP_VALUES = Map.of(
            "cooldown.seconds", List.of("120", "0"),
            "start-delay.seconds", List.of("3", "0"));

    /**
     * What the sixth and the later tidyings up write in a file from before all
     * of them. The seventh wrote 0 seconds for the AFK end and the AFK time of
     * the statistics, which their switches had off; since the ninth they go,
     * and the section afk comes in their place, see
     * {@link #NINTH_TIDY_UP_REMOVED_OFF}.
     */
    private static Map<String, List<String>> valuesSinceSixth() {
        return withColours(SIXTH_TIDY_UP_VALUES);
    }

    /** What the fourth, the sixth and the seventh tidying up write in a file from before all of them. */
    private static Map<String, List<String>> valuesSinceFourth() {
        Map<String, List<String>> values = new LinkedHashMap<>(FOURTH_TIDY_UP_VALUES);
        values.putAll(valuesSinceSixth());
        return values;
    }

    @Test
    void fileFromBeforeTheSixthTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();

        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.text(BEFORE_SIXTH_TIDY_UP), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(sinceNinthAdded(), result.added());
        List<String> removed = new ArrayList<>(SIXTH_TIDY_UP_REMOVED);
        removed.addAll(SEVENTH_TIDY_UP_REMOVED);
        removed.addAll(EIGHTH_TIDY_UP_REMOVED);
        removed.addAll(NINTH_TIDY_UP_REMOVED_OFF);
        removed.addAll(TENTH_TIDY_UP_REMOVED);
        assertEquals(removed, result.removed());
        // The seventh, the ninth and the tenth tidying up run on it as well.
        Map<String, String> renamed = new LinkedHashMap<>(SEVENTH_TIDY_UP_RENAMED);
        renamed.put(AfkSettings.OLD_WARNING, AfkSettings.WARNING);
        renamed.putAll(TENTH_TIDY_UP_RENAMED);
        assertEquals(withInOrder(renamed, BEFORE_SIXTH_TIDY_UP), result.renamed());
        assertEquals(valuesSinceSixth(), result.values());
        // Every default of before is still in the file, and the version is the new one.
        YamlConfiguration expected = BuiltIn.withOldMenuSlots(BuiltIn.yaml(BuiltIn.oldDefaults(result.added())));
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        assertEquals(ConfigParts.IN_PARTS, actual.getInt(ConfigUpdater.VERSION_KEY));
        // Done once: the next start finds nothing to do.
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void actionBarSwitchedOffShowsNothingByItsValue() {
        YamlConfiguration actual = afterSixthTidyUp("action-bar:\n  enabled: true", "action-bar:\n  enabled: false");

        assertEquals("false", actual.getString("action-bar.display"));
        assertFalse(actual.contains(ActionBarSettings.OLD_SWITCH));
    }

    @Test
    void displayFalseOfBeforeIsTheLineAtTheStartAlone() {
        YamlConfiguration actual = afterSixthTidyUp("  display: distance", "  display: false");

        assertEquals(ActionBarSettings.START_ONLY, actual.getString("action-bar.display"));
    }

    @Test
    void displayFalseOfNowStaysFalse() {
        String text = BuiltIn.config();
        String own = text.replace("  display: distance", "  display: false");

        assertFalse(ConfigUpdater.update(own, text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG).changed());
    }

    @Test
    void cooldownSwitchedOnKeepsItsSeconds() {
        YamlConfiguration actual = afterSixthTidyUp("cooldown:\n  enabled: false", "cooldown:\n  enabled: true");

        assertEquals(120, actual.getInt("cooldown.seconds"));
        assertFalse(actual.contains(TimeLimitSettings.OLD_COOLDOWN_SWITCH));
    }

    @Test
    void cooldownWithoutItsSwitchInAnOlderFileWasOffAndIsNone() {
        YamlConfiguration actual = afterSixthTidyUp("cooldown:\n  enabled: false\n", "cooldown:\n",
                "  # Wie lange, in Sekunden\n  seconds: 120", "  # Wie lange, in Sekunden\n  seconds: 30");

        assertEquals(0, actual.getInt("cooldown.seconds"));
    }

    @Test
    void cooldownSwitchedOnUnderTimeLimitKeepsItsSeconds() {
        YamlConfiguration actual = afterTidyUp("  cooldowns-enabled: false", "  cooldowns-enabled: true",
                "  cooldown-seconds: 120", "  cooldown-seconds: 45");

        assertEquals(45, actual.getInt("cooldown.seconds"));
        assertFalse(actual.contains(TimeLimitSettings.OLDER_COOLDOWN_SWITCH));
        assertFalse(actual.contains("time-limit.cooldown-seconds"));
    }

    @Test
    void startDelaySwitchedOnWithoutItsSecondsWaitsThree() {
        YamlConfiguration actual = afterSixthTidyUp("start-delay:\n  enabled: false", "start-delay:\n  enabled: true",
                "  # Wie lange, in Sekunden (1 bis 60)\n  seconds: 3\n", "");

        assertEquals(3, actual.getInt("start-delay.seconds"));
        assertFalse(actual.contains(CamSettings.OLD_START_DELAY_SWITCH));
    }

    @Test
    void startDelaySwitchedOnKeepsItsSeconds() {
        YamlConfiguration actual = afterSixthTidyUp("start-delay:\n  enabled: false", "start-delay:\n  enabled: true",
                "  seconds: 3\n", "  seconds: 7\n");

        assertEquals(7, actual.getInt("start-delay.seconds"));
    }

    @Test
    void startCostSwitchedOffHasNothingToPay() {
        YamlConfiguration actual = afterSixthTidyUp("  xp: 0", "  xp: 5", "  money: 0.0", "  money: 10.0",
                "  items: {}", "  items:\n    ender_eye: 1");

        assertEquals(0, actual.getInt("start-cost.xp"));
        assertEquals(0.0, actual.getDouble("start-cost.money"));
        assertTrue(actual.getConfigurationSection("start-cost.items").getKeys(false).isEmpty());
        assertFalse(actual.contains(StartCostSettings.OLD_SWITCH));
    }

    @Test
    void startCostSwitchedOnKeepsWhatItCosts() {
        YamlConfiguration actual = afterSixthTidyUp("start-cost:\n  enabled: false", "start-cost:\n  enabled: true",
                "  xp: 0", "  xp: 5", "  items: {}", "  items:\n    ender_eye: 1");

        assertEquals(5, actual.getInt("start-cost.xp"));
        assertEquals(1, actual.getInt("start-cost.items.ender_eye"));
    }

    @Test
    void swingOffIsTheHandsOffAndFrostOffTheEffects() {
        YamlConfiguration actual = afterSixthTidyUp("  mirror-swing: true", "  mirror-swing: false",
                "  mirror-frost: true", "  mirror-frost: false");

        assertFalse(actual.getBoolean("follow.mirror-hands", true));
        assertFalse(actual.getBoolean("follow.mirror-effects", true));
        assertFalse(actual.contains("follow." + FollowSettings.OLD_SWING_SWITCH));
        assertFalse(actual.contains("follow." + FollowSettings.OLD_FROST_SWITCH));
    }

    @Test
    void handsOffStayOffWhateverTheSwingSaid() {
        YamlConfiguration actual = afterSixthTidyUp("  mirror-hands: true", "  mirror-hands: false");

        assertFalse(actual.getBoolean("follow.mirror-hands", true));
        assertTrue(actual.getBoolean("follow.mirror-effects", false));
    }

    @Test
    void storageOfASectionOnTheDiskKeepsEverythingThere() {
        YamlConfiguration actual = afterSixthTidyUp("\nstorage: file\n", "\nstorage: memory\n",
                "\nbattery:\n", "\nbattery:\n  storage: file\n");

        assertEquals("file", actual.getString(SettingValues.STORAGE));
        assertFalse(actual.contains("battery.storage"));
    }

    @Test
    void storageOfEverySectionInMemoryWithoutOneAtTheTopStaysInMemory() {
        YamlConfiguration actual = afterSixthTidyUp("\nstorage: file\n", "\n",
                "\nbattery:\n", "\nbattery:\n  storage: memory\n",
                "\ncooldown:\n", "\ncooldown:\n  storage: memory\n");

        assertEquals("memory", actual.getString(SettingValues.STORAGE));
        assertFalse(actual.contains("battery.storage"));
        assertFalse(actual.contains("cooldown.storage"));
    }

    @Test
    void stopSwitchedOffGoesAndTheWallInWaterAndTheLookOfTheNamesStay() {
        YamlConfiguration actual = afterSixthTidyUp("  border-block-water: blue_stained_glass",
                "  border-block-water: water", "stop-command:\n  enabled: true", "stop-command:\n  enabled: false",
                "    shadow: false\n    # Größe (1 = wie ein Namensschild, 0.1 bis 10)\n    scale: 1.0\n\n  # Flug",
                "    shadow: true\n    # Größe (1 = wie ein Namensschild, 0.1 bis 10)\n    scale: 2.0\n\n  # Flug");

        assertFalse(actual.contains("stop-command"));
        assertEquals("water", actual.getString("camera-mode.border-block-water"));
        assertTrue(actual.getBoolean("appearance.name.shadow"));
        assertEquals(2.0, actual.getDouble("appearance.name.scale"));
    }

    @Test
    void languageFileLosesTheNoteThatStopIsSwitchedOff() {
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        String before = text
                .replace("  console-name: ", "  stop-off: \"&c/cam stop is switched off.\"\n  console-name: ");

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(List.of("messages.stop-off"), result.removed());
        assertEquals(text, result.text());
    }

    /**
     * The config file from before the sixth tidying up with these lines
     * changed, each pair the line and what it becomes, after the update.
     */
    private static YamlConfiguration afterSixthTidyUp(String... replacements) {
        return BuiltIn.yaml(updated(BEFORE_SIXTH_TIDY_UP, replacements).text());
    }

    /** The same for the file from before the first tidying up. */
    private static YamlConfiguration afterTidyUp(String... replacements) {
        return BuiltIn.yaml(updated(BEFORE_TIDY_UP, replacements).text());
    }

    @Test
    void languageFileLosesTheNoteOfTheSignalLevels() {
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        String before = text.replace("  config-out-of-range: ",
                "  config-not-descending: \"&cThe values of {path} have to go down\"\n  config-out-of-range: ");

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(List.of("messages.config-not-descending"), result.removed());
        assertEquals(text, result.text());
    }

    /**
     * The config file as the jar had it before the seventh tidying up, which
     * said with a value of 0 what the switches of {@code afk-end} and of the
     * AFK time of {@code statistics} said, folded the item on the leader's
     * head into his effects, moved the one option of a spot up a level, fixed
     * what nobody had reason to change in the code and left {@code /cam ban}
     * to its right.
     */
    private static final String BEFORE_SEVENTH_TIDY_UP = "config-before-seventh-tidy-up.yml";

    /** What the seventh tidying up takes out of a file as the jar had it, in this order. */
    private static final List<String> SEVENTH_TIDY_UP_REMOVED = List.of("camera-mode.warning-cooldown",
            "follow.invite-all", "cam-ban.enabled", "follow." + FollowSettings.OLD_HEAD_SWITCH);

    /** What it moves to another place, with the value as it was. */
    private static final Map<String, String> SEVENTH_TIDY_UP_RENAMED = Map.of(SpotSettings.OLD_MOVE, SpotSettings.MOVE);

    @Test
    void fileFromBeforeTheSeventhTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();

        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.text(BEFORE_SEVENTH_TIDY_UP), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(sinceNinthAdded(), result.added());
        List<String> removed = new ArrayList<>(SEVENTH_TIDY_UP_REMOVED);
        removed.addAll(EIGHTH_TIDY_UP_REMOVED);
        removed.addAll(NINTH_TIDY_UP_REMOVED_OFF);
        removed.addAll(TENTH_TIDY_UP_REMOVED);
        assertEquals(removed, result.removed());
        Map<String, String> renamed = new LinkedHashMap<>(SEVENTH_TIDY_UP_RENAMED);
        renamed.put(AfkSettings.OLD_WARNING, AfkSettings.WARNING);
        renamed.putAll(TENTH_TIDY_UP_RENAMED);
        assertEquals(withInOrder(renamed, BEFORE_SEVENTH_TIDY_UP), result.renamed());
        assertEquals(COLOURS, result.values());
        // Every default of before is still in the file, and the version is the new one.
        YamlConfiguration expected = BuiltIn.withOldMenuSlots(BuiltIn.yaml(BuiltIn.oldDefaults(result.added())));
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        assertEquals(ConfigParts.IN_PARTS, actual.getInt(ConfigUpdater.VERSION_KEY));
        assertFalse(actual.contains("cam-ban"));
        assertFalse(actual.contains("viewpoints.options"));
        // Done once: the next start finds nothing to do.
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void afkEndSwitchedOnKeepsItsSeconds() {
        YamlConfiguration actual = afterSeventhTidyUp("afk-end:\n  enabled: false", "afk-end:\n  enabled: true",
                "  seconds: 300\n", "  seconds: 120\n");

        assertEquals(120, actual.getInt(AfkSettings.SECONDS));
        assertTrue(actual.getBoolean(AfkSettings.END));
        assertFalse(actual.contains(AfkSettings.OLD_END_SECTION));
    }

    @Test
    void afkEndSwitchedOnWithoutItsSecondsEndsAfterTheOldDefault() {
        YamlConfiguration actual = afterSeventhTidyUp("afk-end:\n  enabled: false", "afk-end:\n  enabled: true",
                "  # Nach wie vielen Sekunden ohne etwas zu tun (mindestens 10)\n  seconds: 300\n", "");

        assertEquals(AfkSettings.OLD_END_DEFAULT, actual.getInt(AfkSettings.SECONDS));
        assertTrue(actual.getBoolean(AfkSettings.END));
    }

    @Test
    void afkEndSwitchedOnWithNoSecondsEndsAfterTheLeast() {
        YamlConfiguration actual = afterSeventhTidyUp("afk-end:\n  enabled: false", "afk-end:\n  enabled: true",
                "  seconds: 300\n", "  seconds: 0\n");

        assertEquals(AfkSettings.MIN_SECONDS, actual.getInt(AfkSettings.SECONDS));
        assertTrue(actual.getBoolean(AfkSettings.END));
    }

    @Test
    void afkEndWithoutItsSwitchInAnOlderFileWasOffAndIsNone() {
        YamlConfiguration actual = afterSeventhTidyUp("afk-end:\n  enabled: false\n", "afk-end:\n",
                "  seconds: 300\n", "  seconds: 120\n");

        assertEquals(0, actual.getInt(AfkSettings.SECONDS, -1));
        assertFalse(actual.getBoolean(AfkSettings.END, true));
    }

    @Test
    void afkEndOfNowWithItsSecondsStaysAsItIs() {
        String text = BuiltIn.config();
        String line = "otherwise at least 10)\n  seconds: 0\n";
        assertEquals(1, text.split(java.util.regex.Pattern.quote(line), -1).length - 1,
                "the test no longer finds its line");
        String own = text.replace(line, "otherwise at least 10)\n  seconds: 120\n");

        assertFalse(ConfigUpdater.update(own, text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG).changed());
    }

    @Test
    void afkTimeOfTheStatisticsSwitchedOnKeepsItsSeconds() {
        YamlConfiguration actual = afterSeventhTidyUp("  skip-afk-time: false", "  skip-afk-time: true",
                "  afk-seconds: 60", "  afk-seconds: 45");

        assertEquals(45, actual.getInt(AfkSettings.SECONDS));
        assertFalse(actual.getBoolean(AfkSettings.END, true));
        assertFalse(actual.contains(AfkSettings.OLD_STATISTICS_SWITCH));
        assertFalse(actual.contains(AfkSettings.OLD_STATISTICS_SECONDS));
    }

    @Test
    void afkTimeOfTheStatisticsSwitchedOffCountsEverySecond() {
        YamlConfiguration actual = afterSeventhTidyUp("  afk-seconds: 60", "  afk-seconds: 45");

        assertEquals(0, actual.getInt(AfkSettings.SECONDS, -1));
    }

    @Test
    void headOffIsTheEffectsOff() {
        YamlConfiguration actual = afterSeventhTidyUp("  mirror-head: true", "  mirror-head: false");

        assertFalse(actual.getBoolean("follow.mirror-effects", true));
        assertFalse(actual.contains("follow." + FollowSettings.OLD_HEAD_SWITCH));
    }

    @Test
    void effectsOffStayOffWhateverTheHeadSaid() {
        YamlConfiguration actual = afterSeventhTidyUp("  mirror-effects: true", "  mirror-effects: false");

        assertFalse(actual.getBoolean("follow.mirror-effects", true));
        assertTrue(actual.getBoolean("follow.mirror-hands", false));
    }

    @Test
    void moveOfASpotGoesUpALevelWithItsValue() {
        YamlConfiguration actual = afterSeventhTidyUp("    move: false", "    move: true");

        assertTrue(actual.getBoolean(SpotSettings.MOVE));
        assertFalse(actual.contains("viewpoints.options"));
    }

    @Test
    void customDamageOfNothingIsNoDamage() {
        YamlConfiguration actual = afterSeventhTidyUp("  damage-mode: mirror", "  damage-mode: custom",
                "  custom-damage-hearts: 0.5", "  custom-damage-hearts: 0",
                "  damage-armor-mode: mirror", "  damage-armor-mode: custom",
                "  custom-armor-damage: 1", "  custom-armor-damage: 0");

        assertEquals("false", actual.getString("mirror-damage.damage-mode"));
        assertEquals(0.5, actual.getDouble(MirrorDamageSettings.HEARTS));
        assertEquals("false", actual.getString("mirror-damage.damage-armor-mode"));
        assertEquals(MirrorDamageSettings.MIN_CUSTOM_ARMOR_DAMAGE, actual.getInt(MirrorDamageSettings.ARMOR_DAMAGE));
    }

    @Test
    void customDamageOfNothingUnderAnotherWayOnlyGetsAValue() {
        YamlConfiguration actual = afterSeventhTidyUp("  custom-damage-hearts: 0.5", "  custom-damage-hearts: 0",
                "  custom-armor-damage: 1", "  custom-armor-damage: 3");

        assertEquals("mirror", actual.getString("mirror-damage.damage-mode"));
        assertEquals(0.5, actual.getDouble(MirrorDamageSettings.HEARTS));
        assertEquals(3, actual.getInt(MirrorDamageSettings.ARMOR_DAMAGE));
    }

    @Test
    void customDamageOfNothingInAFileOfNowStaysForTheReaderToReport() {
        String text = BuiltIn.config();
        String own = text.replace("  custom-damage-hearts: 0.5", "  custom-damage-hearts: 0");

        assertFalse(ConfigUpdater.update(own, text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG).changed());
    }

    @Test
    void banSwitchedOffGoesWithItsSectionAndTheWaitAtTheBordersWhateverItWas() {
        YamlConfiguration actual = afterSeventhTidyUp("  enabled: true\n\n# /cam trail", "  enabled: false\n\n# /cam trail",
                "  warning-cooldown: 3", "  warning-cooldown: 8",
                "  views-cooldown-minutes: 10", "  views-cooldown-minutes: 0",
                "  invite-all: true", "  invite-all: false");

        assertFalse(actual.contains("cam-ban"));
        assertFalse(actual.contains("camera-mode.warning-cooldown"));
        assertFalse(actual.contains("follow.invite-all"));
        // The wait before the same visitor counts again stays a setting, with what the file says.
        assertEquals(0, actual.getInt("viewpoints.views-cooldown-minutes", -1));
    }

    @Test
    void languageFileLosesTheNotesThatBanAndInvitingEverybodyAreSwitchedOff() {
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        String before = text
                .replace("  ban-reason: \"", "  ban-off: \"&c/cam ban is switched off.\"\n  ban-reason: \"")
                .replace("  tour-invite-all-none-cam-only: \"",
                        "  tour-invite-all-off: \"&cInviting everybody is switched off.\"\n"
                                + "  tour-invite-all-none-cam-only: \"");
        assertEquals(2, before.split("-off: ", -1).length - text.split("-off: ", -1).length,
                "the test no longer finds its lines");

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(List.of("messages.ban-off", "messages.tour-invite-all-off"), result.removed());
        assertEquals(text, result.text());
    }

    @Test
    void switchesOfMessagesThatAreGoneAreTakenOut() {
        String text = BuiltIn.text(BuiltIn.SWITCHES);
        // As a file taken over from an older language file has them.
        String before = text
                .replace("  menu-spot-name: true", "  menu-spot-name: true\n  menu-spot-name-public: true\n  stop-off: true")
                .replace("  ban-unknown-player: true", "  ban-off: true\n  ban-unknown-player: true")
                .replace("  tour-invite-all-none-cam-only: true",
                        "  tour-invite-all-none-cam-only: true\n  tour-invite-all-off: true");
        assertEquals(4, before.split("\n", -1).length - text.split("\n", -1).length,
                "the test no longer finds its lines");

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, Set.of(), ConfigMigrations.SWITCHES);

        assertNull(result.failure());
        assertEquals(List.of("message-settings.menu-spot-name-public", "message-settings.stop-off",
                "message-settings.ban-off", "message-settings.tour-invite-all-off"), result.removed());
        assertEquals(text, result.text());
    }

    /** The config file from before the seventh tidying up with these lines changed, after the update. */
    private static YamlConfiguration afterSeventhTidyUp(String... replacements) {
        return BuiltIn.yaml(updated(BEFORE_SEVENTH_TIDY_UP, replacements).text());
    }

    /**
     * The config file as the jar had it before the eighth tidying up, in
     * which the buttons of {@code /cam list} had a switch of their own beside
     * the right {@code camplugin.teleport}, and {@code menu.access},
     * {@code menu.admin-access}, {@code cam-list.access} and
     * {@code statistics.view-others} a value {@code false} each, for what the
     * switches of the things themselves and the rights say as well.
     */
    private static final String BEFORE_EIGHTH_TIDY_UP = "config-before-eighth-tidy-up.yml";

    /** What the eighth tidying up takes out of a file as the jar had it. */
    private static final List<String> EIGHTH_TIDY_UP_REMOVED = List.of("cam-list.teleport");

    @Test
    void fileFromBeforeTheEighthTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();

        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.text(BEFORE_EIGHTH_TIDY_UP), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(sinceTenthAdded(), result.added());
        List<String> removed = new ArrayList<>(EIGHTH_TIDY_UP_REMOVED);
        removed.addAll(NINTH_TIDY_UP_REMOVED);
        removed.addAll(TENTH_TIDY_UP_REMOVED);
        assertEquals(removed, result.removed());
        Map<String, String> renamed = new LinkedHashMap<>(NINTH_TIDY_UP_RENAMED);
        renamed.putAll(TENTH_TIDY_UP_RENAMED);
        assertEquals(withInOrder(renamed, BEFORE_EIGHTH_TIDY_UP), result.renamed());
        assertEquals(COLOURS, result.values());
        YamlConfiguration expected = BuiltIn.withOldMenuSlots(BuiltIn.yaml(BuiltIn.oldDefaults(result.added())));
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void buttonsOfTheListSwitchedOffGoAsWell() {
        ConfigUpdater.Result result = updated(BEFORE_EIGHTH_TIDY_UP, "  teleport: true", "  teleport: false");

        List<String> removed = new ArrayList<>(EIGHTH_TIDY_UP_REMOVED);
        removed.addAll(NINTH_TIDY_UP_REMOVED);
        removed.addAll(TENTH_TIDY_UP_REMOVED);
        assertEquals(removed, result.removed());
        assertFalse(BuiltIn.yaml(result.text()).contains("cam-list.teleport"));
    }

    @Test
    void menuOffIsTheCommandsWithEachOfItsThingsSwitchedOff() {
        ConfigUpdater.Result result = updated(BEFORE_EIGHTH_TIDY_UP, "  access: menu", "  access: false");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        // /cam menu stays off, and so does every one of the things it had
        // switched off, as a command and in the menu.
        assertEquals("command", actual.getString(SettingValues.MENU_ACCESS));
        Map<String, List<String>> values = new LinkedHashMap<>();
        for (String feature : SettingValues.MENU_FEATURES) {
            assertFalse(actual.getBoolean(feature, true), feature);
            values.put(feature, List.of("true", "false"));
        }
        values.put(SettingValues.MENU_ACCESS, List.of("false", "command"));
        // And the admins, whom menu sent to a menu that did not open, get at theirs as commands.
        values.put(MenuSettings.ADMIN_ACCESS, List.of("menu", "command"));
        assertEquals(withColours(values), result.values());
        assertEquals("command", actual.getString(MenuSettings.ADMIN_ACCESS));
    }

    @Test
    void menuOffAndTheAdminPageOffAreTheCommandsForTheAdmins() {
        YamlConfiguration actual = afterEighthTidyUp("  access: menu", "  access: false",
                "  admin-access: menu", "  admin-access: false");

        assertEquals("command", actual.getString(MenuSettings.ADMIN_ACCESS));
    }

    @Test
    void menuOffLeavesTheAdminsTheirCommandsAsTheyHadThem() {
        YamlConfiguration actual = afterEighthTidyUp("  access: menu", "  access: false",
                "  admin-access: menu", "  admin-access: both");

        assertEquals("both", actual.getString(MenuSettings.ADMIN_ACCESS));
    }

    @Test
    void menuOffKeepsWhatWasSwitchedOffAlready() {
        YamlConfiguration actual = afterEighthTidyUp("  access: menu", "  access: false",
                "  player-choice: true", "  player-choice: false");

        assertFalse(actual.getBoolean("night-vision.player-choice", true));
        assertFalse(actual.getBoolean("photo-mode.enabled", true));
    }

    @Test
    void adminPageOffIsTheMenuForWhoHasTheRights() {
        YamlConfiguration actual = afterEighthTidyUp("  admin-access: menu", "  admin-access: false");

        assertEquals("menu", actual.getString(MenuSettings.ADMIN_ACCESS));
        assertEquals("menu", actual.getString(SettingValues.MENU_ACCESS));
        for (String feature : SettingValues.MENU_FEATURES) {
            assertTrue(actual.getBoolean(feature, false), feature);
        }
    }

    @Test
    void listAndStatisticsOfOthersForNobodyAreForWhoHasTheirRight() {
        ConfigUpdater.Result result = updated(BEFORE_EIGHTH_TIDY_UP, "  access: admin", "  access: false",
                "  view-others: admin", "  view-others: false");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        assertEquals("admin", actual.getString(CamSettings.CAM_LIST_ACCESS));
        assertEquals("admin", actual.getString(StatsSettings.VIEW_OTHERS));
        assertEquals(withColours(Map.of(CamSettings.CAM_LIST_ACCESS, List.of("false", "admin"),
                StatsSettings.VIEW_OTHERS, List.of("false", "admin"))), result.values());
    }

    @Test
    void valuesOfNowStayAsTheyAre() {
        ConfigUpdater.Result result = updated(BEFORE_EIGHTH_TIDY_UP, "  access: menu", "  access: both",
                "  admin-access: menu", "  admin-access: command", "  access: admin", "  access: all",
                "  view-others: admin", "  view-others: all");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        // Only what came with the colour of the outline changes.
        assertEquals(COLOURS, result.values());
        assertEquals("both", actual.getString(SettingValues.MENU_ACCESS));
        assertEquals("command", actual.getString(MenuSettings.ADMIN_ACCESS));
        assertEquals("all", actual.getString(CamSettings.CAM_LIST_ACCESS));
        assertEquals("all", actual.getString(StatsSettings.VIEW_OTHERS));
    }

    /**
     * The config file as the jar had it before the ninth tidying up, with two
     * times for AFK players: {@code afk-end.seconds}, after which camera mode
     * ended, and {@code statistics.afk-seconds}, after which time stopped
     * counting. Both are one now, {@code afk.seconds}, and {@code afk.end}
     * says whether camera mode ends then.
     */
    private static final String BEFORE_NINTH_TIDY_UP = "config-before-ninth-tidy-up.yml";

    /** What the ninth tidying up takes out of a file as the jar had it: the time of the statistics, 0 as the end's. */
    private static final List<String> NINTH_TIDY_UP_REMOVED = List.of(AfkSettings.OLD_STATISTICS_SECONDS);

    /** What it moves into the new section, with the value as it was. */
    private static final Map<String, String> NINTH_TIDY_UP_RENAMED = Map.of(
            AfkSettings.OLD_END_SECONDS, AfkSettings.SECONDS,
            AfkSettings.OLD_WARNING, AfkSettings.WARNING);

    /**
     * What it writes in a file from before the seventh tidying up, whose
     * switches had both times off: the section, whole, with 0 seconds.
     */
    private static final List<String> NINTH_TIDY_UP_ADDED = List.of(AfkSettings.SECTION);

    /**
     * What the ninth and the tenth tidying up and the colour of the outline
     * write in such a file, in the order of the file.
     */
    private static List<String> sinceNinthAdded() {
        List<String> added = new ArrayList<>(NINTH_TIDY_UP_ADDED);
        added.addAll(sinceTenthAdded());
        return added;
    }

    /** What it takes out of such a file: both times, which their switches had off, and the switches. */
    private static final List<String> NINTH_TIDY_UP_REMOVED_OFF = List.of(AfkSettings.OLD_END_SECONDS,
            AfkSettings.OLD_STATISTICS_SECONDS, AfkSettings.OLD_END_SWITCH, AfkSettings.OLD_STATISTICS_SWITCH);

    /** The same in a file from before the fifth tidying up, which had the warning in percent. */
    private static final List<String> NINTH_TIDY_UP_REMOVED_PERCENT = List.of(AfkSettings.OLD_END_SECONDS,
            AfkSettings.OLD_STATISTICS_SECONDS, AfkSettings.OLD_END_SWITCH, AfkSettings.OLD_WARNING_PERCENT,
            AfkSettings.OLD_STATISTICS_SWITCH);

    @Test
    void fileFromBeforeTheNinthTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();

        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.text(BEFORE_NINTH_TIDY_UP), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(sinceTenthAdded(), result.added());
        List<String> removed = new ArrayList<>(NINTH_TIDY_UP_REMOVED);
        removed.addAll(TENTH_TIDY_UP_REMOVED);
        assertEquals(removed, result.removed());
        Map<String, String> renamed = new LinkedHashMap<>(NINTH_TIDY_UP_RENAMED);
        renamed.putAll(TENTH_TIDY_UP_RENAMED);
        assertEquals(withInOrder(renamed, BEFORE_NINTH_TIDY_UP), result.renamed());
        assertEquals(COLOURS, result.values());
        YamlConfiguration expected = BuiltIn.withOldMenuSlots(BuiltIn.yaml(BuiltIn.oldDefaults(result.added())));
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // The section comes with its comments; the comments elsewhere that named the old keys stay as they were.
        String section = text.substring(text.indexOf("\nafk:\n"), text.indexOf("  warning-seconds: 60\n"));
        assertTrue(result.text().contains(section), "the section is not there with its comments");
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void endOfAfkPlayersIsTheTimeAndEndsCamMode() {
        YamlConfiguration actual = BuiltIn.yaml(updated(BEFORE_NINTH_TIDY_UP,
                "  afk-seconds: 0", "  afk-seconds: 45",
                "sonst mindestens 10)\n  seconds: 0\n", "sonst mindestens 10)\n  seconds: 300\n",
                "  warning-seconds: 60\n\n# Wartezeit", "  warning-seconds: 30\n\n# Wartezeit").text());

        assertEquals(300, actual.getInt(AfkSettings.SECONDS));
        assertTrue(actual.getBoolean(AfkSettings.END));
        assertEquals(30, actual.getInt(AfkSettings.WARNING));
        assertFalse(actual.contains(AfkSettings.OLD_END_SECTION));
        assertFalse(actual.contains(AfkSettings.OLD_STATISTICS_SECONDS));
    }

    @Test
    void afkTimeOfTheStatisticsAloneStaysWithoutAnEnd() {
        ConfigUpdater.Result result = updated(BEFORE_NINTH_TIDY_UP, "  afk-seconds: 0", "  afk-seconds: 45");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        assertEquals(45, actual.getInt(AfkSettings.SECONDS));
        assertFalse(actual.getBoolean(AfkSettings.END, true));
        assertEquals(60, actual.getInt(AfkSettings.WARNING));
        assertEquals(AfkSettings.SECONDS, result.renamed().get(AfkSettings.OLD_STATISTICS_SECONDS));
        assertTrue(result.removed().contains(AfkSettings.OLD_END_SECONDS), result.removed().toString());
        assertFalse(actual.contains(AfkSettings.OLD_END_SECTION));
    }

    @Test
    void fileWithTheNewSectionLosesTheOldKeysOnly() {
        String text = BuiltIn.config();
        String own = text.replace("otherwise at least 10)\n  seconds: 0\n", "otherwise at least 10)\n  seconds: 120\n")
                .replace("afk:\n", "afk-end:\n  seconds: 300\nafk:\n");

        ConfigUpdater.Result result = ConfigUpdater.update(own, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        assertNull(result.failure());
        assertEquals(List.of(AfkSettings.OLD_END_SECONDS), result.removed());
        assertEquals(120, actual.getInt(AfkSettings.SECONDS));
        assertFalse(actual.contains(AfkSettings.OLD_END_SECTION));
    }

    /**
     * The config file as the jar had it before the tenth tidying up, which
     * took out what the server had no reason to decide for everybody - what
     * photo mode hides, which each player picks now, and the ores of the cave
     * biomes alone -, gave the names in {@code follow} that still spoke of the
     * tour the names of now, and made the texture of the camera head a
     * setting: what every server has until its first start with this one.
     */
    private static final String BEFORE_TENTH_TIDY_UP = "config-before-tenth-tidy-up.yml";

    /** What the tenth tidying up writes in a file as the jar had it: the texture of the camera head. */
    private static final List<String> TENTH_TIDY_UP_ADDED = List.of(HEAD_TEXTURE);

    /**
     * What the tenth tidying up and the web map write in such a file, in the
     * order of the file - the colour of the outline comes with the section
     * appearance, see {@link #OUTLINE_COLOR}.
     */
    private static List<String> sinceTenthAdded() {
        List<String> added = new ArrayList<>(TENTH_TIDY_UP_ADDED);
        added.add(CAM_PLAYERS);
        return added;
    }

    /** What it takes out: what photo mode hides, and the ores of the cave biomes alone. */
    private static final List<String> TENTH_TIDY_UP_REMOVED = Stream.concat(PhotoSettings.OLD_KEYS.stream(),
            OreSettings.OLD_KEYS.stream()).toList();

    /** The look of the guide under its old name, which a file from before the sixth tidying up does not have. */
    private static final String TENTH_GUIDE_LOOK = "follow.guide-look";

    /** The names in {@code follow} that still spoke of the tour, under those of now, with their values. */
    private static final Map<String, String> TENTH_TIDY_UP_RENAMED = Map.of(
            "follow.max-guests", "follow.max-followers", "follow.guide-view", "follow.leader-view",
            "follow.guide-name", "follow.leader-name", TENTH_GUIDE_LOOK, "follow.leader-look");

    @Test
    void fileFromBeforeTheTenthTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();

        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.text(BEFORE_TENTH_TIDY_UP), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(sinceTenthAdded(), result.added());
        assertEquals(TENTH_TIDY_UP_REMOVED, result.removed());
        assertEquals(withInOrder(TENTH_TIDY_UP_RENAMED, BEFORE_TENTH_TIDY_UP), result.renamed());
        assertEquals(COLOURS, result.values());
        // Every default of before is still in the file: an update changes no value.
        YamlConfiguration expected = BuiltIn.withOldMenuSlots(BuiltIn.yaml(BuiltIn.oldDefaults(result.added())));
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void namesOfTheTourTakeTheirValuesAlong() {
        YamlConfiguration actual = BuiltIn.yaml(updated(BEFORE_TENTH_TIDY_UP, "  max-guests: 5", "  max-guests: 3",
                "  guide-view: true", "  guide-view: false", "  guide-name: replace", "  guide-name: above",
                "  guide-look: true", "  guide-look: false").text());

        assertEquals(3, actual.getInt("follow.max-followers"));
        assertFalse(actual.getBoolean("follow.leader-view", true));
        assertEquals("above", actual.getString("follow.leader-name"));
        assertFalse(actual.getBoolean("follow.leader-look", true));
        for (String old : TENTH_TIDY_UP_RENAMED.keySet()) {
            assertFalse(actual.contains(old), old);
        }
    }

    @Test
    void oresOfTheCaveBiomesAloneAndPhotoSwitchesOffGoWithoutATrace() {
        ConfigUpdater.Result result = updated(BEFORE_TENTH_TIDY_UP, "  where: caves", "  where: biomes",
                "  hide-players: true", "  hide-players: false", "  hide-mobs: true", "  hide-mobs: false");
        YamlConfiguration actual = BuiltIn.yaml(result.text());

        assertEquals(TENTH_TIDY_UP_REMOVED, result.removed());
        for (String old : TENTH_TIDY_UP_REMOVED) {
            assertFalse(actual.contains(old), old);
        }
        // The rest of both sections stays: the ores are hidden in the caves, which hold those of the cave biomes
        // as well, and photo mode is there, hiding what each player picks.
        assertTrue(actual.getBoolean("hide-ores.enabled", false));
        assertTrue(actual.getBoolean("photo-mode.enabled", false));
    }

    @Test
    void languageFileSaysTheTextsOfMemoryAnewOnlyAsTheyWereOutOfTheBox() {
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        String ownWeather = "  weather-set-memory: \"&aCam weather: {weather} (until I restart).\"";
        String before = text
                .replace("{mode} (until the server restarts).", "{mode} (until you log out).")
                .replace("{time} (only you see it, until the server restarts).",
                        "{time} (only you see it, until you log out).")
                .replace("  weather-set-memory: \"&aCam weather: {weather} (only you see it, until the server "
                        + "restarts).\"", ownWeather);
        assertEquals(2, before.split("until you log out", -1).length - 1, "the test no longer finds its lines");
        assertEquals(1, before.split(java.util.regex.Pattern.quote(ownWeather), -1).length - 1,
                "the test no longer finds its line");

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(Set.of("messages.nightvision-set-memory", "messages.time-set-memory"),
                result.values().keySet());
        assertEquals(before.replace("{mode} (until you log out).", "{mode} (until the server restarts).")
                .replace("{time} (only you see it, until you log out).",
                        "{time} (only you see it, until the server restarts)."), result.text());
        assertFalse(ConfigUpdater.update(result.text(), text, Set.of(), ConfigMigrations.LANGUAGE).changed());
    }

    @Test
    void languageFileSaysTheTextsOfPhotoModeAnewOnlyAsTheyWereOutOfTheBox() {
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        String started = "  photo-started: \"&aPhoto mode on: {hidden} hidden.\"";
        String lore = "  menu-photo-lore: \"&7Hides what is in the way\\n&7of a picture, for you alone.\"";
        String oldStarted = "  photo-started: \"&aPhoto mode on: players, bodies, mobs and items hidden.\"";
        String oldLore = "  menu-photo-lore: \"&7Hides players, bodies,\\n&7mobs and items.\"";
        String ownLore = "  menu-photo-lore: \"&7For a nice picture.\"";
        for (String line : List.of(started, lore)) {
            assertEquals(1, text.split(java.util.regex.Pattern.quote(line), -1).length - 1,
                    "the test does not find its line once: " + line);
        }

        ConfigUpdater.Result result = ConfigUpdater.update(text.replace(started, oldStarted).replace(lore, oldLore),
                text, Set.of(), ConfigMigrations.LANGUAGE);
        ConfigUpdater.Result own = ConfigUpdater.update(text.replace(started, oldStarted).replace(lore, ownLore),
                text, Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(Set.of("messages.photo-started", "messages.menu-photo-lore"), result.values().keySet());
        assertEquals(text, result.text());
        assertFalse(ConfigUpdater.update(result.text(), text, Set.of(), ConfigMigrations.LANGUAGE).changed());
        // A text of his own stays as it is.
        assertEquals(text.replace(lore, ownLore), own.text());
    }

    /** The config file from before the eighth tidying up with these lines changed, after the update. */
    private static YamlConfiguration afterEighthTidyUp(String... replacements) {
        return BuiltIn.yaml(updated(BEFORE_EIGHTH_TIDY_UP, replacements).text());
    }

    /**
     * The config file as the jar had it before the colour of the outline came,
     * with the colours of the bossbars in capitals and the outline for
     * Bedrock in white: what every server has until its first start with
     * this one.
     */
    private static final String BEFORE_OUTLINE_COLOR = "config-before-outline-color.yml";

    @Test
    void fileFromBeforeTheOutlineColorSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();

        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.text(BEFORE_OUTLINE_COLOR), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        // The colour of the outline comes with the section appearance, which the eleventh tidying up writes whole.
        assertEquals(List.of(CAM_PLAYERS), result.added());
        assertEquals(List.of(), result.removed());
        assertEquals(withInOrder(Map.of(), BEFORE_OUTLINE_COLOR), result.renamed());
        assertEquals("aqua", BuiltIn.yaml(result.text()).getString(OUTLINE_COLOR));
        assertEquals(COLOURS, result.values());
        // The older file as it was, comments and all - the updater changes none. Only the keys it writes anew
        // come as the jar has them, with the comments of now: cam-players, which it adds, and the colours of the
        // bossbars and the particle of the outline for Bedrock, whose values it renames in place.
        String older = BuiltIn.text(BEFORE_OUTLINE_COLOR);
        String expected = older;
        for (String renamed : COLOURS.keySet()) {
            expected = withBlock(expected, renamed, blockOf(text, renamed));
        }
        expected = withLinesAfter(expected, "web-map.link", blockOf(text, CAM_PLAYERS));
        // And since the menu and the sounds have files of their own: the table of contents, once, and the version.
        expected = withTableOfContents(expected, text).replace("config-version: 3", "config-version: 4");
        // And the eleventh tidying up: the comments that named the old places say it anew, and what it moves
        // stands at its new place as the jar has it there - with the values of before -, next
        // to the keys it stands next to in the jar. So does the key of the mobs, which the fifteenth moves.
        expected = EleventhTidyUp.reworded(expected, ConfigMigrations.IN_ORDER_COMMENTS);
        assertEquals(EleventhTidyUp.without(expected, FifteenthTidyUp.withOldPlace(EleventhTidyUp.oldPlaces())),
                EleventhTidyUp.without(result.text(), EleventhTidyUp.newPlaces()));
        for (String place : EleventhTidyUp.newPlaces()) {
            assertEquals(blockOf(BuiltIn.oldDefaults(), place), blockOf(result.text(), place), place);
        }
        assertEquals("action-bar", EleventhTidyUp.keyBefore(result.text(), CameraModeSettings.APPEARANCE));
        assertEquals("cam-safety.nearby-radius",
                EleventhTidyUp.keyBefore(result.text(), CamSafetySettings.START_WITH_EFFECTS));
        // No gap of two blank lines where the keys went.
        assertFalse(result.text().contains("\n\n\n"), "two blank lines in a row");
    }

    /**
     * The config file as the jar had it before the eleventh tidying up, which
     * gave what the others see of a camera player a section of its own,
     * {@code appearance}, put the effects he may start with into
     * {@code cam-safety} and brought the sections of the jar into the order
     * of the table of contents: what every server has until its first start
     * with this one. The menu and the sounds have files of their own since
     * config-version 4, which are those of the jar here.
     */
    private static final String BEFORE_ELEVENTH_TIDY_UP = "config-before-eleventh-tidy-up.yml";

    /** What the eleventh tidying up moves in such a file: every key under the same name, in its new section. */
    private static final Map<String, String> ELEVENTH_TIDY_UP_RENAMED = eleventhTidyUpRenamed();

    private static Map<String, String> eleventhTidyUpRenamed() {
        Map<String, String> renamed = new LinkedHashMap<>();
        for (String key : List.of("player-visibility", "invisible", "glowing-outline", "outline-color",
                "name-visible", "name-mode", "name.through-walls", "name.view-distance", "name.background",
                "name.shadow", "name.scale")) {
            renamed.put("camera-mode." + key, "appearance." + key);
        }
        renamed.put("camera-mode.start-with-effects", "cam-safety.start-with-effects");
        return renamed;
    }

    /**
     * The config file from before the eleventh tidying up with these lines
     * changed - each pair the line as it stands and what it becomes -, with
     * the files of its parts as the jar has them, as one, the way the updater
     * sees them.
     */
    private static String beforeEleventhTidyUp(String... replacements) {
        String main = BuiltIn.text(BEFORE_ELEVENTH_TIDY_UP);
        for (int i = 0; i < replacements.length; i += 2) {
            assertEquals(1, main.split(java.util.regex.Pattern.quote(replacements[i]), -1).length - 1,
                    "the test does not find its line once: " + replacements[i]);
            main = main.replace(replacements[i], replacements[i + 1]);
        }
        Map<String, String> files = BuiltIn.configFiles();
        files.put(BuiltIn.CONFIG, main);
        return ConfigParts.builtInWhole(files);
    }

    /** The same after the update, which leaves nothing to do for the next one. */
    private static ConfigUpdater.Result afterEleventhTidyUp(String... replacements) {
        String text = BuiltIn.config();
        ConfigUpdater.Result result = ConfigUpdater.update(beforeEleventhTidyUp(replacements), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);
        assertNull(result.failure());
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
        return result;
    }

    /** The line of the name over the camera in the section of the name, which body.name has with other words. */
    private static final String CAMERA_THROUGH_WALLS = "wo der Spieler ist)\n    through-walls: false";

    @Test
    void fileFromBeforeTheEleventhTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();
        String before = beforeEleventhTidyUp();

        ConfigUpdater.Result result = afterEleventhTidyUp();

        // Nothing added, nothing taken out, no value given a new name: only moved - with the key of the mobs,
        // which the fifteenth tidying up moves into the same section.
        assertEquals(List.of(), result.added());
        assertEquals(List.of(), result.removed());
        assertEquals(FifteenthTidyUp.with(ELEVENTH_TIDY_UP_RENAMED, before), result.renamed());
        assertEquals(Map.of(), result.values());
        // Every default of before is still in the file: an update changes no value.
        YamlConfiguration expected = BuiltIn.yaml(BuiltIn.oldDefaults());
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // The file as it was but for that: what moved stands where the jar has it, as it has it there, next to
        // the keys it stands next to in the jar, and the table of contents and the comments that named the old
        // places say it anew - also where the twelfth to the sixteenth tidying up changed them again, with the
        // players ahead of the admins and /cam list ahead of the other commands of the admins. The sections
        // themselves stay where the file has them: no update sorts a file anew.
        String reworded = SixteenthTidyUp.reworded(playersFirst(EleventhTidyUp.reworded(
                EleventhTidyUp.reworded(before, ConfigMigrations.IN_ORDER_COMMENTS), ConfigMigrations.TOGETHER_COMMENTS)));
        assertEquals(EleventhTidyUp.without(reworded, FifteenthTidyUp.withOldPlace(EleventhTidyUp.oldPlaces())),
                EleventhTidyUp.without(result.text(), EleventhTidyUp.newPlaces()));
        for (String place : EleventhTidyUp.newPlaces()) {
            assertEquals(blockOf(BuiltIn.oldDefaults(), place), blockOf(result.text(), place), place);
        }
        assertEquals("action-bar", EleventhTidyUp.keyBefore(result.text(), CameraModeSettings.APPEARANCE));
        assertEquals("cam-safety.nearby-radius",
                EleventhTidyUp.keyBefore(result.text(), CamSafetySettings.START_WITH_EFFECTS));
        assertEquals(tableOfContents(BuiltIn.configBeforeTranslation()), tableOfContents(result.text()));
        assertFalse(result.text().contains("\n\n\n"), "two blank lines in a row");
    }

    @Test
    void valuesOfTheOwnerMoveAlongToTheirNewPlaces() {
        YamlConfiguration actual = BuiltIn.yaml(afterEleventhTidyUp(
                "  player-visibility: true", "  player-visibility: cam",
                "  outline-color: aqua", "  outline-color: gold",
                "  name-mode: move", "  name-mode: ride",
                CAMERA_THROUGH_WALLS, CAMERA_THROUGH_WALLS.replace("false", "true"),
                "  start-with-effects: positive", "  start-with-effects: false").text());

        assertEquals("cam", actual.getString("appearance.player-visibility"));
        assertEquals("gold", actual.getString("appearance.outline-color"));
        assertEquals("ride", actual.getString("appearance.name-mode"));
        assertTrue(actual.getBoolean("appearance.name.through-walls"));
        assertEquals("false", actual.getString("cam-safety.start-with-effects"));
        // Nothing of it is left in camera-mode, whose own keys stay - and the name over the body keeps its own.
        for (String old : ELEVENTH_TIDY_UP_RENAMED.keySet()) {
            assertFalse(actual.contains(old), old);
        }
        assertFalse(actual.contains("camera-mode.name"));
        assertEquals(100.0, actual.getDouble("camera-mode.max-distance"));
        assertFalse(actual.getBoolean("body.name.through-walls", true));
    }

    @Test
    void colourOfTheNameOfBeforeGoesAlongWhereItIsNotTheDefault() {
        ConfigUpdater.Result red = afterEleventhTidyUp(CAMERA_THROUGH_WALLS,
                CAMERA_THROUGH_WALLS + "\n    color: red");
        ConfigUpdater.Result white = afterEleventhTidyUp(CAMERA_THROUGH_WALLS,
                CAMERA_THROUGH_WALLS + "\n    color: white");

        YamlConfiguration actual = BuiltIn.yaml(red.text());
        assertEquals("red", actual.getString("appearance.name.color"));
        assertEquals("appearance.name.color", red.renamed().get("camera-mode.name.color"));
        assertFalse(actual.contains("camera-mode.name"));
        // The default colour says nothing the text does not say: it goes, as it went in the second tidying up.
        assertEquals(List.of("camera-mode.name.color"), white.removed());
        assertFalse(BuiltIn.yaml(white.text()).contains("appearance.name.color"));
    }

    @Test
    void keyAlreadyAtItsNewPlaceLeavesTheOldOneOnlyToGo() {
        String text = BuiltIn.config();
        String own = withLinesAfter(text, "camera-mode.max-distance-mode", List.of("  invisible: false"));

        ConfigUpdater.Result result = ConfigUpdater.update(own, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(List.of("camera-mode.invisible"), result.removed());
        assertEquals(text, result.text());
    }

    @Test
    void commentsOfTheOldPlacesReadAsTheJarHadThemAndHasThemNow() {
        List<String> old = lines(BuiltIn.text(BEFORE_ELEVENTH_TIDY_UP));
        List<String> now = lines(BuiltIn.text(BuiltIn.CONFIG_BEFORE_TRANSLATION));
        for (Map.Entry<String, String> comment : ConfigMigrations.IN_ORDER_COMMENTS.entrySet()) {
            assertTrue(old.stream().anyMatch(line -> line.strip().equals(comment.getKey())), comment.getKey());
            assertTrue(now.stream().anyMatch(line -> line.strip().equals(comment.getValue())), comment.getValue());
            assertFalse(now.stream().anyMatch(line -> line.strip().equals(comment.getKey())), comment.getKey());
        }
        // The language file has had no comment between its texts since the twenty-first tidying up: a file of
        // before gets the words a file of then has.
        List<String> language = lines(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_FIRST_TIDY_UP));
        List<String> languageNow = lines(BuiltIn.text(BuiltIn.LANGUAGE));
        for (Map.Entry<String, String> comment : ConfigMigrations.IN_ORDER_LANGUAGE_COMMENTS.entrySet()) {
            assertTrue(language.stream().anyMatch(line -> line.strip().equals(comment.getValue())),
                    comment.getValue());
            assertFalse(languageNow.stream().anyMatch(line -> line.strip().equals(comment.getKey())),
                    comment.getKey());
        }
    }

    @Test
    void lineOfTheTableOfContentsThatTheOwnerChangedStays() {
        String own = "#   Aussehen ............ camera-particles, camera-head, fireguard - und die Namen";

        ConfigUpdater.Result result = afterEleventhTidyUp(
                "#   Aussehen ............ camera-particles, camera-head, fireguard\n", own + "\n");

        assertTrue(lines(result.text()).contains(own));
        assertFalse(lines(result.text()).contains("#   Aussehen ............ appearance, camera-particles, "
                + "camera-head, fireguard"));
    }

    @Test
    void languageFileSaysAnewWhereTheNameOverTheCameraIsSet() {
        // A language file of a server keeps its comments, the jar has had none between its texts since the
        // twenty-first tidying up: the file of then, as it came, with the comment of before.
        String jar = BuiltIn.text(BuiltIn.LANGUAGE);
        String text = withTheClickPutRight(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_FIRST_TIDY_UP));
        String before = text;
        for (Map.Entry<String, String> comment : ConfigMigrations.IN_ORDER_LANGUAGE_COMMENTS.entrySet()) {
            before = before.replace(comment.getValue(), comment.getKey());
        }
        assertFalse(before.equals(text), "the test no longer finds its lines");

        ConfigUpdater.Result result = ConfigUpdater.update(before, jar, Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(text, result.text());
        assertFalse(ConfigUpdater.update(result.text(), jar, Set.of(), ConfigMigrations.LANGUAGE).changed());
    }

    @Test
    void languageFileCountsTheReasonsOfAFailedUpdateRight() {
        String jar = BuiltIn.text(BuiltIn.LANGUAGE);
        String text = withTheClickPutRight(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_FIRST_TIDY_UP));
        String before = text;
        for (Map.Entry<String, String> comment : ConfigMigrations.FOUR_REASONS_COMMENT.entrySet()) {
            before = before.replace(comment.getValue(), comment.getKey());
        }
        assertFalse(before.equals(text), "the test no longer finds its line");

        ConfigUpdater.Result result = ConfigUpdater.update(before, jar, Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(text, result.text());
        assertFalse(ConfigUpdater.update(result.text(), jar, Set.of(), ConfigMigrations.LANGUAGE).changed());
    }

    /**
     * The texts of the language file that stood under the comment of another
     * text until the eighteenth tidying up, which had been sorted in over
     * them: those of menu-gone, menu-spots-restricted, trail-ago and
     * unbanned-everybody-now. Since then they stand under no comment.
     */
    private static final List<String> TEXTS_UNDER_ANOTHER_COMMENT = List.of("menu-form-placeholder",
            "menu-spots-lore", "tour-view-free", "unban-done");

    @Test
    void textsThatCameWithTheCommentOfAnotherStandUnderNoneInTheJar() {
        List<String> lines = lines(BuiltIn.text(BuiltIn.LANGUAGE));
        for (String text : TEXTS_UNDER_ANOTHER_COMMENT) {
            int at = lines.indexOf(lines.stream().filter(line -> line.startsWith("  " + text + ":")).findFirst()
                    .orElseThrow());
            assertFalse(lines.get(at - 1).startsWith("  #"), text + " stands under a comment again");
        }
    }

    @Test
    void languageFileLackingATextGetsItWithoutTheCommentOfAnother() {
        // Until the eighteenth tidying up each of these texts came with the comment of another, which the file
        // had already - with the comment of /cam trail, say, twice over.
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        String before = text;
        for (String key : TEXTS_UNDER_ANOTHER_COMMENT) {
            String line = lines(text).stream().filter(it -> it.startsWith("  " + key + ":")).findFirst()
                    .orElseThrow();
            before = before.replace(line + "\n", "");
        }

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(TEXTS_UNDER_ANOTHER_COMMENT.stream().map(key -> "messages." + key).sorted().toList(),
                result.added().stream().sorted().toList());
        assertEquals(text, result.text());
    }

    @Test
    void languageFileNamesTheLevelsOfTheSignalWhereItNamedTheirSetting() {
        // The comment stands only in a file of a server: the jar has had none between its texts since the
        // twenty-first tidying up.
        String jar = BuiltIn.text(BuiltIn.LANGUAGE);
        String text = withTheClickPutRight(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_FIRST_TIDY_UP));
        String now = indented(ConfigMigrations.SIGNAL_LEVELS_COMMENT);
        String then = indented(ConfigMigrations.SIGNAL_LEVELS_COMMENT_BEFORE);
        assertEquals(1, text.split(java.util.regex.Pattern.quote(now), -1).length - 1,
                "the test does not find the comment once");
        assertTrue(BuiltIn.text("lang-before-parts.yml").contains(then), "the jar never had the old comment");
        assertFalse(BuiltIn.config().contains("levels:"), "config.yml has signal.levels again");

        ConfigUpdater.Result result = ConfigUpdater.update(text.replace(now, then), jar, Set.of(),
                ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(text, result.text());
        assertFalse(ConfigUpdater.update(result.text(), jar, Set.of(), ConfigMigrations.LANGUAGE).changed());
    }

    @Test
    void commentOfTheLevelsOfTheSignalThatTheOwnerChangedStays() {
        String jar = BuiltIn.text(BuiltIn.LANGUAGE);
        String text = withTheClickPutRight(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_FIRST_TIDY_UP));
        List<String> own = new ArrayList<>(ConfigMigrations.SIGNAL_LEVELS_COMMENT_BEFORE);
        own.set(2, "# (the red cross). Mine.");
        String before = text.replace(indented(ConfigMigrations.SIGNAL_LEVELS_COMMENT), indented(own));
        assertFalse(before.equals(text), "the test no longer finds the comment");

        ConfigUpdater.Result result = ConfigUpdater.update(before, jar, Set.of(), ConfigMigrations.LANGUAGE);

        // None of the three lines gets new words while one of them is his own.
        assertNull(result.failure());
        assertFalse(result.changed());
    }

    @Test
    void languageFileNamesStatsPlayerAheadOfStatsResetOnlyAsItWasOutOfTheBox() {
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        String now = "  stats-usage: \"" + ConfigMigrations.STATS_USAGE.get(1) + "\"";
        String then = "  stats-usage: \"" + ConfigMigrations.STATS_USAGE.get(0) + "\"";
        String own = "  stats-usage: \"&eTry /cam stats.\"";
        assertTrue(lines(text).contains(now), "the test does not find its line");
        assertTrue(lines(BuiltIn.text("lang-before-parts.yml")).contains(then), "the jar never had the old text");
        // Everywhere else stats player stands ahead of stats reset already.
        String usage = BuiltIn.text("plugin.yml");
        assertTrue(usage.indexOf("stats [player <name>|reset [name]]") > 0, "the usage of /cam");
        assertTrue(BuiltIn.text(BuiltIn.MENU).contains("stats player, stats reset"), "menu.admin-access");
        assertTrue(BuiltIn.config().contains("/cam stats player <name> and /cam stats reset [name]"), "statistics");

        ConfigUpdater.Result result = ConfigUpdater.update(text.replace(now, then), text, Set.of(),
                ConfigMigrations.LANGUAGE);
        ConfigUpdater.Result kept = ConfigUpdater.update(text.replace(now, own), text, Set.of(),
                ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(Set.of("messages.stats-usage"), result.values().keySet());
        assertEquals(text, result.text());
        assertFalse(ConfigUpdater.update(result.text(), text, Set.of(), ConfigMigrations.LANGUAGE).changed());
        // A text of his own stays as it is.
        assertFalse(kept.changed());
    }

    /** Lines of a comment as they stand in the section messages of the language file, each ending the line. */
    private static String indented(List<String> comment) {
        StringBuilder text = new StringBuilder();
        for (String line : comment) {
            text.append("  ").append(line).append('\n');
        }
        return text.toString();
    }

    @Test
    void fileTheUpdateCouldNotChangeHasNoUnknownKeysWhereCameraModeHadThem() {
        YamlConfiguration file = BuiltIn.yaml(beforeEleventhTidyUp(CAMERA_THROUGH_WALLS,
                CAMERA_THROUGH_WALLS + "\n    color: red"));
        file.setDefaults(BuiltIn.yaml(BuiltIn.config()));
        ConfigReader reader = new ConfigReader(file);

        reader.warnUnknownKeys(CamSettings.UNLISTED_KEYS);

        assertEquals(List.of(), describe(reader.getWarnings()));
    }

    /**
     * The config file as the jar had it before the twelfth tidying up, which
     * put what belongs together next to each other - the time and the weather
     * of one's own next to the night vision, the portals next to
     * {@code cam-area}, the spawning of mobs next to {@code progress-guard},
     * the mode of the distance ahead of the distance - and gave the group of
     * {@code /cam stop} and {@code /cam ban} a name that says so. The menu and
     * the sounds are those of the jar here.
     */
    private static final String BEFORE_TWELFTH_TIDY_UP = "config-before-twelfth-tidy-up.yml";

    /** The config file from before the twelfth tidying up with the files of its parts as the jar has them, as one. */
    private static String beforeTwelfthTidyUp() {
        Map<String, String> files = BuiltIn.configFiles();
        files.put(BuiltIn.CONFIG, BuiltIn.text(BEFORE_TWELFTH_TIDY_UP));
        return ConfigParts.builtInWhole(files);
    }

    @Test
    void fileFromBeforeTheTwelfthTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();
        String before = beforeTwelfthTidyUp();

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        // No key changed its name or its value: nothing added or taken out, and only the key of the mobs moved,
        // which the fifteenth tidying up takes from camera-mode to appearance.
        assertEquals(List.of(), result.added());
        assertEquals(List.of(), result.removed());
        assertEquals(FifteenthTidyUp.RENAMED, result.renamed());
        assertEquals(Map.of(), result.values());
        YamlConfiguration expected = BuiltIn.yaml(BuiltIn.oldDefaults());
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // The file as it was, its sections in its own order - no update sorts a file anew -, but for the lines of
        // the table of contents that named the old places: those say the new ones, as the jar has them - in the
        // words of the thirteenth tidying up straight away, with the players ahead of the admins, in those of the
        // fifteenth, which also has the comment of appearance name the mobs it moves there, and in those of the
        // sixteenth, which names /cam list first of the commands of the admins.
        FifteenthTidyUp.assertMoved(SixteenthTidyUp.reworded(EleventhTidyUp.reworded(playersFirst(
                EleventhTidyUp.reworded(before, ConfigMigrations.TOGETHER_COMMENTS)),
                ConfigMigrations.EACH_IN_ITS_GROUP_COMMENTS)), result.text());
        assertEquals(tableOfContents(BuiltIn.configBeforeTranslation()), tableOfContents(result.text()));
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
    }

    @Test
    void linesOfTheTableOfContentsOfTheTwelfthTidyUpReadAsTheJarHadThemAndHasThemNow() {
        List<String> old = lines(BuiltIn.text(BEFORE_TWELFTH_TIDY_UP));
        List<String> now = lines(BuiltIn.text(BuiltIn.CONFIG_BEFORE_TRANSLATION));
        for (Map.Entry<String, String> comment : ConfigMigrations.TOGETHER_COMMENTS.entrySet()) {
            assertTrue(old.contains(comment.getKey()), comment.getKey());
            assertTrue(now.contains(comment.getValue()), comment.getValue());
            assertFalse(now.contains(comment.getKey()), comment.getKey());
        }
    }

    @Test
    void whatBelongsTogetherStandsTogetherInTheJar() {
        List<String> sections = new ArrayList<>(BuiltIn.yaml(BuiltIn.text(BuiltIn.CONFIG)).getKeys(false));
        // The time and the weather of one's own next to the night vision - since the sixteenth tidying up in the
        // order of the menu, the photo mode ahead of them.
        assertEquals(sections.indexOf("photo-mode") + 1, sections.indexOf("cam-time"));
        assertEquals(sections.indexOf("cam-time") + 1, sections.indexOf("cam-weather"));
        assertEquals(sections.indexOf("cam-weather") + 1, sections.indexOf("night-vision"));
        assertEquals(sections.indexOf("cam-area") + 1, sections.indexOf("portals"));
        assertEquals(sections.indexOf("progress-guard") + 1, sections.indexOf("mob-spawning"));
        List<String> cameraMode = new ArrayList<>(BuiltIn.yaml(BuiltIn.text(BuiltIn.CONFIG))
                .getConfigurationSection("camera-mode").getKeys(false));
        assertEquals(List.of("max-distance-mode", "max-distance"), cameraMode.subList(0, 2));
    }

    /**
     * The config file as the jar had it before the thirteenth tidying up,
     * which put the photo mode next to the time and the weather of one's own
     * and the group of the commands for players ahead of the one for the
     * admins. The menu and the sounds are those of the jar here.
     */
    private static final String BEFORE_THIRTEENTH_TIDY_UP = "config-before-thirteenth-tidy-up.yml";

    /** The config file from before the thirteenth tidying up, with a line in place of another, and its parts, as one. */
    private static String beforeThirteenthTidyUp(String... replacements) {
        String main = BuiltIn.text(BEFORE_THIRTEENTH_TIDY_UP);
        for (int i = 0; i < replacements.length; i += 2) {
            assertEquals(1, main.split(java.util.regex.Pattern.quote(replacements[i]), -1).length - 1,
                    "the test does not find its line once: " + replacements[i]);
            main = main.replace(replacements[i], replacements[i + 1]);
        }
        Map<String, String> files = BuiltIn.configFiles();
        files.put(BuiltIn.CONFIG, main);
        return ConfigParts.builtInWhole(files);
    }

    /** The same after the update, which leaves nothing to do for the next one. */
    private static ConfigUpdater.Result afterThirteenthTidyUp(String... replacements) {
        String text = BuiltIn.config();
        ConfigUpdater.Result result = ConfigUpdater.update(beforeThirteenthTidyUp(replacements), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);
        assertNull(result.failure());
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
        return result;
    }

    @Test
    void fileFromBeforeTheThirteenthTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();
        String before = beforeThirteenthTidyUp();

        ConfigUpdater.Result result = afterThirteenthTidyUp();

        // No key changed its name or its value: nothing added or taken out, and only the key of the mobs moved,
        // which the fifteenth tidying up takes from camera-mode to appearance.
        assertEquals(List.of(), result.added());
        assertEquals(List.of(), result.removed());
        assertEquals(FifteenthTidyUp.RENAMED, result.renamed());
        assertEquals(Map.of(), result.values());
        YamlConfiguration expected = BuiltIn.yaml(BuiltIn.oldDefaults());
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // The file as it was, its sections in its own order - no update sorts a file anew -, but for the lines of
        // the table of contents: they say the new places, and the players stand ahead of the admins, as in the jar -
        // and the protection, which the thirteenth tidying up left, has the teleports of the fourteenth, and the
        // look, the limits and the overview, which both left, say what the fifteenth moved, with the key of the
        // mobs in appearance, and /cam list stands first of the commands of the admins, as the sixteenth has it.
        // The two groups trade places first, as the thirteenth tidying up has them in the words the jar had then.
        FifteenthTidyUp.assertMoved(SixteenthTidyUp.reworded(EleventhTidyUp.reworded(EleventhTidyUp.reworded(
                EleventhTidyUp.reworded(playersFirst(before), ConfigMigrations.VIEW_TOGETHER_COMMENTS),
                ConfigMigrations.JUMPS_AND_TELEPORTS_COMMENTS), ConfigMigrations.EACH_IN_ITS_GROUP_COMMENTS)),
                result.text());
        assertEquals(tableOfContents(BuiltIn.configBeforeTranslation()), tableOfContents(result.text()));
        List<String> sections = new ArrayList<>(actual.getKeys(false));
        assertTrue(sections.indexOf("cam-list") < sections.indexOf("viewpoints"), "the file was sorted anew");
    }

    @Test
    void linesOfTheTableOfContentsOfTheThirteenthTidyUpReadAsTheJarHadThemAndHasThemNow() {
        List<String> old = lines(BuiltIn.text(BEFORE_THIRTEENTH_TIDY_UP));
        List<String> now = lines(BuiltIn.text(BuiltIn.CONFIG_BEFORE_TRANSLATION));
        for (Map.Entry<String, String> comment : ConfigMigrations.VIEW_TOGETHER_COMMENTS.entrySet()) {
            assertTrue(old.contains(comment.getKey()), comment.getKey());
            assertTrue(now.contains(comment.getValue()), comment.getValue());
            assertFalse(now.contains(comment.getKey()), comment.getKey());
        }
        // The two groups one below the other: as the jar had them, and the other way round as it has them now.
        List<String> before = ConfigMigrations.PLAYERS_FIRST_BEFORE.getFirst();
        assertEquals(before, old.subList(old.indexOf(before.getFirst()), old.indexOf(before.getFirst()) + 2));
        List<String> players = ConfigMigrations.PLAYERS_FIRST;
        assertEquals(players, now.subList(now.indexOf(players.getFirst()), now.indexOf(players.getFirst()) + 2));
        // The second pair is the first in the words of now, those of the fifteenth tidying up for the admins.
        assertEquals(List.of(ConfigMigrations.EACH_IN_ITS_GROUP_COMMENTS.get(before.getFirst()),
                ConfigMigrations.VIEW_TOGETHER_COMMENTS.get(before.get(1))), ConfigMigrations.PLAYERS_FIRST_BEFORE.get(1));
    }

    @Test
    void groupOfTheAdminsThatTheOwnerChangedStaysAheadOfThePlayers() {
        String admins = ConfigMigrations.PLAYERS_FIRST_BEFORE.getFirst().getFirst();
        String own = admins + " - und /cam stop";

        List<String> actual = lines(afterThirteenthTidyUp(admins + "\n", own + "\n").text());

        // Nothing trades places, but the group of the players says the new places all the same.
        int at = actual.indexOf(own);
        assertTrue(at >= 0, "the line of the owner went");
        assertEquals(ConfigMigrations.PLAYERS_FIRST.getFirst(), actual.get(at + 1));
        assertFalse(actual.contains(admins));
        assertFalse(actual.contains(ConfigMigrations.PLAYERS_FIRST.get(1)));
    }

    @Test
    void groupOfThePlayersThatTheOwnerChangedStaysAsItIs() {
        String players = ConfigMigrations.PLAYERS_FIRST_BEFORE.getFirst().get(1);
        String own = players + ", cam-time";

        List<String> actual = lines(afterThirteenthTidyUp(players + "\n", own + "\n").text());

        int at = actual.indexOf(own);
        assertTrue(at >= 1, "the line of the owner went");
        assertEquals(ConfigMigrations.PLAYERS_FIRST.get(1), actual.get(at - 1));
        assertFalse(actual.contains(ConfigMigrations.PLAYERS_FIRST.getFirst()));
    }

    /**
     * The config file as the jar had it before the fourteenth tidying up,
     * which put the teleports next to the portals, {@code /cam back} and
     * {@code /cam resume} next to the spots in a group that says so, and the
     * look of the leader next to his view. The menu and the sounds are those
     * of the jar here.
     */
    private static final String BEFORE_FOURTEENTH_TIDY_UP = "config-before-fourteenth-tidy-up.yml";

    /** The config file from before the fourteenth tidying up, with a line in place of another, and its parts, as one. */
    private static String beforeFourteenthTidyUp(String... replacements) {
        String main = BuiltIn.text(BEFORE_FOURTEENTH_TIDY_UP);
        for (int i = 0; i < replacements.length; i += 2) {
            assertEquals(1, main.split(java.util.regex.Pattern.quote(replacements[i]), -1).length - 1,
                    "the test does not find its line once: " + replacements[i]);
            main = main.replace(replacements[i], replacements[i + 1]);
        }
        Map<String, String> files = BuiltIn.configFiles();
        files.put(BuiltIn.CONFIG, main);
        return ConfigParts.builtInWhole(files);
    }

    /** The same after the update, which leaves nothing to do for the next one. */
    private static ConfigUpdater.Result afterFourteenthTidyUp(String... replacements) {
        String text = BuiltIn.config();
        ConfigUpdater.Result result = ConfigUpdater.update(beforeFourteenthTidyUp(replacements), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);
        assertNull(result.failure());
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
        return result;
    }

    @Test
    void fileFromBeforeTheFourteenthTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();
        String before = beforeFourteenthTidyUp();

        ConfigUpdater.Result result = afterFourteenthTidyUp();

        // No key changed its name or its value: nothing added or taken out, and only the key of the mobs moved,
        // which the fifteenth tidying up takes from camera-mode to appearance.
        assertEquals(List.of(), result.added());
        assertEquals(List.of(), result.removed());
        assertEquals(FifteenthTidyUp.RENAMED, result.renamed());
        assertEquals(Map.of(), result.values());
        YamlConfiguration expected = BuiltIn.yaml(BuiltIn.oldDefaults());
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // The file as it was, its sections and keys in its own order - no update sorts a file anew -, but for the
        // lines of the table of contents: they say the new places, as the jar has them - and for the fifteenth
        // tidying up, which moves the key of the mobs and says so in the comments, and the sixteenth, which names
        // /cam list first of the commands of the admins.
        FifteenthTidyUp.assertMoved(SixteenthTidyUp.reworded(EleventhTidyUp.reworded(EleventhTidyUp.reworded(before,
                ConfigMigrations.JUMPS_AND_TELEPORTS_COMMENTS), ConfigMigrations.EACH_IN_ITS_GROUP_COMMENTS)),
                result.text());
        assertEquals(tableOfContents(BuiltIn.configBeforeTranslation()), tableOfContents(result.text()));
        List<String> sections = new ArrayList<>(actual.getKeys(false));
        assertTrue(sections.indexOf("teleports") < sections.indexOf("flight-speed"), "the file was sorted anew");
        assertTrue(sections.indexOf("follow") < sections.indexOf("back-command"), "the file was sorted anew");
        List<String> follow = new ArrayList<>(actual.getConfigurationSection("follow").getKeys(false));
        assertEquals("leader-look", follow.getLast(), "the file was sorted anew");
    }

    @Test
    void linesOfTheTableOfContentsOfTheFourteenthTidyUpReadAsTheJarHadThemAndHasThemNow() {
        List<String> old = lines(BuiltIn.text(BEFORE_FOURTEENTH_TIDY_UP));
        List<String> now = lines(BuiltIn.text(BuiltIn.CONFIG_BEFORE_TRANSLATION));
        for (Map.Entry<String, String> comment : ConfigMigrations.JUMPS_AND_TELEPORTS_COMMENTS.entrySet()) {
            assertTrue(old.contains(comment.getKey()), comment.getKey());
            assertTrue(now.contains(comment.getValue()), comment.getValue());
            assertFalse(now.contains(comment.getKey()), comment.getKey());
        }
        // The players still stand ahead of the admins, in the words of now.
        List<String> players = ConfigMigrations.PLAYERS_FIRST;
        assertEquals(players, now.subList(now.indexOf(players.getFirst()), now.indexOf(players.getFirst()) + 2));
    }

    @Test
    void lineOfTheTableOfContentsOfTheFourteenthTidyUpThatTheOwnerChangedStays() {
        String safety = "#   Schutz .............. cam-area, portals, cam-commands, anti-scouting, hide-ores, "
                + "progress-guard, mob-spawning";
        String own = safety + " - und Teleports";

        List<String> actual = lines(afterFourteenthTidyUp(safety + "\n", own + "\n").text());

        assertTrue(actual.contains(own), "the line of the owner went");
        assertFalse(actual.contains(ConfigMigrations.JUMPS_AND_TELEPORTS_COMMENTS.get(safety)));
        // The other lines say the new places all the same.
        assertTrue(actual.contains(ConfigMigrations.PLAYERS_FIRST.getFirst()));
    }

    @Test
    void whatTakesTheCameraElsewhereStandsTogetherInTheJar() {
        YamlConfiguration jar = BuiltIn.yaml(BuiltIn.text(BuiltIn.CONFIG));
        List<String> sections = new ArrayList<>(jar.getKeys(false));
        assertEquals(sections.indexOf("portals") + 1, sections.indexOf("teleports"));
        assertEquals(sections.indexOf("teleports") + 1, sections.indexOf("cam-commands"));
        // Since the sixteenth tidying up in the order of the menu: /cam back and /cam resume ahead of the spots.
        assertEquals(List.of("back-command", "resume-command", "viewpoints", "follow"),
                sections.subList(sections.indexOf("back-command"), sections.indexOf("back-command") + 4));
        List<String> follow = new ArrayList<>(jar.getConfigurationSection("follow").getKeys(false));
        assertEquals(List.of("leader-view", "fine-hold", "leader-look", "lead-without-cam"),
                follow.subList(follow.indexOf("leader-view"), follow.indexOf("leader-view") + 4));
    }

    /**
     * The config file as the jar had it before the fifteenth tidying up,
     * which put each in its group: the fire next to the photo mode, whether
     * mobs look at a camera player into {@code appearance}, AFK ahead of the
     * statistics, the slowest and the fastest speed ahead of the one at the
     * start, and in {@code follow} the inviting ahead of the following. The
     * menu and the sounds are those of the jar here.
     */
    private static final String BEFORE_FIFTEENTH_TIDY_UP = "config-before-fifteenth-tidy-up.yml";

    /** The config file from before the fifteenth tidying up, with a line in place of another, and its parts, as one. */
    private static String beforeFifteenthTidyUp(String... replacements) {
        String main = BuiltIn.text(BEFORE_FIFTEENTH_TIDY_UP);
        for (int i = 0; i < replacements.length; i += 2) {
            assertEquals(1, main.split(java.util.regex.Pattern.quote(replacements[i]), -1).length - 1,
                    "the test does not find its line once: " + replacements[i]);
            main = main.replace(replacements[i], replacements[i + 1]);
        }
        Map<String, String> files = BuiltIn.configFiles();
        files.put(BuiltIn.CONFIG, main);
        return ConfigParts.builtInWhole(files);
    }

    /** The same after the update, which leaves nothing to do for the next one. */
    private static ConfigUpdater.Result afterFifteenthTidyUp(String... replacements) {
        String text = BuiltIn.config();
        ConfigUpdater.Result result = ConfigUpdater.update(beforeFifteenthTidyUp(replacements), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);
        assertNull(result.failure());
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
        return result;
    }

    /** The line of the key of the mobs in camera-mode, where the file from before has it. */
    private static final String OLD_MOBS_LOOK_LINE = "  mobs-look-at-player: false\n\n# Funksignal";

    @Test
    void fileFromBeforeTheFifteenthTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();
        String before = beforeFifteenthTidyUp();

        ConfigUpdater.Result result = afterFifteenthTidyUp();

        // Only the key of the mobs moved, with its value: nothing added or taken out, and no value renamed.
        assertEquals(List.of(), result.added());
        assertEquals(List.of(), result.removed());
        assertEquals(FifteenthTidyUp.RENAMED, result.renamed());
        assertEquals(Map.of(), result.values());
        YamlConfiguration expected = BuiltIn.yaml(BuiltIn.oldDefaults());
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // The file as it was, its sections and keys in its own order - no update sorts a file anew -, but for the
        // key of the mobs, which stands at the end of appearance as the jar has it, and the lines of the table of
        // contents and the comment of appearance: they say the new places, as the jar has them - in the words of
        // the sixteenth tidying up, which also names /cam list first of the commands of the admins.
        FifteenthTidyUp.assertMoved(SixteenthTidyUp.reworded(EleventhTidyUp.reworded(before,
                ConfigMigrations.EACH_IN_ITS_GROUP_COMMENTS)), result.text());
        assertEquals(tableOfContents(BuiltIn.configBeforeTranslation()), tableOfContents(result.text()));
        List<String> sections = new ArrayList<>(actual.getKeys(false));
        assertTrue(sections.indexOf("fireguard") > sections.indexOf("camera-head"), "the file was sorted anew");
        assertTrue(sections.indexOf("afk") < sections.indexOf("cam-area"), "the file was sorted anew");
        assertEquals("start", actual.getConfigurationSection("flight-speed").getKeys(false).iterator().next(),
                "the file was sorted anew");
        List<String> follow = new ArrayList<>(actual.getConfigurationSection("follow").getKeys(false));
        assertTrue(follow.indexOf("start-distance") < follow.indexOf("max-followers"), "the file was sorted anew");
    }

    @Test
    void linesOfTheTableOfContentsOfTheFifteenthTidyUpReadAsTheJarHadThemAndHasThemNow() {
        List<String> old = lines(BuiltIn.text(BEFORE_FIFTEENTH_TIDY_UP));
        List<String> now = lines(BuiltIn.text(BuiltIn.CONFIG_BEFORE_TRANSLATION));
        for (Map.Entry<String, String> comment : ConfigMigrations.EACH_IN_ITS_GROUP_COMMENTS.entrySet()) {
            assertTrue(old.contains(comment.getKey()), comment.getKey());
            assertTrue(now.contains(comment.getValue()), comment.getValue());
            assertFalse(now.contains(comment.getKey()), comment.getKey());
        }
        // The players still stand ahead of the admins, in the words of now.
        List<String> players = ConfigMigrations.PLAYERS_FIRST;
        assertEquals(players, now.subList(now.indexOf(players.getFirst()), now.indexOf(players.getFirst()) + 2));
    }

    @Test
    void lineOfTheTableOfContentsOfTheFifteenthTidyUpThatTheOwnerChangedStays() {
        String limits = "#   Limits .............. flight-limit, time-limit, battery, end-warning, afk";
        String own = limits + " - und cooldown";

        List<String> actual = lines(afterFifteenthTidyUp(limits + "\n", own + "\n").text());

        assertTrue(actual.contains(own), "the line of the owner went");
        assertFalse(actual.contains(ConfigMigrations.EACH_IN_ITS_GROUP_COMMENTS.get(limits)));
        // The other lines say the new places all the same.
        assertTrue(actual.contains(ConfigMigrations.PLAYERS_FIRST.get(1)));
    }

    @Test
    void valueOfTheMobsOfTheOwnerMovesAlongIntoAppearance() {
        ConfigUpdater.Result result = afterFifteenthTidyUp(OLD_MOBS_LOOK_LINE,
                OLD_MOBS_LOOK_LINE.replace("false", "true"));

        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertTrue(actual.getBoolean(CameraModeSettings.MOBS_LOOK, false));
        assertFalse(actual.contains(CameraModeSettings.OLD_MOBS_LOOK));
        assertEquals(FifteenthTidyUp.RENAMED, result.renamed());
        // The rest of camera-mode stays where it was.
        assertEquals("adventure", actual.getString("camera-mode.gamemode"));
    }

    @Test
    void keyOfTheMobsAlreadyInAppearanceLeavesTheOldOneOnlyToGo() {
        String text = BuiltIn.config();
        String own = withLinesAfter(text, "camera-mode.max-distance-mode", List.of("  mobs-look-at-player: true"));

        ConfigUpdater.Result result = ConfigUpdater.update(own, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        // The one in appearance is the newer: it stays as it is, and the old one only goes.
        assertNull(result.failure());
        assertEquals(List.of(CameraModeSettings.OLD_MOBS_LOOK), result.removed());
        assertEquals(text, result.text());
    }

    @Test
    void fileTheUpdateCouldNotChangeHasNoUnknownKeyWhereCameraModeHadTheMobs() {
        YamlConfiguration file = BuiltIn.yaml(beforeFifteenthTidyUp());
        file.setDefaults(BuiltIn.yaml(BuiltIn.config()));
        ConfigReader reader = new ConfigReader(file);

        reader.warnUnknownKeys(CamSettings.UNLISTED_KEYS);

        assertEquals(List.of(), describe(reader.getWarnings()));
        // And it is read there, as it was written.
        assertEquals(CameraModeSettings.OLD_MOBS_LOOK,
                reader.renamed(CameraModeSettings.MOBS_LOOK, CameraModeSettings.OLD_MOBS_LOOK));
    }

    @Test
    void eachStandsInItsGroupInTheJar() {
        YamlConfiguration jar = BuiltIn.yaml(BuiltIn.text(BuiltIn.CONFIG));
        List<String> sections = new ArrayList<>(jar.getKeys(false));
        // The fire with what a camera player sees for himself, ahead of the action bar - since the sixteenth
        // tidying up behind the night vision, which the menu has last of them.
        assertEquals(List.of("night-vision", "fireguard", "action-bar", "appearance"),
                sections.subList(sections.indexOf("night-vision"), sections.indexOf("night-vision") + 4));
        // The look ends with the mobs, after the name.
        List<String> appearance = new ArrayList<>(jar.getConfigurationSection("appearance").getKeys(false));
        assertEquals(List.of("name", "mobs-look-at-player"), appearance.subList(appearance.size() - 2,
                appearance.size()));
        assertFalse(jar.getConfigurationSection("camera-mode").contains("mobs-look-at-player"));
        // The limits are those of flight-limit, and AFK stands ahead of the statistics.
        assertEquals(List.of("flight-limit", "time-limit", "battery", "end-warning", "cam-area"),
                sections.subList(sections.indexOf("flight-limit"), sections.indexOf("flight-limit") + 5));
        assertEquals(List.of("cam-list", "afk", "statistics"),
                sections.subList(sections.indexOf("cam-list"), sections.indexOf("cam-list") + 3));
        // The slowest and the fastest speed ahead of the one at the start.
        assertEquals(List.of("min", "max", "start", "remember", "mouse-wheel", "step"),
                new ArrayList<>(jar.getConfigurationSection("flight-speed").getKeys(false)));
        // Inviting ahead of following.
        List<String> follow = new ArrayList<>(jar.getConfigurationSection("follow").getKeys(false));
        assertEquals(List.of("enabled", "radius", "max-followers", "invitation-seconds", "invite-cooldown-seconds",
                "start-distance", "out-of-reach-seconds", "leader-view"), follow.subList(0, 8));
    }

    /**
     * The config file as the jar had it before the sixteenth tidying up,
     * which put what the menu has in the order of its buttons: the photo mode,
     * the time, the weather and the night vision, and {@code /cam back} and
     * {@code /cam resume} ahead of the spots - and {@code /cam list} first of
     * the commands of the admins, over {@code cam-list} and in the line of
     * {@code menu.admin-access}. The sounds are those of the jar here, the
     * menu too but for that line, see {@link #OLD_ADMIN_ACCESS}.
     */
    private static final String BEFORE_SIXTEENTH_TIDY_UP = "config-before-sixteenth-tidy-up.yml";

    /** The line of {@code menu.admin-access} as the menu of the jar had it before the sixteenth tidying up. */
    private static final String OLD_ADMIN_ACCESS = "# Wie Admins an list, stats player, stats reset, stop, ban, unban, "
            + "banlist, trail und tp kommen - Werte wie bei access.";

    /**
     * The config file from before the sixteenth tidying up, with a line in place of another, and its parts as the
     * jar had them then, as one.
     */
    private static String beforeSixteenthTidyUp(String... replacements) {
        String main = BuiltIn.text(BEFORE_SIXTEENTH_TIDY_UP);
        for (int i = 0; i < replacements.length; i += 2) {
            assertEquals(1, main.split(java.util.regex.Pattern.quote(replacements[i]), -1).length - 1,
                    "the test does not find its line once: " + replacements[i]);
            main = main.replace(replacements[i], replacements[i + 1]);
        }
        Map<String, String> files = BuiltIn.configFiles();
        String menu = BuiltIn.text(BuiltIn.MENU_BEFORE_TRANSLATION);
        String now = ConfigMigrations.AS_IN_THE_MENU_COMMENTS.get(OLD_ADMIN_ACCESS);
        assertEquals(1, menu.split(java.util.regex.Pattern.quote("  " + now + "\n"), -1).length - 1,
                "the test does not find the line of menu.admin-access once");
        files.put(BuiltIn.MENU, menu.replace("  " + now + "\n", "  " + OLD_ADMIN_ACCESS + "\n"));
        files.put(BuiltIn.CONFIG, main);
        return ConfigParts.builtInWhole(files);
    }

    /** The same after the update, which leaves nothing to do for the next one. */
    private static ConfigUpdater.Result afterSixteenthTidyUp(String... replacements) {
        String text = BuiltIn.config();
        ConfigUpdater.Result result = ConfigUpdater.update(beforeSixteenthTidyUp(replacements), text,
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);
        assertNull(result.failure());
        assertFalse(ConfigUpdater.update(result.text(), text, CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG)
                .changed());
        return result;
    }

    @Test
    void fileFromBeforeTheSixteenthTidyUpSaysWhatTheNewOneSays() {
        String text = BuiltIn.config();
        String before = beforeSixteenthTidyUp();

        ConfigUpdater.Result result = afterSixteenthTidyUp();

        // No key changed its name, its place or its value: nothing added, taken out or moved.
        assertEquals(List.of(), result.added());
        assertEquals(List.of(), result.removed());
        assertEquals(Map.of(), result.renamed());
        assertEquals(Map.of(), result.values());
        YamlConfiguration expected = BuiltIn.yaml(BuiltIn.oldDefaults());
        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // The file as it was, its sections in its own order - no update sorts a file anew -, but for the lines of
        // the table of contents, the commands of the admins over cam-list and the line of menu.admin-access: they
        // name everything in the order the jar has now.
        assertEquals(SixteenthTidyUp.reworded(before), result.text());
        assertEquals(tableOfContents(BuiltIn.configBeforeTranslation()), tableOfContents(result.text()));
        List<String> sections = new ArrayList<>(actual.getKeys(false));
        assertTrue(sections.indexOf("night-vision") < sections.indexOf("cam-time"), "the file was sorted anew");
        assertTrue(sections.indexOf("viewpoints") < sections.indexOf("back-command"), "the file was sorted anew");
    }

    @Test
    void linesOfTheSixteenthTidyUpReadAsTheJarHadThemAndHasThemNow() {
        List<String> old = lines(beforeSixteenthTidyUp()).stream().map(String::strip).toList();
        List<String> now = lines(BuiltIn.configBeforeTranslation()).stream().map(String::strip).toList();
        for (Map.Entry<String, String> comment : ConfigMigrations.AS_IN_THE_MENU_COMMENTS.entrySet()) {
            assertTrue(old.contains(comment.getKey()), comment.getKey());
            assertTrue(now.contains(comment.getValue()), comment.getValue());
            assertFalse(now.contains(comment.getKey()), comment.getKey());
        }
        // The commands of the admins over cam-list, one below the other, in the order of then and of now.
        List<String> before = ConfigMigrations.ADMIN_COMMANDS_BEFORE;
        int at = old.indexOf(before.getFirst());
        assertEquals(before, old.subList(at, at + before.size()));
        List<String> commands = ConfigMigrations.ADMIN_COMMANDS;
        at = now.indexOf(commands.getFirst());
        assertEquals(commands, now.subList(at, at + commands.size()));
        assertEquals(new java.util.TreeSet<>(before), new java.util.TreeSet<>(commands));
        // The players still stand ahead of the admins, in the words of now.
        List<String> players = ConfigMigrations.PLAYERS_FIRST;
        assertEquals(players, now.subList(now.indexOf(players.getFirst()), now.indexOf(players.getFirst()) + 2));
    }

    @Test
    void lineOfTheTableOfContentsOfTheSixteenthTidyUpThatTheOwnerChangedStays() {
        String camera = "#   Kamera & Flug ....... camera-mode, signal, flight-speed, night-vision, cam-time, cam-weather, "
                + "photo-mode, fireguard, action-bar";
        String own = camera + " - und mehr";

        List<String> actual = lines(afterSixteenthTidyUp(camera + "\n", own + "\n").text());

        assertTrue(actual.contains(own), "the line of the owner went");
        assertFalse(actual.contains(ConfigMigrations.AS_IN_THE_MENU_COMMENTS.get(camera)));
        // The other lines say the new order all the same.
        assertTrue(actual.contains(ConfigMigrations.PLAYERS_FIRST.getFirst()));
        assertTrue(actual.contains(ConfigMigrations.ADMIN_COMMANDS.getFirst()));
    }

    @Test
    void commandsOfTheAdminsOneOfWhichTheOwnerChangedStayInTheirOrder() {
        String stop = ConfigMigrations.ADMIN_COMMANDS_BEFORE.getFirst();
        String own = stop + " - auch mit Grund";

        List<String> actual = lines(afterSixteenthTidyUp(stop + "\n", own + "\n").text());

        // None of the four trades its place: they stay as the owner has them, one below the other.
        List<String> expected = new ArrayList<>(ConfigMigrations.ADMIN_COMMANDS_BEFORE);
        expected.set(0, own);
        int at = actual.indexOf(own);
        assertTrue(at >= 0, "the line of the owner went");
        assertEquals(expected, actual.subList(at, at + expected.size()));
        // The table of contents says the new order all the same.
        assertTrue(actual.contains(ConfigMigrations.PLAYERS_FIRST.getFirst()));
    }

    @Test
    void whatTheMenuHasStandsInTheOrderOfItsButtonsInTheJar() {
        List<String> sections = new ArrayList<>(BuiltIn.yaml(BuiltIn.text(BuiltIn.CONFIG)).getKeys(false));
        YamlConfiguration menu = BuiltIn.yaml(BuiltIn.text(BuiltIn.MENU));
        List<String> buttons = new ArrayList<>(menu.getConfigurationSection("menu.buttons").getKeys(false));
        // What a camera player sees for himself, ahead of the fire, as the buttons of the menu have it.
        assertEquals(List.of("photo", "time", "weather", "nightvision"),
                buttons.subList(buttons.indexOf("photo"), buttons.indexOf("photo") + 4));
        assertEquals(List.of("photo-mode", "cam-time", "cam-weather", "night-vision", "fireguard"),
                sections.subList(sections.indexOf("photo-mode"), sections.indexOf("photo-mode") + 5));
        // The jumps and the following, ahead of the admins, as the buttons of the menu have them.
        assertEquals(List.of("back", "resume", "spots", "follow"),
                buttons.subList(buttons.indexOf("back"), buttons.indexOf("back") + 4));
        assertEquals(List.of("back-command", "resume-command", "viewpoints", "follow", "cam-list"),
                sections.subList(sections.indexOf("back-command"), sections.indexOf("back-command") + 5));
        // /cam list first of the commands of the admins, as on their page of the menu.
        assertEquals("list", menu.getConfigurationSection("menu.admin-buttons").getKeys(false).iterator().next());
        List<String> commands = lines(BuiltIn.text(BuiltIn.CONFIG)).stream()
                .filter(line -> line.matches("#   /cam (list|stop|ban|unban) .*")).map(line -> line.split(" +")[2])
                .toList();
        assertEquals(List.of("list", "stop", "ban", "unban"), commands);
        assertTrue(BuiltIn.text(BuiltIn.MENU).contains("  # How admins reach list, tp, stop, ban, unban, banlist, "
                + "stats player, stats reset and trail - "));
    }

    @Test
    void buttonsOfTheFirstPageStandInTheOrderOfTheirSlotsInTheJar() {
        YamlConfiguration menu = BuiltIn.yaml(BuiltIn.text(BuiltIn.MENU));
        List<String> buttons = new ArrayList<>(menu.getConfigurationSection("menu.buttons").getKeys(false));
        // Since the seventeenth tidying up from the left as menu.yml lists them, as the line of menu.access and
        // the sections of config.yml name them: start and end, which take the place in the middle, ahead of all,
        // the way to the admins behind all.
        assertEquals(List.of("start", "end"), buttons.subList(0, 2));
        assertEquals("admin", buttons.getLast());
        int slot = -1;
        for (String button : buttons.subList(2, buttons.size() - 1)) {
            int now = menu.getInt("menu.buttons." + button + ".slot");
            assertTrue(now > slot, button + " stands left of the one above it: " + now);
            slot = now;
        }
        assertEquals(List.of(9, 10, 11, 12), Stream.of("back", "resume", "spots", "follow")
                .map(button -> menu.getInt("menu.buttons." + button + ".slot")).toList());
        // The file and the code say the same.
        for (MenuButton button : MenuButton.values()) {
            assertEquals(button.defaultSlot(), menu.getInt("menu.buttons." + button.key() + ".slot"), button.key());
        }
    }

    @Test
    void soundsStandInTheOrderOfCameraModeInTheJar() {
        YamlConfiguration sounds = BuiltIn.yaml(BuiltIn.text(BuiltIn.SOUNDS));
        List<String> keys = new ArrayList<>(sounds.getConfigurationSection("sounds").getKeys(false));
        // The wait ahead of the start, the warning ahead of the end it warns of - and since the nineteenth tidying
        // up the ends last, after what is heard in flight: start, flight, end, as camera mode goes.
        assertEquals(List.of("start-delay", "start"), keys.subList(0, 2));
        assertEquals(List.of("end", "end-body", "end-warning", "end-forced"),
                keys.subList(keys.size() - 4, keys.size()));
    }

    @Test
    void whatASectionSaysStandsInTheOrderOfItsUseInTheJar() {
        YamlConfiguration jar = BuiltIn.yaml(BuiltIn.text(BuiltIn.CONFIG));
        // Since the nineteenth tidying up: in cam-trail the times of dynamic - the default, named first under
        // show-mode - ahead of the one of fixed, and what of the flights is kept last, as in cam-log.
        assertEquals(List.of("enabled", "show-mode", "show-min-blocks", "show-min-seconds", "show-max-blocks",
                "show-max-seconds", "show-seconds", "flights", "keep-days"),
                new ArrayList<>(jar.getConfigurationSection("cam-trail").getKeys(false)));
        assertEquals(List.of("enabled", "console", "keep-days"),
                new ArrayList<>(jar.getConfigurationSection("cam-log").getKeys(false)));
        // In viewpoints saving a spot ahead of jumping to one, as the commands over it have it - and as follow has
        // inviting ahead of following.
        List<String> viewpoints = new ArrayList<>(jar.getConfigurationSection("viewpoints").getKeys(false));
        assertEquals(List.of("enabled", "max-per-player", "set-in-cam-only", "move", "start-distance", "sharing"),
                viewpoints.subList(0, 6));
        // The charging of the battery in one piece, behind how much a start needs of it.
        assertEquals(List.of("capacity", "min-start", "recharge-per-second", "recharge-offline", "show-bossbar",
                "show-bossbar-charging", "bossbar-color"),
                new ArrayList<>(jar.getConfigurationSection("battery").getKeys(false)));
    }

    /**
     * config.yml, sounds.yml and lang/en.yml as the jar had them before the
     * nineteenth tidying up, which put the keys of {@code cam-trail},
     * {@code viewpoints} and {@code battery} in the order of their use, the
     * ends of camera mode last of the sounds, and the pieces of the long
     * comment over {@code menu-admin} - and the parts of two others that
     * spoke of the guestbook and of the weather - over the texts they speak
     * of. The menu and the switches are those of the jar here.
     */
    private static final String BEFORE_NINETEENTH_TIDY_UP = "config-before-nineteenth-tidy-up.yml";
    private static final String SOUNDS_BEFORE_NINETEENTH_TIDY_UP = "sounds-before-nineteenth-tidy-up.yml";
    private static final String LANGUAGE_BEFORE_NINETEENTH_TIDY_UP = "lang-before-nineteenth-tidy-up.yml";

    /**
     * lang/en.yml as the jar had it before the twenty-first tidying up, which
     * took every comment between its texts out, leaving a short head over the
     * first text of each group. What every server has until its first start
     * with this one. config.yml, menu.yml and sounds.yml of then see
     * {@link BuiltIn#CONFIG_BEFORE_TWENTY_FIRST_TIDY_UP}.
     */
    private static final String LANGUAGE_BEFORE_TWENTY_FIRST_TIDY_UP = "lang-before-twenty-first-tidy-up.yml";

    /**
     * lang/en.yml as the jar had it before the twenty-second tidying up,
     * which took the heads of the groups out from under messages: since then
     * comments stand only at the top of the file - over messages, with the
     * contents, the placeholders and the texts of their own kind, and over
     * each list of names, see {@link #TOP_OF_THE_LANGUAGE_FILE}. What every
     * server has until its first start with this one.
     */
    private static final String LANGUAGE_BEFORE_TWENTY_SECOND_TIDY_UP = "lang-before-twenty-second-tidy-up.yml";

    /** config.yml and its parts from before the nineteenth tidying up, as one. */
    private static String beforeNineteenthTidyUp() {
        Map<String, String> files = BuiltIn.configFiles();
        files.put(BuiltIn.CONFIG, BuiltIn.text(BEFORE_NINETEENTH_TIDY_UP));
        files.put(BuiltIn.SOUNDS, BuiltIn.text(SOUNDS_BEFORE_NINETEENTH_TIDY_UP));
        return ConfigParts.builtInWhole(files);
    }

    @Test
    void fileFromBeforeTheNineteenthTidyUpStaysAsItIs() {
        String before = beforeNineteenthTidyUp();

        ConfigUpdater.Result result = ConfigUpdater.update(before, BuiltIn.config(), CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        // No key changed its name, its place or its value, and no update sorts a file anew: nothing to do.
        assertNull(result.failure());
        assertFalse(result.changed());
        YamlConfiguration expected = BuiltIn.yaml(BuiltIn.oldDefaults());
        YamlConfiguration actual = BuiltIn.yaml(before);
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // It says what the jar says, in the order of then.
        assertEquals("flights", new ArrayList<>(actual.getConfigurationSection("cam-trail").getKeys(false)).get(1));
        assertEquals("start-distance",
                new ArrayList<>(actual.getConfigurationSection("viewpoints").getKeys(false)).get(1));
        assertEquals("end", new ArrayList<>(actual.getConfigurationSection("sounds").getKeys(false)).get(2));
    }

    /**
     * A text of the language file with a comment of its own right over it
     * from the nineteenth tidying up on, a word that comment names, and the
     * text over which the comment that named it stood until then - from up to
     * five hundred lines above it. The twenty-first took the comments between
     * the texts out, see {@link #HEADS_OF_THE_GROUPS}.
     */
    private record CommentOfItsOwn(String text, String word, String until) {
    }

    private static final List<CommentOfItsOwn> COMMENTS_OF_THEIR_OWN = List.of(
            new CommentOfItsOwn("menu-admin-ban", "menu-admin-ban-days", "menu-admin"),
            new CommentOfItsOwn("menu-admin-cam-lore", "menu-admin-cam-lore", "menu-admin"),
            new CommentOfItsOwn("menu-admin-stats", "menu-admin-stats", "menu-admin"),
            new CommentOfItsOwn("menu-choice-action", "menu-choice-option-current", "menu-admin"),
            new CommentOfItsOwn("menu-guestbook", "menu-guestbook-locked", "menu-admin"),
            new CommentOfItsOwn("menu-new-spot-count", "menu-new-spot-count", "menu-admin"),
            new CommentOfItsOwn("menu-nightvision", "menu-nightvision-reset", "menu-admin"),
            new CommentOfItsOwn("menu-only", "menu-only", "menu-admin"),
            new CommentOfItsOwn("menu-pick", "menu-pick-title", "menu-admin"),
            new CommentOfItsOwn("menu-sort", "menu-sort-option-current", "menu-admin"),
            new CommentOfItsOwn("menu-spot-created", "menu-spot-created", "menu-admin"),
            new CommentOfItsOwn("menu-spot-name", "menu-spot-name", "menu-admin"),
            new CommentOfItsOwn("menu-spot-public-lore", "menu-spot-public-lore", "menu-admin"),
            new CommentOfItsOwn("menu-spot-reach-lore", "menu-spot-reach-lore", "menu-admin"),
            new CommentOfItsOwn("menu-spot-views", "menu-spot-views-hint", "menu-admin"),
            new CommentOfItsOwn("menu-spots-offers", "menu-spots-offers", "menu-admin"),
            new CommentOfItsOwn("menu-spots-tab-private", "menu-spots-title-", "menu-admin"),
            new CommentOfItsOwn("menu-stats", "menu-stats", "menu-admin"),
            new CommentOfItsOwn("menu-time", "menu-time-ticks", "menu-admin"),
            new CommentOfItsOwn("menu-tour", "menu-tour-candidate-invited-lore", "menu-admin"),
            new CommentOfItsOwn("menu-weather", "menu-weather-reset", "menu-admin"),
            new CommentOfItsOwn("spot-guestbook-entry", "spot-guestbook-update", "spot-accepted"),
            new CommentOfItsOwn("weather-off", "weather-set-memory", "time-off"));

    /** The comment right over a text of the language file, its lines as one, empty for none. */
    private static String commentOver(List<String> lines, String text) {
        int at = lines.indexOf(lines.stream().filter(line -> line.startsWith("  " + text + ":")).findFirst()
                .orElseThrow(() -> new AssertionError("no text " + text)));
        List<String> comment = new ArrayList<>();
        while (lines.get(at - 1).startsWith("  #")) {
            comment.addFirst(lines.get(--at).substring(3).strip());
        }
        return String.join(" ", comment);
    }

    @Test
    void commentsOfTheLanguageFileStoodOverTheTextsTheySpeakOfFromTheNineteenthTidyUpOn() {
        // From the nineteenth tidying up on until the twenty-first, which took the comments between the texts out:
        // the file a server has that started with a jar of then.
        List<String> between = lines(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_FIRST_TIDY_UP));
        List<String> then = lines(BuiltIn.text(LANGUAGE_BEFORE_NINETEENTH_TIDY_UP));
        for (CommentOfItsOwn own : COMMENTS_OF_THEIR_OWN) {
            assertTrue(commentOver(then, own.until()).contains(own.word()), "the jar never had it there: " + own);
            assertTrue(commentOver(between, own.text()).contains(own.word()), own.toString());
            assertFalse(commentOver(between, own.until()).contains(own.word()), own.toString());
        }
    }

    @Test
    void languageFileFromBeforeTheNineteenthTidyUpStaysAsItIs() {
        String before = withTheClickPutRight(BuiltIn.text(LANGUAGE_BEFORE_NINETEENTH_TIDY_UP));

        ConfigUpdater.Result result = ConfigUpdater.update(before, BuiltIn.text(BuiltIn.LANGUAGE), Set.of(),
                ConfigMigrations.LANGUAGE);

        // No text changed: the comments of an owner's file stay where they stand, the long one over menu-admin too.
        assertNull(result.failure());
        assertFalse(result.changed());
        YamlConfiguration expected = BuiltIn.yaml(BuiltIn.text(BuiltIn.LANGUAGE));
        YamlConfiguration actual = BuiltIn.yaml(before);
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
    }

    /**
     * The texts of the updater in the language file, since the twentieth
     * tidying up in the order they come at the start: the folder of the
     * config, the sections that move into a file of their own and what can go
     * wrong with that, then file by file what the updater changed - and why
     * it could not, with its four reasons.
     */
    private static final List<String> TEXTS_OF_THE_UPDATER = List.of(
            "config-folder", "config-folder-left",
            "config-moved", "config-moved-unused", "config-created",
            "config-in-two-files", "config-move-failed", "config-take-out-failed",
            "config-renamed", "config-removed", "config-removed-single", "config-value-renamed",
            "config-updated", "config-updated-single",
            "config-update-failed", "config-update-encoding", "config-update-layout", "config-update-check",
            "config-update-write");

    /** The keys of a file at two spaces, as they stand: the texts of the language file and its names. */
    private static List<String> keysAtTwoSpaces(String text) {
        return lines(text).stream().filter(line -> line.matches("  [A-Za-z0-9_.-]+:.*"))
                .map(line -> line.substring(2, line.indexOf(':'))).toList();
    }

    @Test
    void textsOfTheUpdaterStandInTheOrderTheyComeInTheJar() {
        List<String> texts = keysAtTwoSpaces(BuiltIn.text(BuiltIn.LANGUAGE));
        int start = texts.indexOf(TEXTS_OF_THE_UPDATER.getFirst());
        assertEquals(TEXTS_OF_THE_UPDATER, texts.subList(start, start + TEXTS_OF_THE_UPDATER.size()));
        // In one piece, where the alphabet has the texts of the configuration end.
        assertEquals("config-unknown-value", texts.get(start - 1));
        assertEquals("console-name", texts.get(start + TEXTS_OF_THE_UPDATER.size()));
        // From the twenty-first tidying up until the twenty-second one head over the block, none between its
        // texts: it named the reasons of config-update-failed by their keys, not as "below". Since then the jar has
        // no comment over any of them, the contents over messages name the block.
        List<String> headed = lines(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_SECOND_TIDY_UP));
        String head = commentOver(headed, TEXTS_OF_THE_UPDATER.getFirst());
        assertTrue(head.contains("config-update-failed") && head.contains("config-update-encoding")
                && !head.contains("below"), head);
        for (String text : TEXTS_OF_THE_UPDATER.subList(1, TEXTS_OF_THE_UPDATER.size())) {
            assertEquals("", commentOver(headed, text), text);
        }
        List<String> lines = lines(BuiltIn.text(BuiltIn.LANGUAGE));
        for (String text : TEXTS_OF_THE_UPDATER) {
            assertEquals("", commentOver(lines, text), text);
        }
        assertTrue(lines.stream().anyMatch(line -> line.startsWith("#   config- ")
                && line.contains("from config-folder to config-update-write the updater")), "the contents");
        // Until then the jar had config-updated first and the folder last - an owner's file keeps that order, see
        // languageFileFromBeforeTheNineteenthTidyUpStaysAsItIs.
        List<String> then = keysAtTwoSpaces(BuiltIn.text(LANGUAGE_BEFORE_NINETEENTH_TIDY_UP));
        assertEquals("config-updated", then.get(then.indexOf("config-unknown-value") + 1));
        assertEquals("config-folder-left", then.get(then.indexOf("console-name") - 1));
    }

    @Test
    void languageFileLackingTheTextsOfTheUpdaterGetsThemBackAsTheJarHasThem() {
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        List<String> lines = lines(text);
        for (String key : TEXTS_OF_THE_UPDATER) {
            int at = lines.indexOf(lines.stream().filter(line -> line.startsWith("  " + key + ":")).findFirst()
                    .orElseThrow());
            lines.remove(at);
            while (lines.get(at - 1).startsWith("  #")) {
                lines.remove(--at);
            }
        }

        ConfigUpdater.Result result = ConfigUpdater.update(String.join("\n", lines), text, Set.of(),
                ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(TEXTS_OF_THE_UPDATER.stream().map(key -> "messages." + key).sorted().toList(),
                result.added().stream().sorted().toList());
        assertEquals(text, result.text());
    }

    @Test
    void theLongListsOfNamesStandInTheOrderOfTheAlphabetInTheJar() {
        YamlConfiguration language = BuiltIn.yaml(BuiltIn.text(BuiltIn.LANGUAGE));
        // What a new version of the game brings - since 26.3 the abandoned camps, since 26.4 the frostbite and its
        // freezing - goes in where the alphabet has it, not at the end. Underscores count before letters, as the
        // keys are compared: ender_dragon comes before enderman.
        for (String list : List.of("damage-names", "mob-names", "effect-names", "biome-names", "structure-names")) {
            List<String> names = new ArrayList<>(language.getConfigurationSection(list).getKeys(false));
            assertEquals(names.stream().sorted().toList(), names, list);
        }
    }

    @Test
    void namesOfDimensionsAndPortalsStandInTheOrderOfTheConfigInTheJar() {
        YamlConfiguration language = BuiltIn.yaml(BuiltIn.text(BuiltIn.LANGUAGE));
        YamlConfiguration config = BuiltIn.yaml(BuiltIn.text(BuiltIn.CONFIG));
        // Since the twentieth tidying up like map-names, which has the order of viewpoints.icons: overworld, nether,
        // end as in cam-area.dimensions, nether ahead of end as in portals. Among two or three names the alphabet
        // helps find none - the long lists of names stay in its order.
        assertEquals(new ArrayList<>(config.getConfigurationSection("cam-area.dimensions").getKeys(false)),
                new ArrayList<>(language.getConfigurationSection("dimension-names").getKeys(false)));
        assertEquals(List.of("nether", "end", "return-to"),
                new ArrayList<>(config.getConfigurationSection("portals").getKeys(false)));
        assertEquals(List.of("nether", "end"),
                new ArrayList<>(language.getConfigurationSection("portal-names").getKeys(false)));
        assertEquals(config.getStringList("viewpoints.icons"),
                new ArrayList<>(language.getConfigurationSection("map-names").getKeys(false)));
    }

    @Test
    void whatACommentListsStandsInTheOrderOfTheRestInTheJar() {
        String config = BuiltIn.text(BuiltIn.CONFIG);
        List<String> lines = lines(config);
        // Since the twentieth tidying up /cam spot list last of the commands over viewpoints, as in the usage of
        // /cam and in spot-usage: it shows them all, the spots of others too.
        List<String> spot = lines.stream().filter(line -> line.startsWith("#   /cam spot ")).toList();
        assertTrue(spot.getFirst().startsWith("#   /cam spot set | delete <name> "), spot.getFirst());
        assertTrue(spot.getLast().startsWith("#   /cam spot list "), spot.getLast());
        assertTrue(BuiltIn.yaml(BuiltIn.text(BuiltIn.LANGUAGE)).getString("messages.spot-usage")
                .endsWith(" or /cam spot list."));
        String usage = BuiltIn.yaml(BuiltIn.text("plugin.yml")).getString("commands.cam.usage");
        assertTrue(usage.indexOf("|spot list|") > usage.indexOf("|spot accept|"), usage);
        // The head of bedrock names what Bedrock cannot do in the order of the keys that make up for it: the
        // right-click in a window (menu), the buttons in the chat (invitation-forms), the outline (glow-particle).
        String head = lines.get(lines.indexOf("bedrock:") - 2);
        assertTrue(head.contains("right click") && head.indexOf("right click") < head.indexOf("chat buttons")
                && head.indexOf("chat buttons") < head.indexOf("glowing outline"), head);
        List<String> bedrock = new ArrayList<>(BuiltIn.yaml(config).getConfigurationSection("bedrock").getKeys(false));
        assertTrue(bedrock.indexOf("menu") < bedrock.indexOf("invitation-forms")
                && bedrock.indexOf("invitation-forms") < bedrock.indexOf("glow-particle"), bedrock.toString());
    }

    /**
     * The first text of each group under messages in the language file, in
     * the order of the file: from the twenty-first tidying up until the
     * twenty-second the only texts with a comment over them, the head of
     * their group. Since then the jar has no comment under messages - the
     * file of a server keeps its heads, see CLAUDE.md and
     * {@link #TOP_OF_THE_LANGUAGE_FILE}.
     */
    private static final List<String> HEADS_OF_THE_GROUPS = List.of(
            "actionbar-distance", "armorstand.health-absorbing-full", "ban-changed", "bedrock-chat-command",
            "body-alarm-mob", "cam-area-limit", "cam-list-body", "config-allowed-blocks", "config-folder",
            "cooldown-available", "cost-item", "end-warning-afk", "menu-admin", "menu-admin-ban",
            "menu-admin-flight", "menu-admin-restrict-allowed", "menu-admin-spot-actions-options",
            "menu-admin-stats", "menu-admin-tour-off-change-confirm", "menu-admin-trails", "menu-choice-action",
            "menu-gone", "menu-guestbook", "menu-icon", "menu-new-spot", "menu-photo", "menu-pick", "menu-sort",
            "menu-spot", "menu-spot-options-admin-title", "menu-spots", "menu-state", "menu-tour",
            "nightvision-always", "nudge-received", "photo-ended", "player.name-format", "resume-area",
            "signal-back-to-body", "spot-accepted", "spot-admin-deleted", "spot-button-accept",
            "spot-guestbook-entry", "spot-list-empty", "spot-look-nightvision", "start-delay-cancelled",
            "stats-average", "time-off", "tour-already-guest", "trail-ago", "weather-off", "web-map-detail",
            "web-map-player-body");

    /**
     * The keys at the top of the language file, in the order of the file:
     * since the twenty-second tidying up the only places with a comment -
     * over messages the contents, the placeholders and the texts of their
     * own kind, over each list of names what it names. Under messages and in
     * the lists there is none, see CLAUDE.md.
     */
    private static final List<String> TOP_OF_THE_LANGUAGE_FILE = List.of("messages", "damage-names", "mob-names",
            "effect-names", "biome-names", "structure-names", "dimension-names", "portal-names", "map-names");

    /** The texts under messages in a language file, as they stand, each with the number of its line. */
    private static Map<String, Integer> textsOfTheMessages(List<String> lines) {
        Map<String, Integer> texts = new LinkedHashMap<>();
        for (int at = lines.indexOf("messages:") + 1; at < lines.size() && !lines.get(at).matches("\\S.*"); at++) {
            if (lines.get(at).matches("  [A-Za-z0-9_.-]+:.*")) {
                texts.put(lines.get(at).substring(2, lines.get(at).indexOf(':')), at);
            }
        }
        return texts;
    }

    @Test
    void commentsOfTheLanguageFileStoodOnlyOverTheFirstTextOfAGroupUntilTheTwentySecondTidyUp() {
        // The file a server has that started with a jar of then: it keeps these heads.
        List<String> lines = lines(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_SECOND_TIDY_UP));
        Map<String, Integer> texts = textsOfTheMessages(lines);
        List<String> headed = texts.entrySet().stream()
                .filter(text -> lines.get(text.getValue() - 1).startsWith("  #")).map(Map.Entry::getKey).toList();
        assertEquals(HEADS_OF_THE_GROUPS, headed);
        // What was over menu-admin spoke of the menu as a whole, the heads of its pages stood over their first text.
        assertTrue(commentOver(lines, "menu-admin").startsWith("/cam menu (menu): the names of the buttons"));
        assertTrue(commentOver(lines, "menu-admin").contains("-bedrock"));
    }

    @Test
    void commentsOfTheLanguageFileStandOnlyAtTheTopInTheJar() {
        // Since the twenty-second tidying up, see CLAUDE.md: over messages and over each list of names, none under
        // messages and none in a list - and as short as in the config files: at most three lines a block beside
        // its tables, a line of a table that does not go on in the next.
        List<String> lines = lines(BuiltIn.text(BuiltIn.LANGUAGE));
        List<String> top = lines.stream().filter(line -> line.matches("[a-z-]+:"))
                .map(line -> line.substring(0, line.length() - 1)).toList();
        assertEquals(TOP_OF_THE_LANGUAGE_FILE, top);
        for (String key : top) {
            assertTrue(lines.get(lines.indexOf(key + ":") - 1).startsWith("# "), "no comment over " + key);
        }
        List<String> block = new ArrayList<>();
        for (String line : lines) {
            assertFalse(line.matches("\\s+#.*"), "a comment under messages or in a list of names: " + line);
            // The example of item-names at the end is YAML to copy, with its names one step further in.
            assertFalse(line.matches("#\\s{4,}\\S.*") && !line.matches("#\\s+[a-z_]+: .*"),
                    "a line of a table that goes on: " + line);
            if (line.startsWith("#")) {
                if (!line.startsWith("#   ")) {
                    block.add(line);
                }
            } else {
                assertTrue(block.size() <= 3, "a comment of more than three lines: " + block);
                block.clear();
            }
        }
        // What the comments name is there: every placeholder in a text, every text by its key or the start of it.
        List<String> comments = lines.stream().filter(line -> line.startsWith("#")).toList();
        Map<String, Integer> texts = textsOfTheMessages(lines);
        String values = texts.values().stream().map(lines::get).collect(Collectors.joining("\n"));
        Set<String> firstWords = texts.keySet().stream().map(key -> key.split("[-.]")[0])
                .collect(Collectors.toSet());
        for (String comment : comments) {
            java.util.regex.Matcher placeholder = java.util.regex.Pattern.compile("\\{[a-z-]+}").matcher(comment);
            while (placeholder.find()) {
                assertTrue(values.contains(placeholder.group()), "no text has " + placeholder.group());
            }
            java.util.regex.Matcher key = java.util.regex.Pattern.compile("\\b[a-z]+(?:-[a-z]+)+\\b(?![.:])")
                    .matcher(comment);
            while (key.find()) {
                String name = key.group();
                if (firstWords.contains(name.split("-")[0])) {
                    assertTrue(texts.containsKey(name)
                            || texts.keySet().stream().anyMatch(it -> it.startsWith(name + "-")),
                            "no text " + name + " for: " + comment);
                }
            }
        }
    }

    @Test
    void languageFileLackingTextsGetsThemBackWithoutAComment() {
        // Since the twenty-second tidying up the jar has no comment to give them, not even to the first text of
        // what was a group.
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        List<String> lines = lines(text);
        for (String key : HEADS_OF_THE_GROUPS) {
            lines.remove(lines.stream().filter(line -> line.startsWith("  " + key + ":")).findFirst().orElseThrow());
        }

        ConfigUpdater.Result result = ConfigUpdater.update(String.join("\n", lines), text, Set.of(),
                ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(HEADS_OF_THE_GROUPS.stream().map(key -> "messages." + key).sorted().toList(),
                result.added().stream().sorted().toList());
        assertEquals(text, result.text());
    }

    @Test
    void languageFileLackingAListOfNamesGetsItBackWithItsComment() {
        String text = BuiltIn.text(BuiltIn.LANGUAGE);
        String before = text;
        for (String list : List.of("mob-names", "structure-names", "portal-names")) {
            java.util.regex.Matcher whole = java.util.regex.Pattern
                    .compile("(?m)^(?:#.*\n)+" + list + ":\n(?:  .*\n)+\n").matcher(before);
            assertTrue(whole.find(), list);
            before = before.substring(0, whole.start()) + before.substring(whole.end());
        }

        ConfigUpdater.Result result = ConfigUpdater.update(before, text, Set.of(), ConfigMigrations.LANGUAGE);

        // Each list where the jar has it, with the line over it - mob-names with its two.
        assertNull(result.failure());
        assertEquals(List.of("mob-names", "portal-names", "structure-names"),
                result.added().stream().sorted().toList());
        assertEquals(text, result.text());
    }

    @Test
    void languageFileOfThenLackingTheFirstTextOfAGroupGetsItBackWithoutItsHead() {
        // A file of a server from before the twenty-second tidying up, with the text and the head over it gone:
        // the text comes back at its place, the head does not - the jar has none.
        String then = withTheClickPutRight(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_SECOND_TIDY_UP));
        List<String> lines = lines(then);
        for (String key : HEADS_OF_THE_GROUPS) {
            int at = lines.indexOf(lines.stream().filter(line -> line.startsWith("  " + key + ":")).findFirst()
                    .orElseThrow());
            lines.remove(at);
            while (lines.get(at - 1).startsWith("  #")) {
                lines.remove(--at);
            }
        }
        List<String> expected = new ArrayList<>(lines(then));
        expected.removeIf(line -> line.startsWith("  #"));

        ConfigUpdater.Result result = ConfigUpdater.update(String.join("\n", lines), BuiltIn.text(BuiltIn.LANGUAGE),
                Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(HEADS_OF_THE_GROUPS.stream().map(key -> "messages." + key).sorted().toList(),
                result.added().stream().sorted().toList());
        assertEquals(String.join("\n", expected), result.text());
    }

    @Test
    void languageFileOfThenLackingATextWithinAGroupGetsItBackUnderTheHead() {
        // The text right under the first of each group, in a file from before the twenty-second tidying up: it
        // comes back below the first, and the head stays over that.
        String then = withTheClickPutRight(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_SECOND_TIDY_UP));
        List<String> lines = lines(then);
        List<String> texts = new ArrayList<>(textsOfTheMessages(lines).keySet());
        List<String> second = HEADS_OF_THE_GROUPS.stream().map(head -> texts.get(texts.indexOf(head) + 1))
                .filter(key -> !HEADS_OF_THE_GROUPS.contains(key)).toList();
        for (String key : second) {
            lines.remove(lines.stream().filter(line -> line.startsWith("  " + key + ":")).findFirst().orElseThrow());
        }

        ConfigUpdater.Result result = ConfigUpdater.update(String.join("\n", lines), BuiltIn.text(BuiltIn.LANGUAGE),
                Set.of(), ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(second.stream().map(key -> "messages." + key).sorted().toList(),
                result.added().stream().sorted().toList());
        assertEquals(then, result.text());
    }

    /** A language file from before with the one text as it reads since, see {@link ConfigMigrations#EMPTY_PUBLIC_LORE}. */
    private static String withTheClickPutRight(String language) {
        String then = ConfigMigrations.EMPTY_PUBLIC_LORE.get(0).replace("\n", "\\n");
        assertTrue(language.contains(then));
        return language.replace(then, ConfigMigrations.EMPTY_PUBLIC_LORE.get(1).replace("\n", "\\n"));
    }

    @Test
    void textThatNamedARightClickOnTheBookIsPutRight() {
        String before = BuiltIn.text(LANGUAGE_BEFORE_TWENTY_SECOND_TIDY_UP);

        ConfigUpdater.Result result = ConfigUpdater.update(before, BuiltIn.text(BuiltIn.LANGUAGE), Set.of(),
                ConfigMigrations.LANGUAGE);

        assertNull(result.failure());
        assertEquals(withTheClickPutRight(before), result.text());
        assertEquals(ConfigMigrations.EMPTY_PUBLIC_LORE.get(1), BuiltIn.yaml(BuiltIn.text(BuiltIn.LANGUAGE))
                .getString("messages.menu-spots-empty-public-lore"));

        // A text of his own stays.
        String own = before.replace("&7Right-click the book on the right", "&7Rechtsklick auf das Buch");
        assertFalse(ConfigUpdater.update(own, BuiltIn.text(BuiltIn.LANGUAGE), Set.of(), ConfigMigrations.LANGUAGE)
                .changed());
    }

    @Test
    void languageFileFromBeforeTheTwentyFirstTidyUpStaysAsItIs() {
        String before = withTheClickPutRight(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_FIRST_TIDY_UP));

        ConfigUpdater.Result result = ConfigUpdater.update(before, BuiltIn.text(BuiltIn.LANGUAGE), Set.of(),
                ConfigMigrations.LANGUAGE);

        // No text changed, and the comments of an owner's file stay as they stand, every one between the texts too:
        // a comment with more words is not wrong.
        assertNull(result.failure());
        assertFalse(result.changed());
        YamlConfiguration expected = BuiltIn.yaml(BuiltIn.text(BuiltIn.LANGUAGE));
        YamlConfiguration actual = BuiltIn.yaml(before);
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // Only the comments changed: every line that is no comment reads as it did.
        assertEquals(withoutComments(BuiltIn.text(BuiltIn.LANGUAGE)), withoutComments(before));
    }

    @Test
    void languageFileFromBeforeTheTwentySecondTidyUpStaysAsItIs() {
        String before = withTheClickPutRight(BuiltIn.text(LANGUAGE_BEFORE_TWENTY_SECOND_TIDY_UP));

        ConfigUpdater.Result result = ConfigUpdater.update(before, BuiltIn.text(BuiltIn.LANGUAGE), Set.of(),
                ConfigMigrations.LANGUAGE);

        // No text changed, and the file keeps the heads of its groups under messages and its longer comments over
        // the lists: a comment with more words is not wrong.
        assertNull(result.failure());
        assertFalse(result.changed());
        YamlConfiguration expected = BuiltIn.yaml(BuiltIn.text(BuiltIn.LANGUAGE));
        YamlConfiguration actual = BuiltIn.yaml(before);
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
        // Only the comments changed: every line that is no comment reads as it did, the empty ones too.
        assertEquals(withoutComments(BuiltIn.text(BuiltIn.LANGUAGE)), withoutComments(before));
    }

    @Test
    void fileFromBeforeTheTwentyFirstTidyUpStaysAsItIs() {
        String before = BuiltIn.configBeforeTwentyFirstTidyUp();

        ConfigUpdater.Result result = ConfigUpdater.update(before, BuiltIn.config(), CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        // No key changed its name, its place or its value, and the comments of then stay: nothing to do - in
        // config.yml, menu.yml and sounds.yml alike.
        assertNull(result.failure());
        assertFalse(result.changed());
        // The jar has the same keys in the same order, only with defaults of its own.
        assertEquals(withoutComments(BuiltIn.oldDefaults()), withoutComments(before));
    }

    @Test
    void fileWithTheGermanCommentsStaysAsItIs() {
        ConfigUpdater.Result result = ConfigUpdater.update(BuiltIn.configBeforeTranslation(), BuiltIn.config(),
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        // The jar speaks English since the translation, the file of a server keeps its comments.
        assertNull(result.failure());
        assertFalse(result.changed());
    }

    @Test
    void switchesFromBeforeTheTwentyFirstTidyUpStayAsTheyAre() {
        String before = BuiltIn.text(BuiltIn.SWITCHES_BEFORE_TWENTY_FIRST_TIDY_UP);

        ConfigUpdater.Result result = ConfigUpdater.update(before, BuiltIn.text(BuiltIn.SWITCHES), Set.of(),
                ConfigMigrations.SWITCHES);

        // The comments of config-notes and config-updated keep their words of then, on two lines that break a
        // sentence, over their switches: they are not wrong. The jar has them at the top of the file by now, in a
        // block of their own - so with a blank line more.
        assertNull(result.failure());
        assertFalse(result.changed());
        assertEquals(withoutComments(BuiltIn.text(BuiltIn.SWITCHES)).stream().filter(line -> !line.isBlank()).toList(),
                withoutComments(before).stream().filter(line -> !line.isBlank()).toList());
    }

    /**
     * The config files of the jar: every .yml next to config.yml - menu.yml,
     * sounds.yml, message-settings.yml and whatever file comes along later -
     * but plugin.yml, which is no config file. The language files have a rule
     * of their own, see {@link #HEADS_OF_THE_GROUPS}.
     */
    private static List<String> configFiles() throws Exception {
        java.nio.file.Path folder = java.nio.file.Path.of(BundledFilesTest.class.getResource("/" + BuiltIn.CONFIG)
                .toURI()).getParent();
        try (Stream<java.nio.file.Path> files = java.nio.file.Files.list(folder)) {
            return files.map(file -> file.getFileName().toString())
                    .filter(name -> name.endsWith(".yml") && !name.equals("plugin.yml")).sorted().toList();
        }
    }

    @Test
    void commentsOfTheConfigFilesSayWhatASettingDoesInAtMostThreeLines() throws Exception {
        // Since the twenty-first tidying up, see CLAUDE.md: what the setting does, then its values, what is special
        // about it - each in one line at most. Beside them stand only the lines of a table: the values, one line
        // each, the table of contents, the commands of a section and the examples of web-map.link. In every config
        // file.
        List<String> files = configFiles();
        assertTrue(files.containsAll(List.of(BuiltIn.CONFIG, BuiltIn.MENU, BuiltIn.SOUNDS, BuiltIn.SWITCHES)),
                files.toString());
        for (String file : files) {
            List<String> block = new ArrayList<>();
            for (String line : lines(BuiltIn.text(file))) {
                // The line of a value does not go on in the next one: one value, one line.
                assertFalse(line.matches("\\s*#\\s{4,}\\S.*"), file + ": a line of a table that goes on: " + line);
                if (line.strip().startsWith("#")) {
                    if (!line.strip().startsWith("#   ")) {
                        block.add(line.strip());
                    }
                } else {
                    assertTrue(block.size() <= 3, file + ": a comment of more than three lines: " + block);
                    block.clear();
                }
            }
        }
    }

    @Test
    void valuesOfTheConfigFilesStandOneInEachLineAsBefore() {
        // Each value one can write into a file has a line of its own, one below the other - as before the
        // twenty-first tidying up, which had put them into one line for a while. Every line of a value of then stands
        // in the jar again; one that went on in the next line then stands there in one.
        Map<String, String> before = Map.of(BuiltIn.CONFIG, BuiltIn.CONFIG_BEFORE_TWENTY_FIRST_TIDY_UP,
                BuiltIn.MENU, BuiltIn.MENU_BEFORE_TWENTY_FIRST_TIDY_UP,
                BuiltIn.SOUNDS, BuiltIn.SOUNDS_BEFORE_TWENTY_FIRST_TIDY_UP,
                BuiltIn.SWITCHES, BuiltIn.SWITCHES_BEFORE_TWENTY_FIRST_TIDY_UP);
        // By the names of the values over each key: the words after them are English since the translation, and so
        // are the few names that are none to write into the file.
        Map<String, String> translated = Map.of("an", "on", "nur beim Login", "only at login", "aus", "off",
                "<Partikel>", "<particle>");
        for (Map.Entry<String, String> file : before.entrySet()) {
            Map<String, List<String>> now = valuesOverTheKeys(BuiltIn.text(file.getKey()));
            Map<String, List<String>> then = valuesOverTheKeys(BuiltIn.text(file.getValue()));
            assertFalse(then.isEmpty(), file.getValue());
            then.forEach((key, values) -> values.stream().map(value -> translated.getOrDefault(value, value))
                    .forEach(value -> assertTrue(now.getOrDefault(key, List.of()).contains(value), file.getKey()
                            + ": the value is no longer in a line of its own over " + key + ": " + value)));
        }
    }

    /** The names in the lines of a table like "#   signal = ..." in the comments over each key that has one. */
    private static Map<String, List<String>> valuesOverTheKeys(String text) {
        List<String> lines = lines(text);
        Map<String, List<String>> values = new LinkedHashMap<>();
        for (YamlOutline.Node node : keys(YamlOutline.of(lines))) {
            int from = node.line;
            while (from > 0 && (lines.get(from - 1).isBlank() || lines.get(from - 1).strip().startsWith("#"))) {
                from--;
            }
            List<String> names = lines.subList(from, node.line).stream()
                    .filter(line -> line.matches("\\s*#   [^/\\s].* = .*"))
                    .map(line -> line.strip().substring(4).split("\\s+= ", 2)[0]).toList();
            if (!names.isEmpty()) {
                values.put(node.path, names);
            }
        }
        return values;
    }

    /** The lines of a file that are no comment, blank lines included. */
    private static List<String> withoutComments(String text) {
        return lines(text).stream().filter(line -> !line.strip().startsWith("#")).toList();
    }

    /** config.yml and its parts as one, as the jar has them, with back, resume, spots and follow at their old slots. */
    private static String withOldMenuSlots() {
        String text = BuiltIn.config();
        for (MenuButton button : MenuButton.values()) {
            if (button.oldDefaultSlot() >= 0) {
                String now = "item: " + button.defaultItem() + "\n      slot: " + button.defaultSlot() + "\n";
                assertEquals(1, text.split(java.util.regex.Pattern.quote(now), -1).length - 1,
                        "the test does not find the slot of " + button.key() + " once");
                text = text.replace(now, "item: " + button.defaultItem() + "\n      slot: " + button.oldDefaultSlot()
                        + "\n");
            }
        }
        return text;
    }

    @Test
    void fileWithTheOldSlotsOfTheMenuKeepsThem() {
        ConfigUpdater.Result result = ConfigUpdater.update(withOldMenuSlots(), BuiltIn.config(),
                CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertFalse(result.changed());
    }

    @Test
    void slotLeftOutNextToTheOldSlotsComesBackAtItsOldPlace() {
        String before = withOldMenuSlots().replace("      item: recovery_compass\n      slot: 12\n",
                "      item: recovery_compass\n");

        ConfigUpdater.Result result = ConfigUpdater.update(before, BuiltIn.config(), CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(List.of("menu.buttons.resume.slot"), result.added());
        // At its new place, 10, it would take the place of the spots, which are still at theirs of before.
        assertEquals(withOldMenuSlots(), result.text());
    }

    @Test
    void buttonLeftOutNextToTheOldSlotsComesBackWholeAtItsOldPlace() {
        String before = withOldMenuSlots().replace("    # /cam resume\n    resume:\n      item: recovery_compass\n"
                + "      slot: 12\n", "");
        assertFalse(before.contains("recovery_compass"));

        ConfigUpdater.Result result = ConfigUpdater.update(before, BuiltIn.config(), CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(List.of("menu.buttons.resume"), result.added());
        assertEquals(withOldMenuSlots(), result.text());
    }

    @Test
    void slotLeftOutNextToTheOldSlotsOfFollowUnderItsOldNameComesBackAtItsOldPlace() {
        String before = withOldMenuSlots().replace("    follow:\n      item: saddle\n      slot: 9\n",
                "    tour:\n      item: saddle\n      slot: 9\n").replace("      item: ender_pearl\n      slot: 11\n",
                "      item: ender_pearl\n");

        ConfigUpdater.Result result = ConfigUpdater.update(before, BuiltIn.config(), CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(List.of("menu.buttons.back.slot"), result.added());
        assertEquals(11, BuiltIn.yaml(result.text()).getInt("menu.buttons.back.slot"));
        assertEquals(9, BuiltIn.yaml(result.text()).getInt("menu.buttons.follow.slot"));
    }

    @Test
    void slotLeftOutNextToTheNewSlotsComesBackAtItsNewPlace() {
        String before = BuiltIn.config().replace("      item: recovery_compass\n      slot: 10\n",
                "      item: recovery_compass\n");

        ConfigUpdater.Result result = ConfigUpdater.update(before, BuiltIn.config(), CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertEquals(List.of("menu.buttons.resume.slot"), result.added());
        assertEquals(BuiltIn.config(), result.text());
    }

    /**
     * A text with the groups of the admins and of the players in the table of
     * contents trading places where they stand one below the other as the jar
     * had them before the thirteenth tidying up, as its update does, see
     * {@link ConfigUpdater#rewordComments}.
     */
    private static String playersFirst(String text) {
        String now = "\n" + String.join("\n", ConfigMigrations.PLAYERS_FIRST) + "\n";
        for (List<String> before : ConfigMigrations.PLAYERS_FIRST_BEFORE) {
            text = text.replace("\n" + String.join("\n", before) + "\n", now);
        }
        return text;
    }

    /** The lines of the German table of contents of a config file of before, without the blank line below them. */
    private static List<String> tableOfContents(String text) {
        List<String> lines = lines(text);
        int start = lines.indexOf("# Inhalt - mit Strg+F nach dem Namen suchen:");
        assertTrue(start >= 0, "no table of contents");
        int end = start;
        while (lines.get(end + 1).startsWith("#")) {
            end++;
        }
        return lines.subList(start, end + 1);
    }

    /**
     * A file with the table of contents of the built-in config.yml put in, as
     * the update of a file from before it does: above the description of the
     * version, with a blank line below it.
     */
    private static String withTableOfContents(String text, String builtIn) {
        List<String> model = lines(builtIn);
        int start = model.indexOf(ConfigParts.TABLE_OF_CONTENTS);
        int end = start;
        while (model.get(end + 1).startsWith("#")) {
            end++;
        }
        List<String> lines = lines(text);
        YamlOutline outline = YamlOutline.of(lines);
        int at = outline.commentStart(outline.node(ConfigUpdater.VERSION_KEY));
        List<String> block = new ArrayList<>(model.subList(start, end + 1));
        block.add("");
        lines.addAll(at, block);
        return String.join("\n", lines);
    }

    /** The lines of a key in a text: the comment above it, its own line and everything below it. */
    private static List<String> blockOf(String text, String path) {
        List<String> lines = lines(text);
        YamlOutline outline = YamlOutline.of(lines);
        YamlOutline.Node node = outline.node(path);
        assertTrue(node != null, "not in the file: " + path);
        return new ArrayList<>(lines.subList(outline.commentStart(node), node.end + 1));
    }

    /** A text with these lines in place of the lines of a key, see {@link #blockOf}. */
    private static String withBlock(String text, String path, List<String> block) {
        List<String> lines = lines(text);
        YamlOutline outline = YamlOutline.of(lines);
        YamlOutline.Node node = outline.node(path);
        assertTrue(node != null, "not in the file: " + path);
        List<String> changed = new ArrayList<>(lines.subList(0, outline.commentStart(node)));
        changed.addAll(block);
        changed.addAll(lines.subList(node.end + 1, lines.size()));
        return String.join("\n", changed);
    }

    /** A text with these lines right after the last line of a key. */
    private static String withLinesAfter(String text, String path, List<String> added) {
        List<String> lines = lines(text);
        YamlOutline.Node node = YamlOutline.of(lines).node(path);
        assertTrue(node != null, "not in the file: " + path);
        lines.addAll(node.end + 1, added);
        return String.join("\n", lines);
    }

    @Test
    void bossbarColorOfTheOwnerKeepsItsColourInSmallLetters() {
        ConfigUpdater.Result result = updated(BEFORE_OUTLINE_COLOR, "  bossbar-color: GREEN", "  bossbar-color: Red");

        assertEquals(List.of("Red", "red"), result.values().get("battery.bossbar-color"));
        assertEquals("red", BuiltIn.yaml(result.text()).getString("battery.bossbar-color"));
    }

    @Test
    void glowParticleOfTheOwnerStays() {
        ConfigUpdater.Result result = updated(BEFORE_OUTLINE_COLOR,
                "  glow-particle: end_rod", "  glow-particle: flame");

        assertFalse(result.values().containsKey(BedrockSettings.GLOW_PARTICLE));
        assertEquals("flame", BuiltIn.yaml(result.text()).getString(BedrockSettings.GLOW_PARTICLE));
    }

    @Test
    void glowParticleOfTheOwnerStaysWhereItIsTheOneTheJarOnceHad() {
        String text = BuiltIn.config();
        String owned = text.replace("  glow-particle: outline", "  glow-particle: end_rod");
        assertNotEquals(text, owned);

        ConfigUpdater.Result result = ConfigUpdater.update(owned, text, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);

        assertNull(result.failure());
        assertFalse(result.changed(), result.values().toString());
    }

    @Test
    void glowParticleOffStaysOff() {
        ConfigUpdater.Result result = updated(BEFORE_OUTLINE_COLOR,
                "  glow-particle: end_rod", "  glow-particle: false");

        assertFalse(BuiltIn.yaml(result.text()).getBoolean(BedrockSettings.GLOW_PARTICLE, true));
    }

    @Test
    void bossbarColorThatIsNoColourIsLeftForTheReaderToReport() {
        ConfigUpdater.Result result = updated(BEFORE_OUTLINE_COLOR, "  bossbar-color: GREEN", "  bossbar-color: GRUEN");

        assertFalse(result.values().containsKey("battery.bossbar-color"));
        assertEquals("GRUEN", BuiltIn.yaml(result.text()).getString("battery.bossbar-color"));
    }

    @Test
    void everySoundOfTheConfigFileIsKnown() {
        YamlConfiguration config = BuiltIn.yaml(BuiltIn.config());

        // The update takes the old switch of each of them out, and only of these.
        assertEquals(new java.util.LinkedHashSet<>(SoundSettings.SOUNDS),
                config.getConfigurationSection(SoundSettings.SECTION).getKeys(false));
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Takes a key out of the built-in file - with its comment, the way a
     * server owner deletes it - and checks that the update puts it back: the
     * same values everywhere, and the key with its comment as in the jar.
     */
    private static void assertComesBack(String file, String text, YamlConfiguration expected,
                                        YamlOutline outline, YamlOutline.Node node) {
        List<String> lines = lines(text);
        ConfigUpdater.Result result = ConfigUpdater.update(without(lines, outline, node), text,
                ownKeys(file), migrations(file));

        assertNull(result.failure(), "the update failed");
        assertTrue(result.changed(), "the key was not given back");
        assertEquals(List.of(node.path), result.added());

        YamlConfiguration actual = BuiltIn.yaml(result.text());
        assertEquals(expected.getKeys(true), actual.getKeys(true));
        for (String path : expected.getKeys(true)) {
            if (!expected.isConfigurationSection(path) && !Objects.equals(expected.get(path), actual.get(path))) {
                fail("after the update " + path + " is " + actual.get(path) + " instead of " + expected.get(path));
            }
        }

        YamlOutline after = YamlOutline.of(lines(result.text()));
        YamlOutline.Node back = after.node(node.path);
        assertEquals(lines.subList(outline.commentStart(node), node.end + 1),
                after.lines().subList(after.commentStart(back), back.end + 1),
                "the key is not back as it stands in the jar, with its comment");
    }

    /** The text without a key, its comment and everything below it. */
    private static String without(List<String> lines, YamlOutline outline, YamlOutline.Node node) {
        List<String> cut = new ArrayList<>(lines);
        cut.subList(outline.commentStart(node), node.end + 1).clear();
        return String.join("\n", cut);
    }

    /** Every key of the file, each before the keys below it. */
    private static List<YamlOutline.Node> keys(YamlOutline outline) {
        List<YamlOutline.Node> keys = new ArrayList<>();
        collect(outline.root(), keys);
        return keys;
    }

    private static void collect(YamlOutline.Node node, List<YamlOutline.Node> into) {
        for (YamlOutline.Node child : node.children) {
            into.add(child);
            collect(child, into);
        }
    }

    private static boolean inOwnKeys(String path, Set<String> ownKeys) {
        for (String own : ownKeys) {
            if (path.equals(own) || path.startsWith(own + ".")) {
                return true;
            }
        }
        return false;
    }

    /** As {@link ConfigFile} completes the file. */
    private static Set<String> ownKeys(String file) {
        return file.equals(BuiltIn.CONFIG) ? CamSettings.UNLISTED_KEYS : Set.of();
    }

    /** As {@link ConfigFile} completes the file. */
    private static List<ConfigUpdater.Migration> migrations(String file) {
        return switch (file) {
            case BuiltIn.CONFIG -> ConfigMigrations.CONFIG;
            case BuiltIn.SWITCHES -> ConfigMigrations.SWITCHES;
            default -> ConfigMigrations.LANGUAGE;
        };
    }

    private static List<String> lines(String text) {
        return new ArrayList<>(Arrays.asList(text.split("\n", -1)));
    }

    private static List<String> describe(List<ConfigIssue> issues) {
        return issues.stream().map(issue -> issue.format(issue.getMessageKey() + " {path}={value}")).toList();
    }
}
