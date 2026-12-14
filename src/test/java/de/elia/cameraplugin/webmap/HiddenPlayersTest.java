package de.elia.cameraplugin.webmap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link HiddenPlayers}: whom the plugin took off BlueMap, kept in a file so
 * a crash in the middle of camera mode does not leave anybody off the map
 * for good.
 */
class HiddenPlayersTest {

    private static final UUID FIRST = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @TempDir
    Path folder;

    private Path file() {
        return folder.resolve("playerdata").resolve("web-map-hidden.txt");
    }

    @Test
    void listComesBackFromTheFileAfterARestart() {
        HiddenPlayers before = new HiddenPlayers(file(), text -> {
        });
        before.add(FIRST, "Alex");
        before.add(SECOND, "Sam");

        HiddenPlayers after = new HiddenPlayers(file(), text -> {
        });
        assertEquals(Set.of(FIRST, SECOND), after.ids());
        assertTrue(after.contains(FIRST));
        // Only Dynmap goes by names, and it forgets all at a restart.
        assertEquals("", after.name(FIRST));
    }

    @Test
    void fileGoesOnceTheLastPlayerIsBack() {
        HiddenPlayers players = new HiddenPlayers(file(), text -> {
        });
        players.add(FIRST, "Alex");
        assertTrue(Files.isRegularFile(file()));

        players.remove(FIRST);
        assertTrue(players.isEmpty());
        assertFalse(Files.exists(file()));
        assertFalse(Files.exists(file().resolveSibling("web-map-hidden.txt.tmp")));
    }

    @Test
    void fileHoldsOneIdALineUnderAComment() throws IOException {
        HiddenPlayers players = new HiddenPlayers(file(), text -> {
        });
        players.add(FIRST, "Alex");
        players.add(SECOND, "Sam");

        List<String> lines = Files.readAllLines(file(), StandardCharsets.UTF_8);
        assertEquals(3, lines.size());
        assertTrue(lines.get(0).startsWith("#"));
        assertEquals(List.of(FIRST.toString(), SECOND.toString()), lines.subList(1, 3));
    }

    @Test
    void linesThatAreNoIdHideNobody() throws IOException {
        Files.createDirectories(file().getParent());
        Files.write(file(), List.of("# a comment", "", "  " + FIRST + "  ", "Alex", "not-an-id"),
                StandardCharsets.UTF_8);

        HiddenPlayers players = new HiddenPlayers(file(), text -> {
        });
        assertEquals(Set.of(FIRST), players.ids());
    }

    @Test
    void listInMemoryWritesNoFile() {
        HiddenPlayers players = new HiddenPlayers();
        players.add(FIRST, "Alex");
        assertEquals("Alex", players.name(FIRST));
        assertFalse(Files.exists(file()));

        players.remove(FIRST);
        assertTrue(players.isEmpty());
    }

    @Test
    void problemWithTheFileIsToldOnce() throws IOException {
        // A file where the folder should be: nothing can be written below it.
        Files.writeString(folder.resolve("playerdata"), "in the way");
        List<String> problems = new ArrayList<>();
        HiddenPlayers players = new HiddenPlayers(file(), problems::add);

        players.add(FIRST, "Alex");
        players.add(SECOND, "Sam");
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("could not be written"), problems.get(0));
        // The list still holds them, so the plugin gives them back while it runs.
        assertEquals(Set.of(FIRST, SECOND), players.ids());
    }
}
