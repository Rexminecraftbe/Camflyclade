package de.elia.cameraplugin.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link NoEffectNotes}: a note for each setting the file changes that does
 * nothing, because another setting switches off what it belongs to - and
 * none for the file as it comes.
 */
class NoEffectNotesTest {

    /**
     * A file with these settings changed, as the plugin has it: with the
     * built-in file as its defaults. The defaults are those of before, see
     * {@link BuiltIn#oldDefaults}: the rules stay the same when a default of
     * the jar changes.
     */
    private static YamlConfiguration config(Object... pathsAndValues) {
        YamlConfiguration config = BuiltIn.yaml(BuiltIn.oldDefaults());
        for (int i = 0; i < pathsAndValues.length; i += 2) {
            String path = (String) pathsAndValues[i];
            assertTrue(config.contains(path), "not in the config file: " + path);
            if (pathsAndValues[i + 1] instanceof Map<?, ?> entries) {
                // As a file has it: a section, not a map.
                config.createSection(path, entries);
            } else {
                config.set(path, pathsAndValues[i + 1]);
            }
        }
        config.setDefaults(BuiltIn.yaml(BuiltIn.oldDefaults()));
        return config;
    }

    private static List<String> notes(Object... pathsAndValues) {
        return describe(NoEffectNotes.find(config(pathsAndValues), List.of()));
    }

    private static List<String> describe(List<ConfigIssue> notes) {
        List<String> texts = new ArrayList<>();
        for (ConfigIssue note : notes) {
            texts.add(note.format(note.getMessageKey() + " {settings} | {causes}"));
        }
        return texts;
    }

    @Test
    void fileAsItComesHasNone() {
        YamlConfiguration config = BuiltIn.yaml(BuiltIn.config());
        config.setDefaults(BuiltIn.yaml(BuiltIn.config()));

        assertEquals(List.of(), describe(NoEffectNotes.find(config, List.of())));
        assertEquals(List.of(), notes());
    }

    @Test
    void everySettingTheRulesNameIsInTheBuiltInFile() {
        YamlConfiguration builtIn = BuiltIn.yaml(BuiltIn.config());
        List<String> missing = new ArrayList<>();
        for (String path : NoEffectNotes.namedSettings(builtIn)) {
            if (!builtIn.contains(path)) {
                missing.add(path);
            }
        }

        assertEquals(List.of(), missing);
    }

    @Test
    void warningOfAfkWithoutTheEndHasNoEffect() {
        assertEquals(List.of("config-no-effect afk.warning-seconds: 30 | afk.end: false"),
                notes("afk.seconds", 300, "afk.warning-seconds", 30));
    }

    @Test
    void endOfAfkWithoutSecondsHasNoEffect() {
        assertEquals(List.of("config-no-effect afk.end: true | afk.seconds: 0"), notes("afk.end", true));
    }

    @Test
    void settingsOfOneRuleAreOneNote() {
        assertEquals(List.of("config-no-effect-many follow.radius: 20, follow.max-followers: 3 | follow.enabled: false"),
                notes("follow.enabled", false, "follow.radius", 20, "follow.max-followers", 3));
    }

    @Test
    void settingChangedToOffAlongWithTheWholeIsNoMistake() {
        assertEquals(List.of(), notes("follow.enabled", false, "follow.leader-view", false, "follow.max-followers", 0));
    }

    @Test
    void numberWithTheSameValueIsNoChange() {
        assertEquals(List.of(), notes("statistics.enabled", false, "statistics.min-seconds", 5.0));
    }

    /** With the battery, /cam stats still has something to show, of others as well. */
    @Test
    void viewOfOthersCountsForTheBatteryToo() {
        assertEquals(List.of(), notes("statistics.enabled", false, "flight-limit", "battery",
                "statistics.view-others", "all"));
        assertEquals(List.of("config-no-effect statistics.min-seconds: 30 | statistics.enabled: false"),
                notes("statistics.enabled", false, "flight-limit", "battery", "statistics.view-others", "all",
                        "statistics.min-seconds", 30));
        assertEquals(1, notes("statistics.enabled", false, "statistics.view-others", "all").size());
    }

    @Test
    void notInvisibleWhileNobodySeesTheCameraHasNoEffect() {
        assertEquals(List.of("config-no-effect appearance.invisible: false | appearance.player-visibility: false"),
                notes("appearance.player-visibility", false, "appearance.invisible", false));
    }

    @Test
    void colourOfTheOutlineWithoutAnOutlineHasNoEffect() {
        assertEquals(List.of("config-no-effect appearance.outline-color: red | appearance.glowing-outline: false"),
                notes("appearance.glowing-outline", false, "appearance.outline-color", "red"));
        assertEquals(List.of(), notes("appearance.glowing-outline", "sight", "appearance.outline-color", "red"));
    }

    @Test
    void oneValueOfASettingHasNoEffectWhereAnotherHas() {
        assertEquals(List.of("config-no-effect body.movement-sensitivity: pushable | body.type: armorstand, "
                        + "body.visible: true"),
                notes("body.movement-sensitivity", "pushable"));
        assertEquals(List.of(), notes("body.movement-sensitivity", "pushable", "body.visible", false));
    }

    @Test
    void reasonOfEitherKindNamesOnlyWhatHolds() {
        assertEquals(List.of("config-no-effect viewpoints.guestbook-interval-minutes: 30 | viewpoints.guestbook: false"),
                notes("viewpoints.guestbook", false, "viewpoints.guestbook-interval-minutes", 30));
    }

    @Test
    void settingIsNamedOnceByTheFirstRule() {
        assertEquals(List.of("config-no-effect web-map.link: https://map.example | viewpoints.enabled: false"),
                notes("viewpoints.enabled", false, "web-map.link", "https://map.example"));
    }

    @Test
    void camPlayersOnTheMapNeedNoSpots() {
        assertEquals(List.of(), notes("viewpoints.enabled", false, "web-map.cam-players", "camera"));
        assertEquals(List.of(), notes("viewpoints.sharing", false, "web-map.hidden", true));
        assertEquals(List.of("config-no-effect web-map.hidden: true | viewpoints.sharing: false, "
                        + "web-map.cam-players: false"),
                notes("viewpoints.sharing", false, "web-map.cam-players", false, "web-map.hidden", true));
        assertEquals(List.of("config-no-effect web-map.cam-players: camera | web-map.enabled: false"),
                notes("web-map.enabled", false, "web-map.cam-players", "camera"));
    }

    @Test
    void linkOfTheMapNeedsTheCommands() {
        assertEquals(List.of("config-no-effect web-map.link: https://map.example | menu.access: menu"),
                notes("web-map.link", "https://map.example"));
        assertEquals(List.of(), notes("web-map.link", "https://map.example", "menu.access", "both"));
    }

    @Test
    void sectionOfNamesIsOneSettingWithoutItsValue() {
        assertEquals(List.of("config-no-effect hide-ores.blocks | hide-ores.enabled: false"),
                notes("hide-ores.enabled", false, "hide-ores.blocks", Map.of("coal_ore", "stone")));
    }

    @Test
    void soundOfSomethingSwitchedOffHasNoEffect() {
        assertEquals(List.of("config-no-effect sounds.nudge.volume: 0.5 | nudge.enabled: false"),
                notes("nudge.enabled", false, "sounds.nudge.volume", 0.5));
    }

    @Test
    void wallOfNothingHasNoEffect() {
        assertEquals(List.of("config-no-effect camera-mode.border-block: glass | camera-mode.max-distance-mode: false, "
                        + "cam-area.level: start, camera-mode.allow-lava-flight: true, "
                        + "camera-mode.allow-water-flight: true, camera-mode.allow-powder-snow-flight: true"),
                notes("camera-mode.max-distance-mode", false, "cam-area.level", "start",
                        "camera-mode.border-block", "glass"));
        assertEquals(List.of(), notes("camera-mode.max-distance-mode", false, "cam-area.level", "start",
                "camera-mode.allow-water-flight", false, "camera-mode.border-block", "glass"));
    }

    @Test
    void buttonOfTheMenuWithoutTheMenuHasNoEffect() {
        assertEquals(List.of("config-no-effect menu.buttons.time.slot: 3 | menu.access: command"),
                notes("menu.access", "command", "menu.buttons.time.slot", 3));
        assertEquals(List.of("config-no-effect menu.buttons.time.slot: 0 | cam-time.enabled: false"),
                notes("cam-time.enabled", false, "menu.buttons.time.slot", 0));
    }

    @Test
    void nothingIsMirroredWithoutALeaderOutsideCameraMode() {
        assertEquals(List.of("config-no-effect-many follow.leader-name: above, follow.mirror-item-details: true, "
                        + "follow.mirror-experience: true | follow.lead-without-cam: false"),
                notes("follow.lead-without-cam", false, "follow.leader-name", "above", "follow.mirror-item-details", true,
                        "follow.mirror-experience", true));
        assertEquals(List.of(), notes("follow.lead-without-cam", true, "follow.mirror-experience", true));
        assertEquals(List.of(), notes("follow.lead-without-cam", false, "follow.mirror-hands", false));
    }

    @Test
    void itemsShowInTheHotbarSeenThroughTheLeadersEyes() {
        assertEquals(List.of(), notes("follow.mirror-hands", false, "follow.mirror-effects", false,
                "follow.mirror-item-details", true));
        assertEquals(List.of("config-no-effect follow.mirror-item-details: true | follow.mirror-hands: false, "
                        + "follow.mirror-effects: false, follow.leader-view: false"),
                notes("follow.mirror-hands", false, "follow.mirror-effects", false, "follow.leader-view", false,
                        "follow.mirror-item-details", true));
    }

    @Test
    void settingWithAWarningIsLeftToIt() {
        YamlConfiguration config = config("afk.seconds", 300, "afk.warning-seconds", 30, "afk.end", "yes");

        assertEquals(List.of(), NoEffectNotes.find(config,
                List.of(ConfigIssue.of("config-expected-boolean").with("path", "afk.end"))));
    }

    @Test
    void fileTheUpdateCouldNotChangeIsLeftAlone() {
        assertEquals(List.of(), describe(NoEffectNotes.find(
                config("config-version", 2, "afk.warning-seconds", 30), List.of())));
    }

    @Test
    void languageFileHasTheNotes() {
        YamlConfiguration language = BuiltIn.yaml(BuiltIn.text(BuiltIn.LANGUAGE));

        for (String key : List.of(NoEffectNotes.NO_EFFECT, NoEffectNotes.NO_EFFECT_MANY, "config-note-header",
                "config-note-header-single", "config-note-more")) {
            assertTrue(language.isString("messages." + key), key);
        }
        assertTrue(BuiltIn.yaml(BuiltIn.text(BuiltIn.SWITCHES)).getBoolean("message-settings.config-notes"));
    }
}
