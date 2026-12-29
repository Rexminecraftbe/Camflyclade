package de.elia.cameraplugin.config;

import de.elia.cameraplugin.log.ConsoleLog;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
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
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.logging.Level;

/**
 * The config files - config.yml and the files of its parts, see
 * {@link ConfigParts} -, the file of the switches of the messages and the
 * language file config.yml names: reading them, completing them, and saying
 * what is wrong with them.
 */
public final class ConfigFile {

    /**
     * The folder below the data folder that holds every file the owner edits:
     * config.yml and the files next to it, and the folder of the language
     * files. What the plugin writes itself - {@code playerdata}, {@code logs},
     * {@link #BACKUP_FOLDER} - stays outside it. The paths of the files are
     * given below this folder, see {@link #file}, and stand so in the jar.
     */
    static final String CONFIG_FOLDER = "config";

    /** The config file, in the config folder and in the jar. */
    private static final String CONFIG_FILE = ConfigParts.MAIN;

    /** The folder of the language files, in the config folder and in the jar. */
    static final String LANGUAGE_FOLDER = "lang";

    /**
     * The language built into the jar, the only one that comes with the
     * plugin - every other one is a copy of its file that somebody translated.
     */
    static final String DEFAULT_LANGUAGE = "en";

    /** The one language whose short name YAML takes for a truth value: {@code language: no} is read as false. */
    private static final String NORWEGIAN = "no";

    /** The ending of a language file, after the name of its language. */
    private static final String LANGUAGE_FILE_ENDING = ".yml";

    /**
     * The folder below the data folder - next to {@link #CONFIG_FOLDER}, not
     * in it - that keeps each file the way it was before
     * {@link ConfigUpdater} completed it, see {@link #backupOf}: so that the
     * copies do not lie between the files the owner edits.
     */
    static final String BACKUP_FOLDER = "backups";

    /**
     * What is put behind the name of such a copy. Not {@code .yml}: it is no
     * file that is read, and it should not look like one - also when someone
     * copies it back next to the others.
     */
    private static final String BACKUP_ENDING = ".bak";

    /**
     * How much of the reason a broken config file gives is passed on. The rest
     * is cut off: a YAML error carries the offending line and a caret under it
     * and would otherwise fill the chat.
     */
    private static final int MAX_CONFIG_ERROR_LENGTH = 200;

    /**
     * How many config notes are sent into the chat of the player who reloaded.
     * The rest is only in the console, so that a thoroughly broken file does not
     * bury the chat.
     */
    private static final int MAX_CHAT_WARNINGS = 8;

    /**
     * What the parser says about a spot in the file, and the message that says
     * what it means. Matched by a piece of the sentence, because the exact
     * wording differs between versions of the parser. These are the mistakes
     * that really happen while editing the file by hand; anything else keeps
     * the parser's own words.
     */
    private static final String[][] CONFIG_PROBLEMS = {
            {"could not find expected ':'", "config-syntax-missing-colon"},
            {"mapping values are not allowed", "config-syntax-extra-colon"},
            {"cannot start any token", "config-syntax-tab"},
            {"expected <block end>", "config-syntax-indentation", "second"},
            {"found unexpected end of stream", "config-syntax-missing-quote"},
    };

    private final JavaPlugin plugin;
    private final ConsoleLog log;
    private final Messages messages;

    /** The config file as it was last read, see {@link #readConfigInto}. */
    private FileConfiguration config;

    public ConfigFile(JavaPlugin plugin, ConsoleLog log, Messages messages) {
        this.plugin = plugin;
        this.log = log;
        this.messages = messages;
    }

    /** Where the file of a language stands, below the config folder and in the jar. */
    static String languagePath(String language) {
        return LANGUAGE_FOLDER + "/" + language + LANGUAGE_FILE_ENDING;
    }

    /**
     * Where the copy of a file stands that keeps it the way it was before an
     * update, below the data folder: {@code backups/config.yml.bak},
     * {@code backups/lang/en.yml.bak}.
     *
     * @param path the file, the way it stands below the config folder
     */
    static String backupOf(String path) {
        return BACKUP_FOLDER + "/" + path + BACKUP_ENDING;
    }

    /** The data folder of the plugin. */
    private Path dataFolder() {
        return plugin.getDataFolder().toPath();
    }

    /**
     * Where a file of the config stands: below {@link #CONFIG_FOLDER}.
     *
     * @param path the file as the jar has it, e.g. {@code config.yml} or {@code lang/en.yml}
     */
    private Path file(String path) {
        return dataFolder().resolve(CONFIG_FOLDER).resolve(path);
    }

    /**
     * Brings the files of the config where they belong, once: what older
     * versions of the plugin kept right in the data folder - config.yml, the
     * files next to it and the language files - into {@link #CONFIG_FOLDER},
     * and the copies they left next to their files into
     * {@link #BACKUP_FOLDER}. The old folder of the language files goes once
     * it is empty.
     *
     * <p>Nothing is overwritten: a file that the folder has already stays
     * where it was, and so does a copy - the one in the folder is read, and
     * the one left behind is reported, so that the owner can decide which of
     * the two to keep.</p>
     *
     * <p>Run before anything is written into the folder: a config.yml out of
     * the jar there would leave the owner's own one behind for good.</p>
     *
     * @param reportLeft whether to say which files stayed behind; once at the start is enough
     */
    private void tidyFolders(CommandSender initiator, boolean reportLeft) {
        Path root = dataFolder();
        List<String> paths = new ArrayList<>(ConfigParts.files());
        paths.add(Messages.SWITCHES_FILE);
        paths.addAll(languageFiles(root.resolve(LANGUAGE_FOLDER), LANGUAGE_FILE_ENDING));
        List<String> moved = new ArrayList<>();
        List<String> left = new ArrayList<>();
        for (String path : paths) {
            Path old = root.resolve(path);
            if (!Files.isRegularFile(old)) {
                continue;
            }
            Path now = file(path);
            if (Files.exists(now)) {
                left.add(path);
                continue;
            }
            try {
                Files.createDirectories(now.getParent());
                Files.move(old, now);
                moved.add(path);
            } catch (IOException ex) {
                left.add(path);
            }
        }
        List<String> backups = new ArrayList<>(ConfigParts.files());
        backups.add(Messages.SWITCHES_FILE);
        for (String copy : languageFiles(root.resolve(LANGUAGE_FOLDER), LANGUAGE_FILE_ENDING + BACKUP_ENDING)) {
            backups.add(copy.substring(0, copy.length() - BACKUP_ENDING.length()));
        }
        for (String path : backups) {
            Path old = root.resolve(path + BACKUP_ENDING);
            Path now = root.resolve(backupOf(path));
            if (!Files.isRegularFile(old) || Files.exists(now)) {
                continue;
            }
            try {
                Files.createDirectories(now.getParent());
                Files.move(old, now);
            } catch (IOException ex) {
                // Left where it was: a copy next to its file is no harm.
            }
        }
        try {
            Files.deleteIfExists(root.resolve(LANGUAGE_FOLDER));
        } catch (IOException notEmpty) {
            // Something of the owner is still in it, and it stays.
        }
        if (!moved.isEmpty()) {
            reportUpdate("config-folder", CONFIG_FOLDER, initiator, "{folder}", CONFIG_FOLDER + "/",
                    "{files}", String.join(", ", moved));
        }
        if (reportLeft) {
            for (String path : left) {
                reportUpdate("config-folder-left", path, initiator, "{folder}", CONFIG_FOLDER + "/");
            }
        }
    }

    /**
     * The files with this ending in a folder of language files, as paths below
     * it: {@code lang/en.yml}. In the order of their names.
     */
    private static List<String> languageFiles(Path folder, String ending) {
        List<String> found = new ArrayList<>();
        File[] files = folder.toFile().listFiles();
        if (files == null) {
            return found;
        }
        java.util.Arrays.sort(files);
        for (File file : files) {
            String name = file.getName();
            if (file.isFile() && name.endsWith(ending) && name.length() > ending.length()) {
                found.add(LANGUAGE_FOLDER + "/" + name);
            }
        }
        return found;
    }

    /**
     * Writes the files of the plugin into the config folder that are not there
     * yet, the way {@link JavaPlugin#saveDefaultConfig()} does it for a config
     * file right in the data folder - after the files an older version kept
     * there have moved into the config folder, see {@link #tidyFolders}.
     *
     * <p>The files next to config.yml only on a server that has no config.yml
     * yet - the switches of the messages only if it has no English language
     * file either. Anywhere else they come out of the files that held them
     * until now, see {@link #readConfigInto}: written here, a file with the
     * default values would be there before the owner's own settings are taken
     * out of config.yml, and those would never be read again.</p>
     */
    public void saveDefaultFiles() {
        tidyFolders(null, false);
        boolean noConfig = !Files.exists(file(CONFIG_FILE));
        boolean noLanguage = !Files.exists(file(languagePath(DEFAULT_LANGUAGE)));
        if (noConfig) {
            for (String part : ConfigParts.PARTS.values()) {
                saveIfMissing(part);
            }
            if (noLanguage) {
                saveIfMissing(Messages.SWITCHES_FILE);
            }
        }
        saveIfMissing(CONFIG_FILE);
        saveIfMissing(languagePath(DEFAULT_LANGUAGE));
    }

    /**
     * Copies a file out of the jar into the config folder, unless it is there already.
     *
     * @return whether it was written now
     */
    private boolean saveIfMissing(String path) {
        Path target = file(path);
        if (Files.exists(target)) {
            return false;
        }
        try (InputStream stream = plugin.getResource(path)) {
            if (stream == null) {
                return false;
            }
            Files.createDirectories(target.getParent());
            Files.copy(stream, target);
            return true;
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not save " + path + " to " + target, ex);
            return false;
        }
    }

    /** The config file as it was last read, read now if it never was. */
    public FileConfiguration getConfig() {
        if (config == null) {
            readConfigInto(null);
        }
        return config;
    }

    /**
     * Reads the config files - config.yml and the files of its parts, see
     * {@link ConfigParts} -, the file of the switches of the messages and the
     * language file config.yml names, and puts them in place.
     *
     * <p>A file that cannot be read leaves the settings exactly as they are - a
     * forgotten dash must not put the whole server back to the default values.
     * Only while the plugin is starting is there nothing to keep, and the
     * values built into the jar have to carry it; that is what the two
     * different messages say.</p>
     *
     * <p>The files count as one here: a mistake in any of them leaves all of
     * them as they are, just as a mistake among the texts did while they still
     * stood in the config file. The settings hang together too much for half
     * of them to change.</p>
     *
     * @param initiator the player who asked for the reload, told about a broken
     *                  file as well, or {@code null} for the console alone
     * @return whether every file could be read
     */
    public boolean readConfigInto(CommandSender initiator) {
        tidyFolders(initiator, true);
        if (config != null) {
            // Deleted while the server runs: back like the files next to it,
            // see completeConfig. At the start saveDefaultFiles did it.
            for (String path : List.of(CONFIG_FILE, languagePath(DEFAULT_LANGUAGE))) {
                if (saveIfMissing(path)) {
                    reportUpdate("config-created", path, initiator);
                }
            }
        }
        Map<String, YamlConfiguration> files = new LinkedHashMap<>();
        String broken = null;
        Exception problem = null;
        List<String> names = new ArrayList<>(ConfigParts.files());
        names.add(Messages.SWITCHES_FILE);
        for (String name : names) {
            File file = file(name).toFile();
            if (!file.exists()) {
                continue;
            }
            YamlConfiguration loaded = new YamlConfiguration();
            problem = load(loaded, file);
            if (problem != null) {
                broken = name;
                break;
            }
            files.put(name, loaded);
        }
        YamlConfiguration language = null;
        String languagePath = null;
        if (problem == null) {
            languagePath = languagePath(languageOf(files.getOrDefault(CONFIG_FILE, new YamlConfiguration())));
            File languageFile = file(languagePath).toFile();
            // Without a file the built-in English one is used, see Messages#use.
            if (languageFile.isFile()) {
                language = new YamlConfiguration();
                broken = languagePath;
                problem = load(language, languageFile);
            }
        }
        if (problem != null && config != null) {
            reportBrokenConfig("config-broken", broken, problem, initiator);
            return false;
        }
        if (problem == null) {
            completeConfig(files, initiator);
            String switchesFrom = completeSwitches(files, language, languagePath, initiator);
            boolean switchesSafe = files.containsKey(Messages.SWITCHES_FILE);
            // Only the English file, which the plugin writes whole: another
            // language may well be a file with a few texts on purpose, the rest
            // coming from the English one - filled up, it would be that no more.
            boolean english = language != null && languagePath.equals(languagePath(DEFAULT_LANGUAGE));
            if (english) {
                List<ConfigUpdater.Migration> migrations = ConfigMigrations.LANGUAGE;
                if (switchesSafe) {
                    migrations = new ArrayList<>(migrations);
                    migrations.add(ConfigMigrations.SWITCHES_MOVED_OUT);
                }
                language = complete(languagePath, languagePath, language, migrations, Set.of(), switchesFrom,
                        initiator);
            }
            if (switchesSafe) {
                takeSwitchesOut(english ? languagePath : null, switchesFrom, initiator);
            }
        }
        Map<String, String> builtIn = builtInConfig();
        if (builtIn != null) {
            // Each file on its own: which of two that hold a section counts, the merging decides.
            for (String name : ConfigParts.files()) {
                YamlConfiguration file = files.get(name);
                String text = file == null ? null : lenientText(name);
                if (text != null) {
                    ConfigUpdater.readEmptied(file, text, ConfigParts.builtInWhole(builtIn),
                            CamSettings.UNLISTED_KEYS);
                }
            }
        }
        YamlConfiguration loaded = ConfigParts.merge(files);
        if (builtIn != null) {
            YamlConfiguration defaults = ConfigParts.parse(ConfigParts.builtInWhole(builtIn));
            if (defaults != null) {
                loaded.setDefaults(defaults);
            }
        }
        config = loaded;
        if (problem != null) {
            reportBrokenConfig("config-broken-startup", broken, problem, initiator);
            return false;
        }
        messages.use(language);
        YamlConfiguration switches = files.get(Messages.SWITCHES_FILE);
        messages.useSwitches(switches != null ? switches : ConfigParts.copyOf(language, Messages.SWITCHES));
        return true;
    }

    /**
     * Completes config.yml and the files of its parts as one, and moves each
     * section into the file it belongs in, see {@link ConfigParts#update} -
     * and says what was done. The files written are read anew into
     * {@code files}.
     *
     * <p>Run each time the files are read, at the start and with
     * {@code /cam reload}: a new version of the plugin brings its new settings
     * into the files at the first start, and a key that was deleted by mistake
     * comes back with the next reload.</p>
     */
    private void completeConfig(Map<String, YamlConfiguration> files, CommandSender initiator) {
        Map<String, String> builtIn = builtInConfig();
        if (builtIn == null) {
            return;
        }
        Map<String, String> texts = new LinkedHashMap<>();
        String notUtf8 = null;
        for (String name : ConfigParts.files()) {
            Path file = file(name);
            if (!Files.isRegularFile(file)) {
                continue;
            }
            try {
                byte[] bytes = Files.readAllBytes(file);
                String text = decode(bytes);
                if (text == null) {
                    notUtf8 = notUtf8 == null ? name : notUtf8;
                    text = new String(bytes, StandardCharsets.UTF_8);
                }
                texts.put(name, text);
            } catch (IOException ex) {
                return;
            }
        }
        if (!texts.containsKey(CONFIG_FILE)) {
            return;
        }
        ConfigParts.Update update = ConfigParts.update(texts, builtIn, CamSettings.UNLISTED_KEYS,
                ConfigMigrations.CONFIG);
        if (notUtf8 != null) {
            // Written back, its umlauts would be lost for good, see decode.
            if (!update.write().isEmpty() || update.problem() != null) {
                reportUpdate("config-update-failed", notUtf8, initiator, "{error}",
                        messages.configMessage("config-update-encoding"));
            }
            return;
        }
        if (update.problem() != null) {
            reportProblem(update.problem(), initiator);
            return;
        }
        for (Map.Entry<String, String> file : update.write().entrySet()) {
            try {
                write(file.getKey(), file.getValue(), texts.containsKey(file.getKey()));
                YamlConfiguration written = ConfigParts.parse(ConfigParts.Lines.of(file.getValue()).body());
                if (written != null) {
                    files.put(file.getKey(), written);
                }
            } catch (IOException ex) {
                // The files of the parts come first: what was written so far
                // still says what the files said, see ConfigParts#update.
                reportUpdate("config-update-failed", file.getKey(), initiator, "{error}",
                        messages.configMessage("config-update-write").replace("{error}",
                                String.valueOf(ex.getMessage())));
                return;
            }
        }
        reportUpdate(update, texts.keySet(), initiator);
    }

    /** Says why {@link ConfigParts#update} left the files as they are. */
    private void reportProblem(ConfigParts.Problem problem, CommandSender initiator) {
        if (problem.kind() == ConfigParts.Kind.TWO_FILES) {
            reportUpdate("config-in-two-files", problem.file(), initiator, "{section}", problem.section(),
                    "{other}", problem.other());
            return;
        }
        String reason = problem.kind() == ConfigParts.Kind.LAYOUT
                ? messages.configMessage("config-update-layout")
                : messages.configMessage("config-update-check").replace("{path}", String.valueOf(problem.path()));
        if (problem.moving() && problem.section() != null) {
            reportUpdate("config-move-failed", problem.file(), initiator, "{section}", problem.section(),
                    "{old}", problem.file(), "{new}", ConfigParts.home(problem.section()), "{error}", reason);
        } else {
            reportUpdate("config-update-failed", problem.file(), initiator, "{error}", reason);
        }
    }

    /**
     * Says what {@link ConfigParts#update} did: the sections it moved, the
     * files it wrote anew and, file by file, what the updater changed.
     *
     * @param existed the files that were there before
     */
    private void reportUpdate(ConfigParts.Update update, java.util.Collection<String> existed,
                              CommandSender initiator) {
        for (ConfigParts.Moved moved : update.moved()) {
            reportUpdate("config-moved", moved.to(), initiator, "{section}", moved.section(), "{old}", moved.from(),
                    "{new}", moved.to(), "{backup}", backupOf(moved.from()));
        }
        for (String created : update.created()) {
            reportUpdate("config-created", created, initiator);
        }
        ConfigUpdater.Result result = update.result();
        if (result == null || !result.changed()) {
            return;
        }
        for (String file : ConfigParts.files()) {
            ConfigUpdater.Result own = only(result, path -> ConfigParts.Update.fileOf(path).equals(file)
                    && !update.created().contains(ConfigParts.Update.fileOf(path)));
            // A file that is new came out of config.yml, whose old self is kept.
            String backup = backupOf(existed.contains(file) ? file : CONFIG_FILE);
            reportResult(file, own, backup, null, initiator);
        }
    }

    /** What an update did with the keys this says yes to. */
    private static ConfigUpdater.Result only(ConfigUpdater.Result result, Predicate<String> keep) {
        Map<String, String> renamed = new LinkedHashMap<>();
        result.renamed().forEach((old, now) -> {
            if (keep.test(now)) {
                renamed.put(old, now);
            }
        });
        Map<String, List<String>> values = new LinkedHashMap<>();
        result.values().forEach((path, value) -> {
            if (keep.test(path)) {
                values.put(path, value);
            }
        });
        return new ConfigUpdater.Result(result.text(), result.added().stream().filter(keep).toList(), renamed,
                result.removed().stream().filter(keep).toList(), values, result.failure());
    }

    /**
     * Completes the file of the switches of the messages - and where there is
     * none yet, writes it first: with the switches of the language in use,
     * which stood in its file until they got one of their own, or with the
     * built-in ones. The file written is read anew into {@code files}.
     *
     * @return the language file the switches were taken out of, or {@code null}
     */
    private String completeSwitches(Map<String, YamlConfiguration> files, YamlConfiguration language,
                                    String languagePath, CommandSender initiator) {
        String builtIn = resource(Messages.SWITCHES_FILE);
        if (builtIn == null) {
            return null;
        }
        Path file = file(Messages.SWITCHES_FILE);
        boolean existed = Files.isRegularFile(file);
        String text = builtIn;
        String movedFrom = null;
        if (existed) {
            text = readText(Messages.SWITCHES_FILE);
            if (text == null) {
                String lenient = lenientText(Messages.SWITCHES_FILE);
                ConfigUpdater.Result lacking = lenient == null ? null
                        : ConfigUpdater.update(lenient, builtIn, Set.of(), ConfigMigrations.SWITCHES);
                if (lacking != null && (lacking.changed() || lacking.failure() != null)) {
                    reportUpdate("config-update-failed", Messages.SWITCHES_FILE, initiator, "{error}",
                            messages.configMessage("config-update-encoding"));
                }
                return null;
            }
        } else if (language != null && language.contains(Messages.SWITCHES)) {
            String languageText = readText(languagePath);
            List<String> section = languageText == null ? null : ConfigParts.sectionLines(languageText,
                    Messages.SWITCHES);
            if (section == null) {
                reportUpdate("config-move-failed", languagePath, initiator, "{section}", Messages.SWITCHES,
                        "{old}", languagePath, "{new}", Messages.SWITCHES_FILE, "{error}", messages.configMessage(
                                languageText == null ? "config-update-encoding" : "config-update-layout"));
                return null;
            }
            text = ConfigParts.withSection(builtIn, Messages.SWITCHES, section);
            movedFrom = languagePath;
        }
        ConfigUpdater.Result result = ConfigUpdater.update(text, builtIn, Set.of(), ConfigMigrations.SWITCHES);
        if (result.failure() != null) {
            String reason = result.failure().equals(ConfigUpdater.Result.LAYOUT)
                    ? messages.configMessage("config-update-layout")
                    : messages.configMessage("config-update-check").replace("{path}", result.failure());
            if (movedFrom != null) {
                reportUpdate("config-move-failed", movedFrom, initiator, "{section}", Messages.SWITCHES,
                        "{old}", movedFrom, "{new}", Messages.SWITCHES_FILE, "{error}", reason);
            } else {
                reportUpdate("config-update-failed", Messages.SWITCHES_FILE, initiator, "{error}", reason);
            }
            return null;
        }
        if (existed && !result.changed()) {
            return null;
        }
        String now = result.changed() ? result.text() : text;
        YamlConfiguration written = ConfigParts.parse(ConfigParts.Lines.of(now).body());
        if (written == null) {
            return null;
        }
        try {
            write(Messages.SWITCHES_FILE, now, existed);
        } catch (IOException ex) {
            reportUpdate("config-update-failed", Messages.SWITCHES_FILE, initiator, "{error}",
                    messages.configMessage("config-update-write").replace("{error}", String.valueOf(ex.getMessage())));
            return null;
        }
        files.put(Messages.SWITCHES_FILE, written);
        if (!existed && movedFrom == null) {
            reportUpdate("config-created", Messages.SWITCHES_FILE, initiator);
            return null;
        }
        reportResult(Messages.SWITCHES_FILE, result, backupOf(existed ? Messages.SWITCHES_FILE : movedFrom),
                null, initiator);
        return movedFrom;
    }

    /**
     * Takes the switches of the messages out of every language file but the
     * English one in use, which {@link #complete} takes care of - they have a
     * file of their own now, and left where they were they would look as if
     * they still applied.
     *
     * @param done   the language file that is done already, or {@code null}
     * @param source the language file whose switches were taken over, or {@code null}
     */
    private void takeSwitchesOut(String done, String source, CommandSender initiator) {
        File[] files = file(LANGUAGE_FOLDER).toFile().listFiles();
        if (files == null) {
            return;
        }
        java.util.Arrays.sort(files);
        for (File file : files) {
            String name = file.getName();
            if (!file.isFile() || !name.endsWith(LANGUAGE_FILE_ENDING)) {
                continue;
            }
            String path = LANGUAGE_FOLDER + "/" + name;
            if (path.equals(done)) {
                continue;
            }
            String text = readText(path);
            if (text == null) {
                continue;
            }
            ConfigUpdater.Result result = ConfigUpdater.without(text, Messages.SWITCHES);
            if (result.failure() != null) {
                String reason = result.failure().equals(ConfigUpdater.Result.LAYOUT)
                        ? messages.configMessage("config-update-layout")
                        : messages.configMessage("config-update-check").replace("{path}", result.failure());
                reportUpdate("config-take-out-failed", path, initiator, "{section}", Messages.SWITCHES,
                        "{old}", path, "{new}", Messages.SWITCHES_FILE, "{error}", reason);
                continue;
            }
            if (!result.changed()) {
                continue;
            }
            try {
                write(path, result.text(), true);
            } catch (IOException ex) {
                reportUpdate("config-update-failed", path, initiator, "{error}",
                        messages.configMessage("config-update-write").replace("{error}",
                                String.valueOf(ex.getMessage())));
                continue;
            }
            reportSwitchesOut(path, source, initiator);
        }
    }

    /** Says that the switches went out of a language file: taken over, or not in use there. */
    private void reportSwitchesOut(String path, String source, CommandSender initiator) {
        reportUpdate(path.equals(source) ? "config-moved" : "config-moved-unused", Messages.SWITCHES_FILE, initiator,
                "{section}", Messages.SWITCHES, "{old}", path, "{new}", Messages.SWITCHES_FILE,
                "{backup}", backupOf(path));
    }

    /**
     * Writes into a file what the same file in the jar has and it lacks, see
     * {@link ConfigUpdater}, and says so. The file as it was stays next to it,
     * in {@link #BACKUP_FOLDER}, see {@link #backupOf}.
     *
     * @param path       the file, the way it stands below the config folder
     * @param builtIn    the file in the jar to complete it from
     * @param read       the file as it was just read
     * @param migrations changes for files of older versions, see {@link ConfigMigrations}
     * @param ownKeys    sections whose keys the file chooses itself
     * @param switchesFrom the language file the switches of the messages were taken over from, or {@code null} - for
     *                   the report, should the switches go out of this file, see {@link #takeSwitchesOut}
     * @return the file as it is now: the one read, or the completed one
     */
    private YamlConfiguration complete(String path, String builtIn, YamlConfiguration read,
                                       List<ConfigUpdater.Migration> migrations, Set<String> ownKeys,
                                       String switchesFrom, CommandSender initiator) {
        String model = resource(builtIn);
        Path file = file(path);
        if (model == null || !Files.isRegularFile(file)) {
            return read;
        }
        String text = readText(path);
        if (text == null) {
            String lenient = lenientText(path);
            ConfigUpdater.Result lacking = lenient == null ? null
                    : ConfigUpdater.update(lenient, model, ownKeys, migrations);
            if (lacking != null && (lacking.changed() || lacking.failure() != null)) {
                reportUpdate("config-update-failed", path, initiator, "{error}",
                        messages.configMessage("config-update-encoding"));
            }
            return read;
        }
        ConfigUpdater.Result result = ConfigUpdater.update(text, model, ownKeys, migrations);
        if (result.failure() != null) {
            String reason = result.failure().equals(ConfigUpdater.Result.LAYOUT)
                    ? messages.configMessage("config-update-layout")
                    : messages.configMessage("config-update-check").replace("{path}", result.failure());
            reportUpdate("config-update-failed", path, initiator, "{error}", reason);
            return read;
        }
        if (!result.changed()) {
            return read;
        }
        YamlConfiguration updated = ConfigParts.parse(ConfigParts.Lines.of(result.text()).body());
        if (updated == null) {
            return read;
        }
        try {
            write(path, result.text(), true);
        } catch (IOException ex) {
            reportUpdate("config-update-failed", path, initiator, "{error}",
                    messages.configMessage("config-update-write").replace("{error}", String.valueOf(ex.getMessage())));
            return read;
        }
        reportResult(path, result, backupOf(path), switchesFrom, initiator);
        return updated;
    }

    /**
     * Says what the updater did with a file, change by change.
     *
     * @param backup       the file that keeps how it was before
     * @param switchesFrom see {@link #complete}
     */
    private void reportResult(String path, ConfigUpdater.Result result, String backup, String switchesFrom,
                              CommandSender initiator) {
        for (Map.Entry<String, String> rename : result.renamed().entrySet()) {
            reportUpdate("config-renamed", path, initiator, "{old}", rename.getKey(), "{new}", rename.getValue(),
                    "{backup}", backup);
        }
        List<String> removed = new ArrayList<>(result.removed());
        if (removed.remove(Messages.SWITCHES)) {
            reportSwitchesOut(path, switchesFrom, initiator);
        }
        if (removed.size() == 1) {
            reportUpdate("config-removed-single", path, initiator, "{keys}", removed.getFirst(), "{backup}", backup);
        } else if (!removed.isEmpty()) {
            reportUpdate("config-removed", path, initiator, "{count}", String.valueOf(removed.size()),
                    "{keys}", String.join(", ", removed), "{backup}", backup);
        }
        for (Map.Entry<String, List<String>> value : result.values().entrySet()) {
            reportUpdate("config-value-renamed", path, initiator, "{path}", value.getKey(),
                    "{old}", value.getValue().get(0), "{new}", value.getValue().get(1), "{backup}", backup);
        }
        List<String> added = result.added();
        if (added.size() == 1) {
            reportUpdate("config-updated-single", path, initiator, "{keys}", added.getFirst(), "{backup}", backup);
        } else if (!added.isEmpty()) {
            reportUpdate("config-updated", path, initiator, "{count}", String.valueOf(added.size()),
                    "{keys}", String.join(", ", added), "{backup}", backup);
        }
    }

    /**
     * Writes a file anew: first into a file of its own next to it, which then
     * takes its place, so that a server that goes down on the way leaves the
     * old file or the new one but never half of either.
     *
     * @param backup whether the file as it was is kept, in {@link #BACKUP_FOLDER}, see {@link #backupOf}
     */
    private void write(String path, String text, boolean backup) throws IOException {
        Path file = file(path);
        if (Files.isSymbolicLink(file) && Files.exists(file)) {
            // The file the link leads to: the link itself stays.
            file = file.toRealPath();
        }
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        if (backup) {
            Path copy = dataFolder().resolve(backupOf(path));
            Files.createDirectories(copy.getParent());
            Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.createDirectories(file.getParent());
        Files.writeString(temp, text, StandardCharsets.UTF_8);
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * A file below the config folder as text, read strictly as UTF-8, or
     * {@code null} when it cannot be read so, see {@link #decode}.
     */
    private String readText(String path) {
        try {
            return decode(Files.readAllBytes(file(path)));
        } catch (IOException ex) {
            return null;
        }
    }

    /** A file below the config folder as text, the way Bukkit reads it whatever its encoding. */
    private String lenientText(String path) {
        try {
            return new String(Files.readAllBytes(file(path)),
                    StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return null;
        }
    }

    /**
     * The bytes of a file as text, or {@code null} when they are no UTF-8.
     * Strictly: Bukkit reads a file in another encoding all the same, with a
     * question mark for each umlaut it cannot make sense of. Written back,
     * those would be lost for good.
     */
    private static String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException ex) {
            return null;
        }
    }

    /** A file of the jar as text, or {@code null} when the jar has none such. */
    private String resource(String path) {
        try (InputStream stream = plugin.getResource(path)) {
            return stream == null ? null : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return null;
        }
    }

    /** config.yml and the files of its parts as the jar has them, or {@code null} when one is missing. */
    private Map<String, String> builtInConfig() {
        Map<String, String> builtIn = new LinkedHashMap<>();
        for (String name : ConfigParts.files()) {
            String text = resource(name);
            if (text == null) {
                return null;
            }
            builtIn.put(name, text);
        }
        return builtIn;
    }

    /**
     * Says what {@link #complete} did: in the console, and after a reload in
     * the chat of who started it, unless the switch {@code config-updated}
     * is off.
     *
     * @param fills placeholder and value, one pair after the other; {@code {file}} is filled already
     */
    private void reportUpdate(String key, String file, CommandSender initiator, String... fills) {
        String text = messages.configMessage(key).replace("{file}", file);
        for (int i = 0; i + 1 < fills.length; i += 2) {
            text = text.replace(fills[i], fills[i + 1]);
        }
        boolean failed = key.equals("config-update-failed");
        log.log(failed ? Level.WARNING : Level.INFO, ChatColor.stripColor(text));
        if (initiator instanceof Player && messages.isMessageEnabled("config-updated")) {
            initiator.sendMessage(text);
        }
    }

    /**
     * Reads one file into the configuration given. A file that is not there is
     * no mistake, it simply says nothing.
     *
     * @return why the file could not be read, or {@code null} when it could
     */
    private static Exception load(YamlConfiguration into, File file) {
        if (!file.exists()) {
            return null;
        }
        try {
            into.load(file);
            return null;
        } catch (IOException | InvalidConfigurationException | RuntimeException ex) {
            return ex;
        }
    }

    /**
     * The language a config file asks for under {@code language}, spelt the
     * way its file is, or the built-in one when there is no file for it.
     * Capitals do not count, as with every other value - unless two files
     * differ in nothing else, then the one written exactly so wins. Read
     * without a word about a language nobody has a file for:
     * {@link #checkLanguage} says that, along with every other note.
     */
    private String languageOf(FileConfiguration loaded) {
        Object wanted = loaded.get("language");
        if (wanted == null) {
            return DEFAULT_LANGUAGE;
        }
        if (Boolean.FALSE.equals(wanted)) {
            wanted = NORWEGIAN;
        }
        List<String> languages = availableLanguages();
        if (languages.contains(wanted.toString())) {
            return wanted.toString();
        }
        for (String language : languages) {
            if (language.equalsIgnoreCase(wanted.toString())) {
                return language;
            }
        }
        return DEFAULT_LANGUAGE;
    }

    /**
     * Notes a language in {@code language} that there is no file for. The
     * texts come from the English file then, see {@link #readConfigInto}.
     */
    public void checkLanguage(ConfigReader config) {
        List<String> languages = availableLanguages();
        if (config.getString("language", DEFAULT_LANGUAGE).equals("false")
                && languages.stream().anyMatch(NORWEGIAN::equalsIgnoreCase)) {
            return;
        }
        config.getChoice("language", DEFAULT_LANGUAGE, languages.toArray(new String[0]));
    }

    /**
     * Every language there is a file for in the folder {@code lang}, and the
     * built-in one, which needs none. In alphabetical order, for the note that
     * lists them.
     */
    private List<String> availableLanguages() {
        Set<String> languages = new TreeSet<>();
        languages.add(DEFAULT_LANGUAGE);
        File[] files = file(LANGUAGE_FOLDER).toFile().listFiles();
        if (files != null) {
            for (File file : files) {
                String name = file.getName();
                if (file.isFile() && name.endsWith(LANGUAGE_FILE_ENDING)
                        && name.length() > LANGUAGE_FILE_ENDING.length()) {
                    languages.add(name.substring(0, name.length() - LANGUAGE_FILE_ENDING.length()));
                }
            }
        }
        return new ArrayList<>(languages);
    }

    /**
     * Writes the notes collected while the values were read into the console
     * and, after a reload, into the chat of the player who started it. Without
     * the second part a broken config file stays invisible in game: the reload
     * reports success while the server quietly runs on default values.
     */
    public void reportConfigWarnings(List<ConfigIssue> warnings, Player initiator) {
        // The command reports success right after this, so the block needs a
        // headline of its own to not be mistaken for a clean reload.
        report(warnings, initiator, "config-errors", "config-error-header", "config-error-header-single",
                "config-error-more");
    }

    /**
     * Writes the settings that have no effect, see {@link NoEffectNotes}, into
     * the console and, after a reload, into the chat of the player who
     * started it, the way {@link #reportConfigWarnings} does with the values
     * that did not fit.
     */
    public void reportConfigNotes(List<ConfigIssue> notes, Player initiator) {
        report(notes, initiator, "config-notes", "config-note-header", "config-note-header-single",
                "config-note-more");
    }

    /**
     * The console gets every line; the chat, if its switch {@code toggle} is
     * on, a headline with the number and at most {@link #MAX_CHAT_WARNINGS}
     * of them.
     */
    private void report(List<ConfigIssue> issues, Player initiator, String toggle, String header,
                        String headerSingle, String more) {
        List<String> texts = new ArrayList<>(issues.size());
        for (ConfigIssue issue : issues) {
            texts.add(issue.format(messages.configMessage(issue.getMessageKey())));
        }
        for (String text : texts) {
            // The console has no use for colour codes, only for the sentence.
            log.log(Level.WARNING, ChatColor.stripColor(text));
        }
        if (initiator == null || texts.isEmpty() || !messages.isMessageEnabled(toggle)) {
            return;
        }
        String headline = texts.size() == 1 ? messages.configMessage(headerSingle) : messages.configMessage(header);
        initiator.sendMessage(headline.replace("{count}", String.valueOf(texts.size())));
        int shown = Math.min(texts.size(), MAX_CHAT_WARNINGS);
        for (int i = 0; i < shown; i++) {
            initiator.sendMessage(texts.get(i));
        }
        if (texts.size() > shown) {
            initiator.sendMessage(messages.configMessage(more)
                    .replace("{count}", String.valueOf(texts.size() - shown)));
        }
    }

    /**
     * Says in one line why a file could not be read.
     *
     * @param file the file, the way it stands below the config folder
     */
    private void reportBrokenConfig(String key, String file, Exception problem, CommandSender initiator) {
        String text = messages.configMessage(key)
                .replace("{file}", file)
                .replace("{error}", describeProblem(problem.getMessage()));
        log.log(Level.SEVERE, ChatColor.stripColor(text));
        if (initiator != null && messages.isMessageEnabled("config-errors")) {
            initiator.sendMessage(text);
        }
    }

    /**
     * Turns what the parser reports into one short sentence: where it is, and
     * what is missing there.
     *
     * <p>The parser hands out several lines for one mistake - its own wording,
     * the offending line of the file, a caret underneath, and the spot where it
     * finally gave up. Only two of those are worth anything: the spot to
     * repair and the reason. Its own sentences are the ones that start at the
     * very left, the last of them names the problem; the spots are indented.
     * </p>
     *
     * <p>Read out of the text and not out of the parser's own error class,
     * which is none of the server API and need not be the same everywhere. A
     * text this cannot make sense of is passed on as it is.</p>
     */
    private String describeProblem(String message) {
        if (message == null) {
            return "";
        }
        String reason = "";
        for (String line : message.split("\\R")) {
            if (!line.isBlank() && !Character.isWhitespace(line.charAt(0))) {
                reason = line.trim();
            }
        }
        // Which of the two spots to name: usually the first, where the mistake
        // begins. Only a broken indentation is the other way round - there the
        // first spot is the block that was still fine.
        boolean secondSpot = false;
        for (String[] known : CONFIG_PROBLEMS) {
            if (message.contains(known[0])) {
                reason = messages.configMessage(known[1]);
                secondSpot = known.length > 2;
                break;
            }
        }
        List<String> spots = new ArrayList<>();
        java.util.regex.Matcher marks = java.util.regex.Pattern
                .compile("line (\\d+), column (\\d+)").matcher(message);
        while (marks.find()) {
            spots.add(messages.configMessage("config-syntax-spot")
                    .replace("{line}", marks.group(1))
                    .replace("{column}", marks.group(2)));
        }
        if (spots.isEmpty()) {
            return shorten(message.replaceAll("\\s+", " ").trim());
        }
        String spot = secondSpot && spots.size() > 1 ? spots.get(1) : spots.get(0);
        return shorten(spot + ": " + (reason.isEmpty() ? messages.configMessage("config-syntax-unreadable") : reason));
    }

    /** Cuts a reason that is longer than a line of chat. */
    private static String shorten(String text) {
        return text.length() <= MAX_CONFIG_ERROR_LENGTH
                ? text
                : text.substring(0, MAX_CONFIG_ERROR_LENGTH) + "...";
    }
}
