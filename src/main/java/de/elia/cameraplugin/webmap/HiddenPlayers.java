package de.elia.cameraplugin.webmap;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The players a link has taken off a web map, see
 * {@link MapLink#hidePlayers}: the link gives back only these, and leaves
 * alone whom the map hid for a reason of its own.
 *
 * <p>BlueMap keeps whom it hides in a file of its own, over a restart. A
 * crash in the middle of camera mode would leave the player off it for
 * good, with nobody left who knows why. So for BlueMap the list is kept in
 * a file as well: written before the map hides anybody, and after it shows
 * the player again - whatever state the crash catches, whoever BlueMap may be
 * hiding for the plugin is in it. Started again, the plugin gives back
 * everybody in it who is not in camera mode. Dynmap and squaremap forget
 * what the plugin asked of them at a restart, and their lists stay in
 * memory.</p>
 */
final class HiddenPlayers {

    /** Where the list is kept, or {@code null} for memory only. */
    private final Path file;
    /** Says what went wrong with the file, once. */
    private final Consumer<String> problem;
    /** The ids, each with the name the map may go by, in the order they came. */
    private final Map<UUID, String> players = new LinkedHashMap<>();
    private boolean problemReported;

    /** A list in memory only. */
    HiddenPlayers() {
        this(null, text -> {
        });
    }

    /**
     * A list kept in this file, read from it right away.
     *
     * @param problem told, once, when the file cannot be read or written
     */
    HiddenPlayers(Path file, Consumer<String> problem) {
        this.file = file;
        this.problem = problem;
        if (file != null) {
            read();
        }
    }

    boolean isEmpty() {
        return players.isEmpty();
    }

    boolean contains(UUID id) {
        return players.containsKey(id);
    }

    /** The ids in the list, as a copy. */
    Set<UUID> ids() {
        return Set.copyOf(players.keySet());
    }

    /** The name the player went by when taken off, for a map that goes by names. */
    String name(UUID id) {
        return players.get(id);
    }

    void add(UUID id, String name) {
        if (!name.equals(players.put(id, name))) {
            write();
        }
    }

    void remove(UUID id) {
        if (players.remove(id) != null) {
            write();
        }
    }

    /** One id a line; a name, which only Dynmap needs, does not go into the file. */
    private void read() {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String text = line.trim();
                if (text.isEmpty() || text.startsWith("#")) {
                    continue;
                }
                try {
                    players.put(UUID.fromString(text), "");
                } catch (IllegalArgumentException notAnId) {
                    // A line somebody wrote by hand: it hides nobody.
                }
            }
        } catch (IOException ex) {
            report("could not be read: " + ex);
        }
    }

    /**
     * Writes the list anew, or deletes the file once it is empty. Through a
     * second file moved into its place, so a crash in the middle leaves the
     * old list or the new one, never half of one.
     */
    private void write() {
        if (file == null) {
            return;
        }
        try {
            if (players.isEmpty()) {
                Files.deleteIfExists(file);
                return;
            }
            List<String> lines = new ArrayList<>();
            lines.add("# Players CamFly took off BlueMap for camera mode, given back once it ends. Do not edit.");
            for (UUID id : players.keySet()) {
                lines.add(id.toString());
            }
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(temp, lines, StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            report("could not be written: " + ex);
        }
    }

    private void report(String text) {
        if (!problemReported) {
            problemReported = true;
            problem.accept("The file " + file + " " + text);
        }
    }
}
