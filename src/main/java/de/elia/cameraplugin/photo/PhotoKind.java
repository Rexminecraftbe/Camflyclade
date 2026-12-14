package de.elia.cameraplugin.photo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What photo mode can take out of the picture, each player for himself:
 * {@code /cam photo players}, {@code bodies}, {@code mobs} and {@code items}
 * switch one of them on and off, and so do the buttons of its page in
 * {@code /cam menu}. Who picked nothing has everything hidden, as photo mode
 * always did.
 */
public enum PhotoKind {

    /** The other players, with the names, particles and outlines of those in camera mode. */
    PLAYERS("players"),
    /** The bodies of camera mode, his own among them, with their names and hearts. */
    BODIES("bodies"),
    /** The mobs and animals. */
    MOBS("mobs"),
    /** The items lying about and the experience orbs. */
    ITEMS("items");

    private final String word;

    PhotoKind(String word) {
        this.word = word;
    }

    /** Its word, in the command, in the file of the player and in the keys of the language file. */
    public String word() {
        return word;
    }

    /** The kind of a word, whatever its capitals, or {@code null} for none. */
    public static PhotoKind byWord(String word) {
        if (word == null) {
            return null;
        }
        String lower = word.trim().toLowerCase(Locale.ROOT);
        for (PhotoKind kind : values()) {
            if (kind.word.equals(lower)) {
                return kind;
            }
        }
        return null;
    }

    /** The words of every kind, in their order, for the command. */
    public static List<String> words() {
        List<String> words = new ArrayList<>();
        for (PhotoKind kind : values()) {
            words.add(kind.word);
        }
        return words;
    }

    /** What a player who picked nothing has hidden: everything. */
    public static Set<PhotoKind> all() {
        return Collections.unmodifiableSet(EnumSet.allOf(PhotoKind.class));
    }

    /** The kinds of some words; a word that names none is left out. */
    public static Set<PhotoKind> read(Collection<String> words) {
        EnumSet<PhotoKind> kinds = EnumSet.noneOf(PhotoKind.class);
        for (String word : words) {
            PhotoKind kind = byWord(word);
            if (kind != null) {
                kinds.add(kind);
            }
        }
        return kinds;
    }

    /** The words of some kinds, in the order of the kinds, as {@link #read} reads them back. */
    public static List<String> words(Collection<PhotoKind> kinds) {
        List<String> words = new ArrayList<>();
        for (PhotoKind kind : values()) {
            if (kinds.contains(kind)) {
                words.add(kind.word);
            }
        }
        return words;
    }
}
