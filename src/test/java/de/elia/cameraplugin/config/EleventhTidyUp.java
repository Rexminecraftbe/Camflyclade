package de.elia.cameraplugin.config;

import de.elia.cameraplugin.session.CameraModeSettings;
import de.elia.cameraplugin.start.CamSafetySettings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the eleventh tidying up does to a file as the jar had it before, see
 * {@code ConfigMigrations#inOrder}, for the tests that look at such a file
 * line by line: the keys it takes out of their old places, and the ones it
 * writes at the new places, as the jar has them.
 */
final class EleventhTidyUp {

    private EleventhTidyUp() {
    }

    /**
     * Where a file of before has what the eleventh tidying up moves: the keys
     * of what the others see of a camera player in {@code camera-mode} - those
     * of the name by their section - and the effects he may start with.
     */
    static List<String> oldPlaces() {
        Set<String> places = new LinkedHashSet<>();
        for (String key : CameraModeSettings.APPEARANCE_KEYS) {
            places.add(CameraModeSettings.OLD_APPEARANCE + "." + key.split("\\.")[0]);
        }
        places.add(CamSafetySettings.OLD_START_WITH_EFFECTS);
        return new ArrayList<>(places);
    }

    /**
     * What it moves in a file of before, under the same names: each key of
     * what the others see of a camera player that the file has in
     * {@code camera-mode}, into {@code appearance}, and the effects he may
     * start with into {@code cam-safety}. A key the file has under an older
     * name moves there straight from that name instead.
     */
    static Map<String, String> renamed(String text) {
        org.bukkit.configuration.file.YamlConfiguration before = BuiltIn.yaml(text);
        Map<String, String> renamed = new java.util.LinkedHashMap<>();
        for (String key : CameraModeSettings.APPEARANCE_KEYS) {
            if (before.contains(CameraModeSettings.OLD_APPEARANCE + "." + key)) {
                renamed.put(CameraModeSettings.OLD_APPEARANCE + "." + key, CameraModeSettings.APPEARANCE + "." + key);
            }
        }
        if (before.contains(CamSafetySettings.OLD_START_WITH_EFFECTS)) {
            renamed.put(CamSafetySettings.OLD_START_WITH_EFFECTS, CamSafetySettings.START_WITH_EFFECTS);
        }
        assertTrue(!renamed.isEmpty(), "nothing of the eleventh tidying up in the file");
        return renamed;
    }

    /**
     * What a file says, with what the eleventh tidying up moves under its new
     * name: the values the file has after the update.
     */
    static org.bukkit.configuration.file.YamlConfiguration moved(String text) {
        org.bukkit.configuration.file.YamlConfiguration config = BuiltIn.yaml(text);
        for (Map.Entry<String, String> moved : renamed(text).entrySet()) {
            config.set(moved.getValue(), config.get(moved.getKey()));
            config.set(moved.getKey(), null);
        }
        // A section left empty goes, as the update takes it out.
        for (String place : oldPlaces()) {
            if (config.isConfigurationSection(place) && config.getConfigurationSection(place).getKeys(false).isEmpty()) {
                config.set(place, null);
            }
        }
        return config;
    }

    /** Where it puts them: the section {@code appearance}, whole, and the effects in {@code cam-safety}. */
    static List<String> newPlaces() {
        return List.of(CameraModeSettings.APPEARANCE, CamSafetySettings.START_WITH_EFFECTS);
    }

    /**
     * A text without these keys - each with its comment and everything below
     * it - and without blank lines: to compare what else the text holds,
     * where the keys stood before and stand now.
     */
    static String without(String text, List<String> paths) {
        List<String> lines = lines(text);
        for (String path : paths) {
            YamlOutline outline = YamlOutline.of(lines);
            YamlOutline.Node node = outline.node(path);
            if (node != null) {
                lines.subList(outline.commentStart(node), node.end + 1).clear();
            }
        }
        lines.removeIf(String::isBlank);
        return String.join("\n", lines) + "\n";
    }

    /** The lines of a key: its comment, its own line and everything below it - asserted to be there. */
    static List<String> block(String text, String path) {
        List<String> lines = lines(text);
        YamlOutline outline = YamlOutline.of(lines);
        YamlOutline.Node node = outline.node(path);
        assertTrue(node != null, "not in the file: " + path);
        return new ArrayList<>(lines.subList(outline.commentStart(node), node.end + 1));
    }

    /** The key that stands right before this one in its section, or {@code null} for the first. */
    static String keyBefore(String text, String path) {
        YamlOutline outline = YamlOutline.of(lines(text));
        YamlOutline.Node node = outline.node(path);
        assertTrue(node != null, "not in the file: " + path);
        List<YamlOutline.Node> siblings = node.parent.children;
        int index = siblings.indexOf(node);
        return index == 0 ? null : siblings.get(index - 1).path;
    }

    /** A text with the comments put in new words, as {@code ConfigUpdater#rewordComment} does. */
    static String reworded(String text, Map<String, String> comments) {
        List<String> lines = lines(text);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String now = comments.get(line.strip());
            if (now != null && line.strip().startsWith("#")) {
                lines.set(i, line.substring(0, line.indexOf('#')) + now);
            }
        }
        return String.join("\n", lines) + "\n";
    }

    private static List<String> lines(String text) {
        List<String> lines = new ArrayList<>(Arrays.asList(text.split("\n", -1)));
        if (!lines.isEmpty() && lines.getLast().isEmpty()) {
            lines.removeLast();
        }
        return lines;
    }
}
