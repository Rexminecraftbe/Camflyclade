package de.elia.cameraplugin.config;

import de.elia.cameraplugin.session.CameraModeSettings;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * What the fifteenth tidying up does to a file as the jar had it before, see
 * {@code ConfigMigrations#eachInItsGroup}, for the tests that look at such a
 * file: the one key it moves, whether mobs look at a camera player, from
 * {@code camera-mode} to the end of {@code appearance}. Every file of before
 * has it in {@code camera-mode}, those of before the eleventh tidying up as
 * well - the rest of the fifteenth tidying up is the order of the jar, which
 * no update brings to a file.
 */
final class FifteenthTidyUp {

    private FifteenthTidyUp() {
    }

    /** What it moves in a file that has the key where it stood until then. */
    static final Map<String, String> RENAMED = Map.of(CameraModeSettings.OLD_MOBS_LOOK, CameraModeSettings.MOBS_LOOK);

    /** What it moves in a file of before: the key of the mobs, where the file has it. */
    static Map<String, String> renamed(String text) {
        return BuiltIn.yaml(text).contains(CameraModeSettings.OLD_MOBS_LOOK) ? RENAMED : Map.of();
    }

    /** These renames of an older tidying up, and what the fifteenth moves in this file. */
    static Map<String, String> with(Map<String, String> renamed, String text) {
        Map<String, String> all = new LinkedHashMap<>(renamed);
        all.putAll(renamed(text));
        return all;
    }

    /** These places of what an older tidying up moves, and the one of before of the key of the mobs. */
    static List<String> withOldPlace(List<String> places) {
        List<String> all = new ArrayList<>(places);
        all.add(CameraModeSettings.OLD_MOBS_LOOK);
        return all;
    }

    /** What a file says, with the key of the mobs under its new name: the values the file has after the update. */
    static YamlConfiguration moved(YamlConfiguration config) {
        if (config.contains(CameraModeSettings.OLD_MOBS_LOOK)) {
            config.set(CameraModeSettings.MOBS_LOOK, config.get(CameraModeSettings.OLD_MOBS_LOOK));
            config.set(CameraModeSettings.OLD_MOBS_LOOK, null);
        }
        return config;
    }

    /**
     * Asserts that the updated file is the expected one but for the key of
     * the mobs: gone from {@code camera-mode}, and at the end of
     * {@code appearance} as the jar has it there, right after the name - and
     * no gap of two blank lines where it went or where it came.
     *
     * @param expected the file as it is to read with the key still at its old place
     * @param actual   the file after the update
     */
    static void assertMoved(String expected, String actual) {
        assertEquals(EleventhTidyUp.without(expected, List.of(CameraModeSettings.OLD_MOBS_LOOK)),
                EleventhTidyUp.without(actual, List.of(CameraModeSettings.MOBS_LOOK)));
        assertEquals(EleventhTidyUp.block(BuiltIn.text(BuiltIn.CONFIG), CameraModeSettings.MOBS_LOOK),
                EleventhTidyUp.block(actual, CameraModeSettings.MOBS_LOOK));
        assertEquals(CameraModeSettings.APPEARANCE + ".name",
                EleventhTidyUp.keyBefore(actual, CameraModeSettings.MOBS_LOOK));
        assertFalse(BuiltIn.yaml(actual).contains(CameraModeSettings.OLD_MOBS_LOOK), "still in camera-mode");
        assertFalse(actual.contains("\n\n\n"), "two blank lines in a row");
    }
}
