package de.elia.cameraplugin.config;

import de.elia.cameraplugin.menu.MenuButton;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** The files built into the jar, and YAML read the way Bukkit reads it, for the tests. */
final class BuiltIn {

    static final String CONFIG = "config.yml";
    static final String MENU = "menu.yml";
    static final String SOUNDS = "sounds.yml";
    static final String SWITCHES = "message-settings.yml";
    static final String LANGUAGE = "lang/en.yml";

    /**
     * message-settings.yml as the jar had it before the twenty-first tidying
     * up, which gave its comments a sentence each line, a value each line: the
     * words that the comments of config-notes and config-updated get in a
     * file of a server, see ConfigMigrations.SWITCHES.
     */
    static final String SWITCHES_BEFORE_TWENTY_FIRST_TIDY_UP = "message-settings-before-twenty-first-tidy-up.yml";

    private BuiltIn() {
    }

    /**
     * A file of src/main/resources, as the jar has it, with its lines ending in
     * \n: a checkout on Windows gives the files \r\n, and the tests that edit
     * them look for their lines by \n. That the updater copes with \r\n is
     * tested on its own in ConfigUpdaterTest.
     */
    static String text(String path) {
        try (InputStream in = BuiltIn.class.getResourceAsStream("/" + path)) {
            if (in == null) {
                throw new IllegalStateException("not in the jar: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /**
     * message-settings.yml as a server gets it out of the switches of a file
     * from before the parts (lang-before-parts.yml): as the jar has it,
     * comments and all, but each switch where that file had it - an update
     * does not sort a file anew. Since then the jar has enabled at the top
     * and a few switches moved to their place in the order of the alphabet.
     * The comments that came along in English read as ConfigMigrations.SWITCHES
     * words them, as the jar had them until the twenty-first tidying up.
     */
    static String switchesInTheOldOrder() {
        String jar = text(SWITCHES);
        String head = "\nmessage-settings:\n";
        int start = jar.indexOf(head);
        if (start < 0) {
            throw new IllegalStateException("no message-settings in " + SWITCHES);
        }
        start += head.length();
        // Each switch with the lines of its comment above it, in the words the update gives them.
        String then = text(SWITCHES_BEFORE_TWENTY_FIRST_TIDY_UP);
        java.util.Map<String, String> entries = new java.util.LinkedHashMap<>();
        StringBuilder entry = new StringBuilder();
        for (String line : then.substring(then.indexOf(head) + head.length()).split("\n")) {
            entry.append(line).append('\n');
            if (!line.startsWith("  #")) {
                entries.put(switchKey(line, SWITCHES), entry.toString());
                entry.setLength(0);
            }
        }
        // In the order of the old file, whose section reaches to its end.
        String old = text("lang-before-parts.yml");
        StringBuilder switches = new StringBuilder(jar.substring(0, start));
        for (String line : old.substring(old.indexOf(head) + head.length()).split("\n")) {
            if (!line.startsWith("  #")) {
                String key = switchKey(line, "lang-before-parts.yml");
                String moved = entries.remove(key);
                if (moved == null) {
                    throw new IllegalStateException(key + " is not in " + SWITCHES);
                }
                switches.append(moved);
            }
        }
        if (!entries.isEmpty() || entry.length() > 0) {
            throw new IllegalStateException("not in lang-before-parts.yml: " + entries.keySet() + entry);
        }
        return switches.toString();
    }

    /** The key of a line of the switches, which is nothing but key: value. */
    private static String switchKey(String line, String file) {
        java.util.regex.Matcher key = java.util.regex.Pattern.compile("^ {2}([a-z0-9-]+): \\S+$").matcher(line);
        if (!key.matches()) {
            throw new IllegalStateException("not a switch in " + file + ": " + line);
        }
        return key.group(1);
    }

    /** config.yml and the files of its parts, by their names, as the jar has them. */
    static java.util.Map<String, String> configFiles() {
        java.util.Map<String, String> files = new java.util.LinkedHashMap<>();
        for (String name : ConfigParts.files()) {
            files.put(name, text(name));
        }
        return files;
    }

    /**
     * config.yml and the files of its parts as one, the way the updater sees
     * them, see {@link ConfigParts#update}: what config.yml was before the
     * menu and the sounds got files of their own.
     */
    static String config() {
        return ConfigParts.builtInWhole(configFiles());
    }

    /** A text read as Bukkit reads a config file; a text it cannot read fails the test. */
    static YamlConfiguration yaml(String text) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(text);
        } catch (InvalidConfigurationException ex) {
            throw new AssertionError("not readable as YAML: " + ex.getMessage(), ex);
        }
        return config;
    }

    /**
     * The defaults of now as a file of before the seventeenth tidying up has
     * them: back, resume, spots and follow at their slots of then, which the
     * file keeps - an update changes no value the file has.
     */
    static YamlConfiguration withOldMenuSlots(YamlConfiguration config) {
        for (MenuButton button : MenuButton.values()) {
            if (button.oldDefaultSlot() >= 0) {
                config.set(ConfigMigrations.menuSlot(button), button.oldDefaultSlot());
            }
        }
        return config;
    }
}
