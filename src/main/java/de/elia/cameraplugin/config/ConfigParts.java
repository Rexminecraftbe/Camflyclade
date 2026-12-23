package de.elia.cameraplugin.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The config file in parts: {@code config.yml}, and next to it a file of its
 * own for each of the sections that are long and hang together with little
 * else - the menu and the sounds.
 *
 * <p>For everything that reads the settings, and for {@link ConfigUpdater},
 * the files are still one: {@link #merge} lays the sections of the files next
 * to config.yml into it, and {@link #update} hangs their texts behind the one
 * of config.yml, completes the whole as one file and hands each file its part
 * of it back. So every path stays as it was - {@code menu.buttons.back} is
 * {@code menu.buttons.back} in menu.yml as well - and every
 * {@link ConfigUpdater.Migration} keeps working across the sections, also one
 * that reads {@code menu.access} to set a switch in another section.</p>
 *
 * <p>Each section at the top of the files has one file it belongs in, its
 * {@link #home}. A section that stands in another file is moved into its own
 * one by the next update: that is how a config.yml from before there were
 * the files next to it is split, with every value and every comment of the
 * owner. Each file of a part keeps the comment at its top, its head, which
 * belongs to the file and not to the section.</p>
 */
final class ConfigParts {

    /** The main file, which holds every section that has no file of its own. */
    static final String MAIN = "config.yml";

    /**
     * The {@code config-version} from which on the menu and the sounds have
     * files of their own, and config.yml starts with its table of contents.
     */
    static final int IN_PARTS = 4;

    /** The first line of the table of contents at the top of config.yml, see {@link ConfigUpdater#addComment}. */
    static final String TABLE_OF_CONTENTS = "# Contents - use Ctrl+F to search for the name:";

    /** The sections with a file of their own, and that file - in the order the files are hung behind config.yml. */
    static final Map<String, String> PARTS = parts();

    private static Map<String, String> parts() {
        Map<String, String> parts = new LinkedHashMap<>();
        parts.put("menu", "menu.yml");
        parts.put("sounds", "sounds.yml");
        return java.util.Collections.unmodifiableMap(parts);
    }

    private ConfigParts() {
    }

    /** Every file of the config: config.yml first, then the files of the parts. */
    static List<String> files() {
        List<String> files = new ArrayList<>();
        files.add(MAIN);
        files.addAll(PARTS.values());
        return files;
    }

    /** The file a section at the top of the config belongs in. */
    static String home(String section) {
        return PARTS.getOrDefault(section, MAIN);
    }

    // ---------------------------------------------------------------- reading

    /**
     * Lays the sections of the files of the parts into config.yml, the way
     * the plugin reads them. A section is read from its own file wherever it
     * stands there; only where that lacks it, from another one that has it -
     * a config.yml from before its section had a file of its own, which could
     * not be split, still holds it.
     *
     * @param files each file that could be read, by its name; config.yml is
     *              changed and handed back
     */
    static YamlConfiguration merge(Map<String, YamlConfiguration> files) {
        YamlConfiguration main = files.getOrDefault(MAIN, new YamlConfiguration());
        for (String name : PARTS.values()) {
            YamlConfiguration part = files.get(name);
            if (part == null) {
                continue;
            }
            for (String section : part.getKeys(false)) {
                if (home(section).equals(name) || !main.contains(section)) {
                    main.set(section, null);
                    put(main, section, part.get(section));
                }
            }
        }
        return main;
    }

    /** Writes a value into a section, a section of another configuration as a copy of its own. */
    private static void put(ConfigurationSection into, String key, Object value) {
        if (value instanceof ConfigurationSection section) {
            ConfigurationSection copy = into.createSection(key);
            for (String child : section.getKeys(false)) {
                put(copy, child, section.get(child));
            }
        } else {
            into.set(key, value);
        }
    }

    /**
     * Copies a section of a configuration into a new one of its own, at the
     * same path - for the switches while they still stand in the language
     * file.
     *
     * @return the copy, or {@code null} when there is no such section
     */
    static YamlConfiguration copyOf(ConfigurationSection from, String section) {
        if (from == null || !from.contains(section)) {
            return null;
        }
        YamlConfiguration copy = new YamlConfiguration();
        put(copy, section, from.get(section));
        return copy;
    }

    // --------------------------------------------------------------- updating

    /** Why the files were left as they are, see {@link Update#problem()}. */
    enum Kind {
        /** A file is written in a way the updater cannot follow: {@link Problem#file()}. */
        LAYOUT,
        /** The completed files would no longer say what the files said, at {@link Problem#path()}. */
        CHECK,
        /** A section stands in two files with different values: {@link Problem#file()} and {@link Problem#other()}. */
        TWO_FILES
    }

    /**
     * Why the files were left as they are.
     *
     * @param file    the file it is about - for {@link Kind#TWO_FILES} the one that is read
     * @param section the section it is about, or {@code null}
     * @param other   for {@link Kind#TWO_FILES} the other file, or {@code null}
     * @param path    for {@link Kind#CHECK} the key, or {@code null}
     * @param moving  whether a section was to be moved into its own file, so that it is read where it stands
     */
    record Problem(Kind kind, String file, String section, String other, String path, boolean moving) {
    }

    /** A section that was moved into its own file. */
    record Moved(String section, String from, String to) {
    }

    /**
     * What an update did.
     *
     * @param write   the new text of each file that changed, the files of the parts first and config.yml last -
     *                the order to write them in, see {@link #update}
     * @param result  what {@link ConfigUpdater} did with the whole, or {@code null} when it did not get to it
     * @param moved   the sections that went into a file of their own
     * @param created the files of the parts that were written anew, their section having been nowhere
     * @param problem why nothing is to be written, or {@code null}
     */
    record Update(Map<String, String> write, ConfigUpdater.Result result, List<Moved> moved, List<String> created,
                  Problem problem) {

        static Update nothing(ConfigUpdater.Result result) {
            return new Update(Map.of(), result, List.of(), List.of(), null);
        }

        static Update failed(Problem problem, ConfigUpdater.Result result) {
            return new Update(Map.of(), result, List.of(), List.of(), problem);
        }

        /** The file a key of the whole stands in now. */
        static String fileOf(String path) {
            int dot = path.indexOf('.');
            return home(dot < 0 ? path : path.substring(0, dot));
        }
    }

    /**
     * Completes the files of the owner with what the files in the jar have
     * and they lack, and moves each section into the file it belongs in.
     *
     * <p>The files are hung one behind the other, config.yml first, each
     * other one without its head, and completed by {@link ConfigUpdater} as
     * one file - against the files of the jar, hung together the same way.
     * The result is cut at its sections and laid into their files.</p>
     *
     * <p>A section that stands in two files is taken out of the one it does
     * not belong in, as long as both say the same - which is what a split
     * that was cut off half way leaves behind, its own file written and
     * config.yml not yet. Where they say different things, nothing changes:
     * which of them the owner means, only the owner knows.</p>
     *
     * <p>Before the texts are handed back, they are read once more, and
     * together they must say exactly what the completed whole says. The
     * files are to be written in the order of {@link Update#write()}, the files of the parts
     * first: should the server go down between two of them, a section stands
     * in two files that say the same, and the next update tidies that up.</p>
     *
     * @param texts   the files of the owner by their names: config.yml and each file of a part that exists
     * @param builtIn the same files as the jar has them, all of them
     * @param ownKeys sections whose keys the files choose themselves, see {@link ConfigUpdater}
     */
    static Update update(Map<String, String> texts, Map<String, String> builtIn, Set<String> ownKeys,
                         List<ConfigUpdater.Migration> migrations) {
        Map<String, Lines> files = new LinkedHashMap<>();
        Map<String, YamlConfiguration> parsed = new LinkedHashMap<>();
        for (String name : files()) {
            String text = texts.get(name);
            if (text == null) {
                continue;
            }
            Lines lines = Lines.of(text);
            YamlConfiguration yaml = parse(lines.body());
            if (yaml == null) {
                return Update.nothing(null);
            }
            files.put(name, lines);
            parsed.put(name, yaml);
        }
        if (!files.containsKey(MAIN)) {
            return Update.nothing(null);
        }

        // Where each section stands, and which copies of a section go.
        Map<String, String> standsIn = new LinkedHashMap<>();
        Map<String, Set<String>> drop = new LinkedHashMap<>();
        for (String name : parsed.keySet()) {
            for (String section : parsed.get(name).getKeys(false)) {
                String first = standsIn.get(section);
                if (first == null) {
                    standsIn.put(section, name);
                    continue;
                }
                String home = home(section);
                String keep = name.equals(home) ? name : first;
                String other = keep.equals(name) ? first : name;
                if (!sameValue(parsed.get(keep).get(section), parsed.get(other).get(section))) {
                    return Update.failed(new Problem(Kind.TWO_FILES, keep, section, other, null, false), null);
                }
                standsIn.put(section, keep);
                drop.computeIfAbsent(other, file -> new LinkedHashSet<>()).add(section);
            }
        }
        boolean moving = !drop.isEmpty();
        for (Map.Entry<String, String> section : standsIn.entrySet()) {
            if (!section.getValue().equals(home(section.getKey()))) {
                moving = true;
            }
        }

        // The owner's files hung together, each without its head.
        Map<String, List<String>> heads = new LinkedHashMap<>();
        List<String> whole = new ArrayList<>();
        for (Map.Entry<String, Lines> file : files.entrySet()) {
            String name = file.getKey();
            List<String> lines = new ArrayList<>(file.getValue().lines());
            Set<String> going = drop.getOrDefault(name, Set.of());
            if (!going.isEmpty()) {
                // Read from a copy: the cuts below shorten the lines, and the
                // range of a section is told by where the next one starts -
                // which may be one that has just gone.
                YamlOutline outline = YamlOutline.of(new ArrayList<>(lines));
                if (!outline.isReliable()) {
                    return Update.failed(new Problem(Kind.LAYOUT, name, going.iterator().next(), null, null, true),
                            null);
                }
                List<YamlOutline.Node> sections = outline.root().children;
                for (int i = sections.size() - 1; i >= 0; i--) {
                    if (going.contains(sections.get(i).key)) {
                        int[] range = range(outline, sections, i);
                        lines.subList(range[0], range[1] + 1).clear();
                    }
                }
            }
            if (!name.equals(MAIN)) {
                int head = headLength(lines);
                heads.put(name, new ArrayList<>(lines.subList(0, head)));
                lines = lines.subList(head, lines.size());
            }
            hang(whole, lines);
        }
        String text = String.join("\n", whole) + "\n";
        String model = builtInWhole(builtIn);

        ConfigUpdater.Result result = ConfigUpdater.update(text, model, ownKeys, migrations);
        if (result.failure() != null) {
            if (result.failure().equals(ConfigUpdater.Result.LAYOUT)) {
                String file = unreliable(files);
                String section = moving ? firstMoving(standsIn, drop) : null;
                return Update.failed(new Problem(Kind.LAYOUT, file, section, null, null, moving), result);
            }
            return Update.failed(new Problem(Kind.CHECK, Update.fileOf(result.failure()), null, null,
                    result.failure(), moving), result);
        }
        String completed = result.changed() ? result.text() : text;

        List<String> lines = Lines.of(completed).lines();
        YamlOutline outline = YamlOutline.of(lines);
        if (!outline.isReliable()) {
            // Then the updater could not have changed a thing either.
            if (!moving) {
                return Update.nothing(result);
            }
            String file = unreliable(files);
            String section = firstMoving(standsIn, drop);
            return Update.failed(new Problem(Kind.LAYOUT, file, section, null, null, true), result);
        }

        // Cut at the sections, each into its file.
        Map<String, List<String>> cut = new LinkedHashMap<>();
        List<YamlOutline.Node> sections = outline.root().children;
        int start = sections.isEmpty() ? lines.size() : outline.commentStart(sections.getFirst());
        cut.computeIfAbsent(MAIN, file -> new ArrayList<>()).addAll(lines.subList(0, start));
        for (int i = 0; i < sections.size(); i++) {
            int[] range = range(outline, sections, i);
            cut.computeIfAbsent(home(sections.get(i).key), file -> new ArrayList<>())
                    .addAll(lines.subList(range[0], range[1] + 1));
        }

        Map<String, List<String>> builtInHeads = new LinkedHashMap<>();
        for (String name : PARTS.values()) {
            List<String> modelLines = Lines.of(builtIn.get(name)).lines();
            builtInHeads.put(name, new ArrayList<>(modelLines.subList(0, headLength(modelLines))));
        }
        Map<String, String> after = new LinkedHashMap<>();
        Map<String, String> write = new LinkedHashMap<>();
        List<String> created = new ArrayList<>();
        for (String name : files()) {
            List<String> body = cut.get(name);
            Lines old = files.get(name);
            if (body == null || (!name.equals(MAIN) && body.isEmpty())) {
                if (old != null) {
                    after.put(name, old.text());
                }
                continue;
            }
            List<String> all = new ArrayList<>();
            if (!name.equals(MAIN)) {
                all.addAll(old != null ? heads.get(name) : builtInHeads.get(name));
            }
            all.addAll(body);
            while (!all.isEmpty() && all.getLast().isBlank()) {
                all.removeLast();
            }
            Lines now = old == null ? files.get(MAIN).with(all).withoutMark() : old.with(all);
            after.put(name, now.text());
            if (old == null || !old.sameLines(now)) {
                write.put(name, now.text());
            }
            if (old == null && !wasAnywhere(name, standsIn)) {
                created.add(name);
            }
        }

        // Together they must say exactly what the whole says.
        YamlConfiguration expected = parse(completed);
        if (expected == null) {
            return Update.failed(new Problem(Kind.CHECK, MAIN, null, null, "", moving), result);
        }
        Map<String, YamlConfiguration> written = new LinkedHashMap<>();
        for (Map.Entry<String, String> file : after.entrySet()) {
            YamlConfiguration yaml = parse(Lines.of(file.getValue()).body());
            if (yaml == null) {
                return Update.failed(new Problem(Kind.CHECK, file.getKey(), null, null, "", moving), result);
            }
            written.put(file.getKey(), yaml);
        }
        String differs = differs(expected, written);
        if (differs != null) {
            return Update.failed(new Problem(Kind.CHECK, Update.fileOf(differs), null, null, differs, moving), result);
        }

        List<Moved> moved = new ArrayList<>();
        for (Map.Entry<String, String> section : standsIn.entrySet()) {
            String home = home(section.getKey());
            if (!section.getValue().equals(home) && write.containsKey(home)) {
                moved.add(new Moved(section.getKey(), section.getValue(), home));
            }
        }
        // config.yml last, see above.
        Map<String, String> ordered = new LinkedHashMap<>();
        for (String name : PARTS.values()) {
            if (write.containsKey(name)) {
                ordered.put(name, write.get(name));
            }
        }
        if (write.containsKey(MAIN)) {
            ordered.put(MAIN, write.get(MAIN));
        }
        return new Update(ordered, result, moved, created, null);
    }

    /** Whether the section of a file of a part stood anywhere in the files before. */
    private static boolean wasAnywhere(String file, Map<String, String> standsIn) {
        for (String section : standsIn.keySet()) {
            if (home(section).equals(file)) {
                return true;
            }
        }
        return false;
    }

    /** The first section that stands outside its file or twice, for the report. */
    private static String firstMoving(Map<String, String> standsIn, Map<String, Set<String>> drop) {
        for (Map.Entry<String, String> section : standsIn.entrySet()) {
            if (!section.getValue().equals(home(section.getKey()))) {
                return section.getKey();
            }
        }
        for (Set<String> sections : drop.values()) {
            if (!sections.isEmpty()) {
                return sections.iterator().next();
            }
        }
        return null;
    }

    /** The first of the files whose layout the updater cannot follow, config.yml when none is on its own. */
    private static String unreliable(Map<String, Lines> files) {
        for (Map.Entry<String, Lines> file : files.entrySet()) {
            if (!YamlOutline.of(new ArrayList<>(file.getValue().lines())).isReliable()) {
                return file.getKey();
            }
        }
        return MAIN;
    }

    /** The files of the jar hung together as {@link #update} hangs the owner's. */
    static String builtInWhole(Map<String, String> builtIn) {
        List<String> whole = new ArrayList<>(Lines.of(builtIn.get(MAIN)).lines());
        for (String name : PARTS.values()) {
            List<String> lines = Lines.of(builtIn.get(name)).lines();
            hang(whole, lines.subList(headLength(lines), lines.size()));
        }
        return String.join("\n", whole) + "\n";
    }

    /** Puts lines behind others, with a blank line in between. */
    private static void hang(List<String> whole, List<String> lines) {
        while (!whole.isEmpty() && whole.getLast().isBlank()) {
            whole.removeLast();
        }
        if (!whole.isEmpty() && !lines.isEmpty()) {
            whole.add("");
        }
        whole.addAll(lines);
    }

    /**
     * The lines of a section at the top of a file: from its description down
     * to the line before the description of the next section, or the end -
     * so that a comment that stands on its own behind a section, an example
     * left at its end, goes with it.
     */
    private static int[] range(YamlOutline outline, List<YamlOutline.Node> sections, int index) {
        int from = outline.commentStart(sections.get(index));
        int to = index + 1 < sections.size()
                ? outline.commentStart(sections.get(index + 1)) - 1
                : outline.lines().size() - 1;
        return new int[]{from, Math.max(from, to)};
    }

    /**
     * How many lines at the top of a file of a part are its head: the comments
     * and blank lines above the description of its first key, which belong
     * to the file and not to the section.
     */
    static int headLength(List<String> lines) {
        int first = 0;
        while (first < lines.size() && (lines.get(first).isBlank() || lines.get(first).strip().startsWith("#"))) {
            first++;
        }
        if (first == lines.size()) {
            return first;
        }
        int indent = indent(lines.get(first));
        int start = first;
        while (start > 0 && lines.get(start - 1).strip().startsWith("#") && indent(lines.get(start - 1)) == indent) {
            start--;
        }
        return start;
    }

    private static int indent(String line) {
        return line.length() - line.stripLeading().length();
    }

    /**
     * The lines of a section of a file from its key down, without the
     * description above it - for a section that moves into a file whose
     * description it then gets.
     *
     * @return the lines, or {@code null} when the file has no such section or is written in a way that hides where
     *         it is
     */
    static List<String> sectionLines(String text, String section) {
        List<String> lines = Lines.of(text).lines();
        YamlOutline outline = YamlOutline.of(lines);
        YamlOutline.Node node = outline.node(section);
        if (!outline.isReliable() || node == null || node.parent != outline.root()) {
            return null;
        }
        List<YamlOutline.Node> sections = outline.root().children;
        int[] range = range(outline, sections, sections.indexOf(node));
        List<String> found = new ArrayList<>(lines.subList(node.line, range[1] + 1));
        while (!found.isEmpty() && found.getLast().isBlank()) {
            found.removeLast();
        }
        return found;
    }

    /**
     * A file of the owner with a section taken out of another file put in:
     * the file of the jar down to the key of the section - its head and the
     * description of the section - and below that the lines of the section.
     */
    static String withSection(String builtInText, String section, List<String> sectionLines) {
        List<String> model = Lines.of(builtInText).lines();
        YamlOutline outline = YamlOutline.of(model);
        YamlOutline.Node node = outline.node(section);
        List<String> all = new ArrayList<>(model.subList(0, node == null ? model.size() : node.line));
        all.addAll(sectionLines);
        return String.join("\n", all) + "\n";
    }

    // ------------------------------------------------------------- comparing

    /**
     * The first key at which the files read together do not say what the
     * whole says, or {@code null} when they do: each key of the whole in
     * exactly one of them, with the same value, and nothing else.
     */
    private static String differs(YamlConfiguration whole, Map<String, YamlConfiguration> files) {
        Set<String> seen = new LinkedHashSet<>();
        for (YamlConfiguration file : files.values()) {
            for (String section : file.getKeys(false)) {
                if (!seen.add(section) || !sameValue(whole.get(section), file.get(section))) {
                    return section;
                }
            }
        }
        for (String section : whole.getKeys(false)) {
            if (!seen.contains(section)) {
                return section;
            }
        }
        return null;
    }

    /** Whether two values say the same, sections by every key and value in them. */
    static boolean sameValue(Object one, Object two) {
        return Objects.equals(plain(one), plain(two));
    }

    private static Object plain(Object value) {
        if (value instanceof ConfigurationSection section) {
            Map<String, Object> map = new LinkedHashMap<>();
            for (String key : section.getKeys(false)) {
                map.put(key, plain(section.get(key)));
            }
            return map;
        }
        return value;
    }

    static YamlConfiguration parse(String text) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(text);
            return config;
        } catch (InvalidConfigurationException | RuntimeException ex) {
            return null;
        }
    }

    // ----------------------------------------------------------------- lines

    /**
     * A text as lines, with what is around them: a byte order mark at the
     * start and the line ending - kept when the file is written again.
     *
     * @param lines the lines, without the empty one after a line ending at the very end
     */
    record Lines(boolean byteOrderMark, String ending, List<String> lines) {

        static Lines of(String text) {
            boolean mark = text.startsWith("﻿");
            String body = mark ? text.substring(1) : text;
            String ending = body.contains("\r\n") ? "\r\n" : "\n";
            List<String> lines = new ArrayList<>(Arrays.asList(body.split("\r?\n", -1)));
            if (!lines.isEmpty() && lines.getLast().isEmpty()) {
                lines.removeLast();
            }
            return new Lines(mark, ending, lines);
        }

        /** The same around other lines. */
        Lines with(List<String> other) {
            return new Lines(byteOrderMark, ending, other);
        }

        /** The same without a byte order mark, for a file that is written anew. */
        Lines withoutMark() {
            return new Lines(false, ending, lines);
        }

        /** The text without its byte order mark, for the parser. */
        String body() {
            return lines.isEmpty() ? "" : String.join(ending, lines) + ending;
        }

        String text() {
            return (byteOrderMark ? "﻿" : "") + body();
        }

        /** Whether two texts have the same lines, blank lines at the end aside. */
        boolean sameLines(Lines other) {
            return trimmed(lines).equals(trimmed(other.lines));
        }

        private static List<String> trimmed(List<String> lines) {
            int end = lines.size();
            while (end > 0 && lines.get(end - 1).isBlank()) {
                end--;
            }
            return lines.subList(0, end);
        }
    }
}
