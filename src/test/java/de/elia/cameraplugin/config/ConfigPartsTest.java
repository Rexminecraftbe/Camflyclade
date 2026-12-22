package de.elia.cameraplugin.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * config.yml in parts, see {@link ConfigParts}: a file from before the menu
 * and the sounds had files of their own is split with every value and
 * comment of its owner, the files are completed as one, and a section that
 * stands where it does not belong goes where it does - or, where that would
 * lose something, nothing changes. And the switches of the messages, which
 * leave the language file for a file of their own.
 */
class ConfigPartsTest {

    /** config.yml as the jar had it before the menu and the sounds got files of their own. */
    private static final String BEFORE_PARTS = "config-before-parts.yml";

    /** lang/en.yml as the jar had it before the switches of the messages got a file of their own. */
    private static final String LANGUAGE_BEFORE_PARTS = "lang-before-parts.yml";

    private static final String MAIN = ConfigParts.MAIN;

    // --------------------------------------------------------------- splitting

    @Test
    void fileFromBeforeThePartsIsSplitWithEverythingOfItsOwner() {
        String old = BuiltIn.text(BEFORE_PARTS);

        ConfigParts.Update update = update(Map.of(MAIN, old));

        assertNull(update.problem());
        // The files of the parts first, config.yml last: see ConfigParts#update.
        assertEquals(List.of(BuiltIn.MENU, BuiltIn.SOUNDS, MAIN), new ArrayList<>(update.write().keySet()));
        assertEquals(List.of(new ConfigParts.Moved("sounds", MAIN, BuiltIn.SOUNDS),
                new ConfigParts.Moved("menu", MAIN, BuiltIn.MENU)), update.moved());
        assertEquals(List.of(), update.created());
        // Nothing else to do for a file as the jar had it: no key added or taken out, and none renamed but by the
        // eleventh tidying up, which moves what the others see of a camera player and the effects he may start
        // with to their sections, and by the fifteenth, which moves whether mobs look at him after them.
        assertEquals(List.of(), update.result().added());
        assertEquals(List.of(), update.result().removed());
        assertEquals(FifteenthTidyUp.with(EleventhTidyUp.renamed(old), old), update.result().renamed());
        assertEquals(Map.of(), update.result().values());

        // Each section in its file, below the head the jar gives the file, comments and all as they were.
        List<String> lines = lines(old);
        YamlOutline outline = YamlOutline.of(lines);
        // Only the comments that spoke of where they stood speak of where they stand now - and the line of
        // menu.admin-access names the commands of the admins in the order of their page, as the sixteenth tidying
        // up has it.
        assertEquals(SixteenthTidyUp.reworded(reworded(head(BuiltIn.MENU) + block(lines, outline, "menu"))),
                update.write().get(BuiltIn.MENU));
        assertEquals(head(BuiltIn.SOUNDS) + block(lines, outline, "sounds"), update.write().get(BuiltIn.SOUNDS));

        // config.yml as it was without them, with the table of contents and the new version.
        List<String> rest = new ArrayList<>(lines);
        for (String section : List.of("menu", "sounds")) {
            int[] range = range(YamlOutline.of(rest), section);
            rest.subList(range[0], range[1] + 1).clear();
        }
        String expected = reworded(withTableOfContents(String.join("\n", rest) + "\n")
                .replace("config-version: 3", "config-version: " + ConfigParts.IN_PARTS));
        // What the eleventh tidying up moves stands at its new place as the jar has it there, and the comments
        // that named the old places say it anew - so does the key of the mobs, which the fifteenth moves. And
        // /cam list stands first of the commands of the admins, as the sixteenth has it.
        expected = SixteenthTidyUp.reworded(EleventhTidyUp.reworded(expected, ConfigMigrations.IN_ORDER_COMMENTS));
        String actual = update.write().get(MAIN);
        assertEquals(EleventhTidyUp.without(expected, FifteenthTidyUp.withOldPlace(EleventhTidyUp.oldPlaces())),
                EleventhTidyUp.without(actual, EleventhTidyUp.newPlaces()));
        for (String place : EleventhTidyUp.newPlaces()) {
            assertEquals(EleventhTidyUp.block(BuiltIn.oldDefaults(), place), EleventhTidyUp.block(actual, place), place);
        }

        // And together they say what the file said - what the eleventh and the fifteenth tidying up move under
        // its new name.
        assertSameValues(FifteenthTidyUp.moved(EleventhTidyUp.moved(old)), merged(apply(Map.of(MAIN, old), update)),
                ConfigUpdater.VERSION_KEY);
    }

    @Test
    void splitFilesFindNothingToDoTheNextTime() {
        Map<String, String> once = apply(Map.of(MAIN, BuiltIn.text(BEFORE_PARTS)), update(Map.of(MAIN,
                BuiltIn.text(BEFORE_PARTS))));

        ConfigParts.Update again = update(once);

        assertNull(again.problem());
        assertEquals(Map.of(), again.write());
    }

    @Test
    void filesAsTheJarHasThemStayAsTheyAre() {
        ConfigParts.Update update = update(BuiltIn.configFiles());

        assertNull(update.problem());
        assertEquals(Map.of(), update.write());
        assertFalse(update.result().changed());
    }

    @Test
    void tableOfContentsComesOnceAndNotBackOnceTakenOut() {
        Map<String, String> once = apply(Map.of(MAIN, BuiltIn.text(BEFORE_PARTS)), update(Map.of(MAIN,
                BuiltIn.text(BEFORE_PARTS))));
        String config = once.get(MAIN);
        assertEquals(1, count(config, ConfigParts.TABLE_OF_CONTENTS));

        // An owner who does not want it takes it out: a file of the version of the parts does not get it again.
        List<String> lines = lines(config);
        int start = lines.indexOf(ConfigParts.TABLE_OF_CONTENTS);
        int end = start;
        while (lines.get(end + 1).startsWith("#")) {
            end++;
        }
        lines.subList(start, end + 2).clear();
        Map<String, String> without = new LinkedHashMap<>(once);
        without.put(MAIN, String.join("\n", lines) + "\n");

        assertEquals(Map.of(), update(without).write());
    }

    // ------------------------------------------------------------- completing

    @Test
    void missingFileOfAPartIsWrittenAnewAsTheJarHasIt() {
        Map<String, String> files = BuiltIn.configFiles();
        files.remove(BuiltIn.MENU);

        ConfigParts.Update update = update(files);

        assertNull(update.problem());
        assertEquals(Map.of(BuiltIn.MENU, BuiltIn.text(BuiltIn.MENU)), update.write());
        assertEquals(List.of(BuiltIn.MENU), update.created());
        assertEquals(List.of("menu"), update.result().added());
    }

    @Test
    void deletedKeyOfAPartComesBackInItsFileWithTheOwnersCommentsLeft() {
        Map<String, String> files = BuiltIn.configFiles();
        String menu = files.get(BuiltIn.MENU);
        List<String> lines = lines(menu);
        YamlOutline outline = YamlOutline.of(lines);
        YamlOutline.Node node = outline.node("menu.admin-access");
        lines.subList(outline.commentStart(node), node.end + 1).clear();
        String own = "  # Nur über das Menü, so will ich das.";
        lines.add(outline.node("menu.access").line, own);
        files.put(BuiltIn.MENU, String.join("\n", lines) + "\n");

        ConfigParts.Update update = update(files);

        assertNull(update.problem());
        assertEquals(Set.of(BuiltIn.MENU), update.write().keySet());
        assertEquals(List.of("menu.admin-access"), update.result().added());
        String written = update.write().get(BuiltIn.MENU);
        assertTrue(written.contains(own + "\n  access: menu\n"), written);
        assertEquals(menu, written.replace(own + "\n", ""));
    }

    @Test
    void keyOfConfigThatOnlyAPartMentionsStaysInConfig() {
        // A key the updater adds to config.yml goes there, not into a file of a part hung behind it.
        Map<String, String> files = BuiltIn.configFiles();
        String config = files.get(MAIN);
        List<String> lines = lines(config);
        YamlOutline outline = YamlOutline.of(lines);
        // The last section of config.yml: the files of the parts come right behind it.
        String section = outline.root().children.getLast().key;
        int[] last = range(outline, section);
        List<String> block = new ArrayList<>(lines.subList(last[0], last[1] + 1));
        lines.subList(last[0], last[1] + 1).clear();
        files.put(MAIN, String.join("\n", lines) + "\n");

        ConfigParts.Update update = update(files);

        assertNull(update.problem());
        assertEquals(Set.of(MAIN), update.write().keySet());
        assertEquals(List.of(section), update.result().added());
        assertTrue(update.write().get(MAIN).endsWith(String.join("\n", trimmed(block)) + "\n"));
    }

    // ------------------------------------------------- sections out of place

    @Test
    void sectionLeftInConfigByASplitCutOffHalfWayGoes() {
        Map<String, String> files = BuiltIn.configFiles();
        List<String> sounds = lines(BuiltIn.text(BuiltIn.SOUNDS));
        files.put(MAIN, files.get(MAIN) + "\n" + String.join("\n",
                sounds.subList(ConfigParts.headLength(sounds), sounds.size())) + "\n");

        ConfigParts.Update update = update(files);

        assertNull(update.problem());
        assertEquals(Map.of(MAIN, BuiltIn.text(MAIN)), update.write());
        assertEquals(List.of(), update.moved());
    }

    @Test
    void sectionsLeftInConfigSideBySideAtItsEndGo() {
        // The menu and the sounds copied back to the end of config.yml, one right after the other, with their own
        // files still there: both copies go, and they must not trip over each other on the way.
        Map<String, String> files = BuiltIn.configFiles();
        files.put(MAIN, files.get(MAIN) + "\n" + body(BuiltIn.MENU) + "\n" + body(BuiltIn.SOUNDS));

        ConfigParts.Update update = update(files);

        assertNull(update.problem());
        assertEquals(Map.of(MAIN, BuiltIn.text(MAIN)), update.write());
        assertEquals(List.of(), update.moved());
    }

    @Test
    void sectionsLeftInConfigSideBySideTakeNothingOfTheNextSectionWithThem() {
        // The same in the middle of config.yml, ahead of a section with values of the owner: those stay his.
        List<String> config = lines(BuiltIn.text(MAIN));
        YamlOutline outline = YamlOutline.of(config);
        for (String key : List.of("web-map.min-likes", "web-map.cam-players")) {
            YamlOutline.Node node = outline.node(key);
            String line = config.get(node.line);
            config.set(node.line, line.substring(0, node.valueStart)
                    + (key.endsWith("min-likes") ? "7" : "camera"));
        }
        String owners = String.join("\n", config) + "\n";
        config.addAll(outline.commentStart(outline.node("web-map")),
                lines(body(BuiltIn.MENU) + "\n" + body(BuiltIn.SOUNDS) + "\n"));
        Map<String, String> files = BuiltIn.configFiles();
        files.put(MAIN, String.join("\n", config) + "\n");

        ConfigParts.Update update = update(files);

        assertNull(update.problem());
        assertEquals(Map.of(MAIN, owners), update.write());
        assertEquals(List.of(), update.result().added());
        YamlConfiguration read = merged(apply(files, update));
        assertEquals(7, read.getInt("web-map.min-likes"));
        assertEquals("camera", read.getString("web-map.cam-players"));
    }

    @Test
    void sectionInTwoFilesWithDifferentValuesChangesNothing() {
        Map<String, String> files = BuiltIn.configFiles();
        List<String> sounds = lines(BuiltIn.text(BuiltIn.SOUNDS).replaceFirst("volume: 1.0", "volume: 0.3"));
        files.put(MAIN, files.get(MAIN) + "\n" + String.join("\n",
                sounds.subList(ConfigParts.headLength(sounds), sounds.size())) + "\n");

        ConfigParts.Update update = update(files);

        assertEquals(new ConfigParts.Problem(ConfigParts.Kind.TWO_FILES, BuiltIn.SOUNDS, "sounds", MAIN, null, false),
                update.problem());
        assertEquals(Map.of(), update.write());
        // Read is the section in its own file.
        assertEquals(1.0, merged(files).getDouble("sounds.start.volume"));
    }

    @Test
    void sectionInTheFileOfAnotherPartGoesIntoItsOwn() {
        Map<String, String> files = BuiltIn.configFiles();
        List<String> sounds = lines(files.remove(BuiltIn.SOUNDS));
        String body = String.join("\n", sounds.subList(ConfigParts.headLength(sounds), sounds.size()));
        files.put(BuiltIn.MENU, files.get(BuiltIn.MENU) + "\n" + body + "\n");

        ConfigParts.Update update = update(files);

        assertNull(update.problem());
        assertEquals(List.of(new ConfigParts.Moved("sounds", BuiltIn.MENU, BuiltIn.SOUNDS)), update.moved());
        assertEquals(BuiltIn.text(BuiltIn.SOUNDS), update.write().get(BuiltIn.SOUNDS));
        assertEquals(BuiltIn.text(BuiltIn.MENU), update.write().get(BuiltIn.MENU));
        assertFalse(update.write().containsKey(MAIN));
    }

    @Test
    void fileTheUpdaterCannotFollowIsNotSplitAndReadAsItIs() {
        // A document start: good YAML, but no file the updater dares to change.
        String old = "---\n" + BuiltIn.text(BEFORE_PARTS);

        ConfigParts.Update update = update(Map.of(MAIN, old));

        assertEquals(new ConfigParts.Problem(ConfigParts.Kind.LAYOUT, MAIN, "sounds", null, null, true),
                update.problem());
        assertEquals(Map.of(), update.write());
        // Until it can be split, the sections are read where they stand.
        YamlConfiguration read = merged(Map.of(MAIN, old));
        assertEquals("menu", read.getString("menu.access"));
        assertEquals("block.beacon.activate", read.getString("sounds.start.sound"));
    }

    @Test
    void lineEndingsAndByteOrderMarkOfEachFileStay() {
        Map<String, String> files = BuiltIn.configFiles();
        List<String> lines = lines(files.get(BuiltIn.MENU));
        YamlOutline outline = YamlOutline.of(lines);
        YamlOutline.Node node = outline.node("menu.admin-access");
        lines.subList(outline.commentStart(node), node.end + 1).clear();
        files.put(BuiltIn.MENU, "﻿" + String.join("\r\n", lines) + "\r\n");

        ConfigParts.Update update = update(files);

        assertNull(update.problem());
        assertEquals("﻿" + BuiltIn.text(BuiltIn.MENU).replace("\n", "\r\n"), update.write().get(BuiltIn.MENU));
    }

    // ---------------------------------------------------------------- reading

    @Test
    void sectionIsReadFromItsOwnFileAndElseWhereItStands() {
        Map<String, YamlConfiguration> files = new LinkedHashMap<>();
        files.put(MAIN, BuiltIn.yaml("language: en\nmenu:\n  access: both\nsounds:\n  start:\n    volume: 0.5\n"));
        files.put(BuiltIn.MENU, BuiltIn.yaml("menu:\n  access: command\nstorage: memory\n"));

        YamlConfiguration read = ConfigParts.merge(files);

        // Its own file wins.
        assertEquals("command", read.getString("menu.access"));
        // Without one, where it stands.
        assertEquals(0.5, read.getDouble("sounds.start.volume"));
        // In another file only where config.yml lacks it.
        assertEquals("memory", read.getString("storage"));
        assertEquals("en", read.getString("language"));
    }

    // ---------------------------------------------------------- the switches

    @Test
    void switchesOfAnOlderLanguageFileMakeTheFileAsTheJarHasItInTheirOrder() {
        String language = BuiltIn.text(LANGUAGE_BEFORE_PARTS);

        List<String> section = ConfigParts.sectionLines(language, Messages.SWITCHES);
        assertNotNull(section);
        String switches = ConfigParts.withSection(BuiltIn.text(BuiltIn.SWITCHES), Messages.SWITCHES, section);
        // Completed as the plugin does it: the comments that came along in English read in German.
        ConfigUpdater.Result result = ConfigUpdater.update(switches, BuiltIn.text(BuiltIn.SWITCHES), Set.of(),
                ConfigMigrations.SWITCHES);

        assertNull(result.failure());
        assertEquals(List.of(), result.added());
        assertEquals(BuiltIn.switchesInTheOldOrder(), result.text());
    }

    @Test
    void englishCommentsOfTheSwitchesReadInGerman() {
        // The comments stand in a file of a server in the words the jar had until the twenty-first tidying up,
        // which gave them a sentence each line - a file of then, with the English ones of before.
        String jar = BuiltIn.text(BuiltIn.SWITCHES);
        String text = BuiltIn.text(BuiltIn.SWITCHES_BEFORE_TWENTY_FIRST_TIDY_UP);
        String before = text;
        for (Map.Entry<List<String>, List<String>> comment : ConfigMigrations.GERMAN_SWITCH_COMMENTS.entrySet()) {
            before = before.replace(indented(comment.getValue()), indented(comment.getKey()));
        }
        assertFalse(before.equals(text), "the test no longer finds its lines");
        assertFalse(before.contains("# Die Hinweise"), "not every comment found");

        ConfigUpdater.Result result = ConfigUpdater.update(before, jar, Set.of(), ConfigMigrations.SWITCHES);

        assertNull(result.failure());
        assertEquals(text, result.text());
        assertFalse(ConfigUpdater.update(result.text(), jar, Set.of(), ConfigMigrations.SWITCHES).changed());
    }

    @Test
    void ownCommentOfTheSwitchesStays() {
        String jar = BuiltIn.text(BuiltIn.SWITCHES);
        String text = BuiltIn.text(BuiltIn.SWITCHES_BEFORE_TWENTY_FIRST_TIDY_UP);
        String own = "  # Meine Notiz\n  # always stand.\n  config-notes: true\n";
        String before = text;
        for (Map.Entry<List<String>, List<String>> comment : ConfigMigrations.GERMAN_SWITCH_COMMENTS.entrySet()) {
            before = before.replace(indented(comment.getValue()), indented(comment.getKey()));
        }
        before = before.replaceFirst("(?m)^  # The notes on settings.*\\n  # always stand\\.\\n  config-notes: true\\n",
                own);
        assertTrue(before.contains(own), "the test no longer finds its lines");

        ConfigUpdater.Result result = ConfigUpdater.update(before, jar, Set.of(), ConfigMigrations.SWITCHES);

        assertNull(result.failure());
        assertTrue(result.text().contains(own), result.text());
        assertTrue(result.text().contains("  # Die Hinweise des Updaters"), "the other one still reads anew");
    }

    @Test
    void commentOfTheUpdaterSwitchNoLongerSendsTheReaderBehindConfigUpdated() {
        // Since the twentieth tidying up the texts of the updater stand in the language file in the order they come,
        // config-updated among them: "daneben" holds for that order and for the one an older file keeps. In a file
        // of a server, in the words of then: the twenty-first gave the comment a sentence each line in the jar.
        String jar = BuiltIn.text(BuiltIn.SWITCHES);
        String text = BuiltIn.text(BuiltIn.SWITCHES_BEFORE_TWENTY_FIRST_TIDY_UP);
        String before = text.replace(indented(ConfigMigrations.UPDATER_SWITCH_COMMENT),
                indented(ConfigMigrations.UPDATER_SWITCH_COMMENT_BEFORE));
        assertFalse(before.equals(text), "the test no longer finds its lines");

        ConfigUpdater.Result result = ConfigUpdater.update(before, jar, Set.of(), ConfigMigrations.SWITCHES);

        assertNull(result.failure());
        assertEquals(text, result.text());

        // One the owner changed stays as it is.
        String own = before.replace("verschoben (config-updated und\n", "verschoben (config-updated und - meins\n");
        assertFalse(own.equals(before), "the test no longer finds its line");

        assertFalse(ConfigUpdater.update(own, jar, Set.of(), ConfigMigrations.SWITCHES).changed());
    }

    @Test
    void ownSwitchesOfAnOlderLanguageFileAreTakenOverAndCompleted() {
        String language = BuiltIn.text(LANGUAGE_BEFORE_PARTS)
                .replace("  battery-low: actionbar\n", "  battery-low: false\n")
                .replace("  afk-ended: true\n", "");

        String switches = ConfigParts.withSection(BuiltIn.text(BuiltIn.SWITCHES), Messages.SWITCHES,
                ConfigParts.sectionLines(language, Messages.SWITCHES));
        ConfigUpdater.Result result = ConfigUpdater.update(switches, BuiltIn.text(BuiltIn.SWITCHES), Set.of(),
                ConfigMigrations.SWITCHES);

        assertNull(result.failure());
        assertEquals(List.of("message-settings.afk-ended"), result.added());
        YamlConfiguration read = BuiltIn.yaml(result.text());
        assertEquals(false, read.get("message-settings.battery-low"));
        assertTrue(read.getBoolean("message-settings.afk-ended"));
    }

    @Test
    void englishFileLosesItsSwitchesOnceTheyHaveAFileOfTheirOwn() {
        String old = BuiltIn.text(LANGUAGE_BEFORE_PARTS);
        List<ConfigUpdater.Migration> migrations = new ArrayList<>(ConfigMigrations.LANGUAGE);
        migrations.add(ConfigMigrations.SWITCHES_MOVED_OUT);

        ConfigUpdater.Result result = ConfigUpdater.update(old, BuiltIn.text(BuiltIn.LANGUAGE), Set.of(), migrations);

        assertNull(result.failure());
        assertEquals(List.of(Messages.SWITCHES), result.removed());
        YamlConfiguration before = BuiltIn.yaml(old);
        YamlConfiguration after = BuiltIn.yaml(result.text());
        assertFalse(after.contains(Messages.SWITCHES));
        // Of the texts only two say anew what they said out of the box: since the eighteenth tidying up stats-usage
        // names stats player ahead of stats reset, and the empty page of the public spots names no right-click.
        assertEquals(Map.of("messages.stats-usage", ConfigMigrations.STATS_USAGE,
                "messages.menu-spots-empty-public-lore", ConfigMigrations.EMPTY_PUBLIC_LORE), result.values().entrySet()
                .stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey,
                        entry -> entry.getValue().stream().map(value -> value.replace("\"", "").replace("\\n", "\n"))
                                .toList())));
        for (String path : before.getKeys(true)) {
            if (!path.startsWith(Messages.SWITCHES) && !before.isConfigurationSection(path)
                    && !result.values().containsKey(path)) {
                assertEquals(before.get(path), after.get(path), path);
            }
        }
        // The comment about the switches went with them, the one about the names of the items stays at the end.
        assertFalse(result.text().contains("# Switch single messages on and off"));
        assertTrue(result.text().endsWith("#     ender_eye: \"eye of ender\"\n"));
    }

    @Test
    void switchesOfALanguageNotInUseAreTakenOutAndNothingElse() {
        // A translation with a few texts and the switches, as a copy of an older English file has them.
        String old = "messages:\n  afk-ended: \"&cInaktiv.\"\n\n# Schalter\nmessage-settings:\n  afk-ended: false\n";

        ConfigUpdater.Result result = ConfigUpdater.without(old, Messages.SWITCHES);

        assertNull(result.failure());
        assertEquals(List.of(Messages.SWITCHES), result.removed());
        assertEquals("messages:\n  afk-ended: \"&cInaktiv.\"\n", result.text());
        // Without them, nothing to do.
        assertFalse(ConfigUpdater.without(result.text(), Messages.SWITCHES).changed());
    }

    @Test
    void switchesOfALanguageFileTheUpdaterCannotFollowStay() {
        String old = "---\nmessage-settings:\n  afk-ended: false\n";

        ConfigUpdater.Result result = ConfigUpdater.without(old, Messages.SWITCHES);

        assertFalse(result.changed());
        assertEquals(ConfigUpdater.Result.LAYOUT, result.failure());
        assertNull(ConfigParts.sectionLines(old, Messages.SWITCHES));
    }

    // ------------------------------------------------------ the built-in files

    @Test
    void commentsThatAreRewordedReadAsTheJarHadThemAndHasThemNow() {
        String old = BuiltIn.text(BEFORE_PARTS);
        // A file of before keeps its German comments: the words of now are those the jar had last in German.
        String now = BuiltIn.text(BuiltIn.CONFIG_BEFORE_TRANSLATION) + BuiltIn.text(BuiltIn.MENU_BEFORE_TRANSLATION);
        for (Map.Entry<String, String> comment : ConfigMigrations.IN_PARTS_COMMENTS.entrySet()) {
            assertTrue(lines(old).stream().anyMatch(line -> line.strip().equals(comment.getKey())), comment.getKey());
            assertTrue(lines(now).stream().anyMatch(line -> line.strip().equals(comment.getValue())),
                    comment.getValue());
        }
    }

    @Test
    void eachFileOfAPartHoldsItsSectionAlone() {
        for (Map.Entry<String, String> part : ConfigParts.PARTS.entrySet()) {
            assertEquals(Set.of(part.getKey()), BuiltIn.yaml(BuiltIn.text(part.getValue())).getKeys(false),
                    part.getValue());
            assertFalse(BuiltIn.yaml(BuiltIn.text(MAIN)).contains(part.getKey()), part.getKey() + " in config.yml");
        }
        assertEquals(Set.of(Messages.SWITCHES), BuiltIn.yaml(BuiltIn.text(BuiltIn.SWITCHES)).getKeys(false));
        assertFalse(BuiltIn.yaml(BuiltIn.text(BuiltIn.LANGUAGE)).contains(Messages.SWITCHES));
    }

    @Test
    void tableOfContentsNamesEverySectionAndEveryFile() {
        List<String> lines = lines(BuiltIn.text(MAIN));
        int start = lines.indexOf(ConfigParts.TABLE_OF_CONTENTS);
        assertTrue(start >= 0, "config.yml has no table of contents");
        Set<String> named = new LinkedHashSet<>();
        Set<String> files = new LinkedHashSet<>();
        Pattern entry = Pattern.compile("^# {3}(.+?)\\s+\\.+\\s+(.+)$");
        for (int i = start + 1; i < lines.size() && lines.get(i).startsWith("#"); i++) {
            Matcher matcher = entry.matcher(lines.get(i));
            if (!matcher.matches()) {
                continue;
            }
            if (matcher.group(1).endsWith(".yml")) {
                files.add(matcher.group(1));
            } else {
                named.addAll(Arrays.asList(matcher.group(2).split(",\\s*")));
            }
        }
        Set<String> sections = new LinkedHashSet<>(BuiltIn.yaml(BuiltIn.text(MAIN)).getKeys(false));
        sections.remove(ConfigUpdater.VERSION_KEY);

        assertEquals(new java.util.TreeSet<>(sections), new java.util.TreeSet<>(named));
        // And the sections stand in the order the table of contents names them.
        assertEquals(new ArrayList<>(named), new ArrayList<>(sections));
        for (String file : files) {
            assertNotNull(BuiltIn.text(file), file);
        }
        Set<String> expectedFiles = new LinkedHashSet<>(ConfigParts.PARTS.values());
        expectedFiles.add(BuiltIn.SWITCHES);
        expectedFiles.add(BuiltIn.LANGUAGE);
        assertEquals(expectedFiles, files);
    }

    // ---------------------------------------------------------------- helpers

    /** Lines of a comment as they stand in the section of the switches, each line indented and ending in \n. */
    private static String indented(List<String> lines) {
        StringBuilder text = new StringBuilder();
        for (String line : lines) {
            text.append("  ").append(line).append('\n');
        }
        return text.toString();
    }

    private static ConfigParts.Update update(Map<String, String> texts) {
        return ConfigParts.update(texts, BuiltIn.configFiles(), CamSettings.UNLISTED_KEYS, ConfigMigrations.CONFIG);
    }

    /** The files after an update has been written. */
    private static Map<String, String> apply(Map<String, String> texts, ConfigParts.Update update) {
        Map<String, String> files = new LinkedHashMap<>(texts);
        files.putAll(update.write());
        return files;
    }

    /** The files read as the plugin reads them. */
    private static YamlConfiguration merged(Map<String, String> texts) {
        Map<String, YamlConfiguration> files = new LinkedHashMap<>();
        for (String name : ConfigParts.files()) {
            if (texts.containsKey(name)) {
                files.put(name, BuiltIn.yaml(texts.get(name)));
            }
        }
        return ConfigParts.merge(files);
    }

    private static void assertSameValues(YamlConfiguration expected, YamlConfiguration actual, String except) {
        Set<String> expectedKeys = new LinkedHashSet<>(expected.getKeys(true));
        Set<String> actualKeys = new LinkedHashSet<>(actual.getKeys(true));
        assertEquals(new java.util.TreeSet<>(expectedKeys), new java.util.TreeSet<>(actualKeys));
        for (String path : expectedKeys) {
            if (!path.equals(except) && !expected.isConfigurationSection(path)) {
                assertEquals(expected.get(path), actual.get(path), path);
            }
        }
    }

    /** The head of a file of the jar, the lines above the description of its section, joined. */
    private static String head(String file) {
        List<String> lines = lines(BuiltIn.text(file));
        return String.join("\n", lines.subList(0, ConfigParts.headLength(lines))) + "\n";
    }

    /** A file of a part of the jar without its head: its section with the description, as it would be copied. */
    private static String body(String file) {
        List<String> lines = lines(BuiltIn.text(file));
        return String.join("\n", lines.subList(ConfigParts.headLength(lines), lines.size())) + "\n";
    }

    /** The lines of a section at the top of a file, see {@link #range}, without blank lines at the end. */
    private static String block(List<String> lines, YamlOutline outline, String section) {
        int[] range = range(outline, section);
        return String.join("\n", trimmed(lines.subList(range[0], range[1] + 1))) + "\n";
    }

    /** From the description of a section down to the description of the next one. */
    private static int[] range(YamlOutline outline, String section) {
        List<YamlOutline.Node> sections = outline.root().children;
        YamlOutline.Node node = outline.node(section);
        int index = sections.indexOf(node);
        int to = index + 1 < sections.size() ? outline.commentStart(sections.get(index + 1)) - 1
                : outline.lines().size() - 1;
        return new int[]{outline.commentStart(node), to};
    }

    private static List<String> trimmed(List<String> lines) {
        List<String> copy = new ArrayList<>(lines);
        while (!copy.isEmpty() && copy.getLast().isBlank()) {
            copy.removeLast();
        }
        return copy;
    }

    /** A config.yml with the table of contents of the jar put in, above the description of the version. */
    private static String withTableOfContents(String text) {
        List<String> model = lines(BuiltIn.text(MAIN));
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
        return String.join("\n", lines) + "\n";
    }

    /** A text with the comments put in their new words, see {@link ConfigMigrations#IN_PARTS_COMMENTS}. */
    private static String reworded(String text) {
        List<String> lines = lines(text);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String now = ConfigMigrations.IN_PARTS_COMMENTS.get(line.strip());
            if (now != null) {
                lines.set(i, line.substring(0, line.indexOf('#')) + now);
            }
        }
        return String.join("\n", lines) + "\n";
    }

    private static int count(String text, String line) {
        return (int) lines(text).stream().filter(line::equals).count();
    }

    private static List<String> lines(String text) {
        List<String> lines = new ArrayList<>(Arrays.asList(text.split("\n", -1)));
        if (!lines.isEmpty() && lines.getLast().isEmpty()) {
            lines.removeLast();
        }
        return lines;
    }
}
