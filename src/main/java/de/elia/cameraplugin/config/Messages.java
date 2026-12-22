package de.elia.cameraplugin.config;

import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

/**
 * The texts of the {@code messages} section and the switches of
 * {@code message-settings} that turn them off. The texts stand in the
 * language file the config file names under {@code language}, the switches in
 * a file of their own, {@code message-settings.yml} - until they got it, they
 * stood in the language file as well, see {@link ConfigFile#readConfigInto}.
 *
 * <p>Whatever those files leave out, the files built into the jar say: a
 * file from an older version does not have the newer keys in it, and a
 * translation keeps working while it lacks a few.</p>
 */
public final class Messages {

    /** The value of a switch of {@code message-settings} that sends its message above the hotbar. */
    public static final String ACTION_BAR = "actionbar";

    /** The section of the switches, the only one of their file. */
    public static final String SWITCHES = "message-settings";

    /** The file of the switches, in the data folder of the plugin and in the jar. */
    public static final String SWITCHES_FILE = "message-settings.yml";

    /**
     * Any colour in its short form, {@code &#ff8800}. Six digits before a
     * semicolon are none: that is how HTML writes a sign by its number, most
     * emoji for instance ({@code &#128512;}), and the texts of the web map are
     * HTML.
     */
    private static final Pattern HEX_COLOR = Pattern.compile("&#(?![0-9]{6};)([0-9a-fA-F]{6})");

    /** The English language file built into the jar. */
    private final FileConfiguration builtIn;

    /** The file of the switches built into the jar. */
    private final FileConfiguration builtInSwitches;

    /** Where a message with the switch {@code actionbar} goes, see {@link #useActionBar}. */
    private BiConsumer<Player, String> actionBar;

    /**
     * The language file in use. Until a file has been read, and while there is
     * none for the language, that is the built-in one.
     */
    private FileConfiguration language;

    /**
     * The switches in use. Until they have been read, and while there are
     * none, those built into the jar.
     */
    private FileConfiguration switches;

    public Messages(JavaPlugin plugin) {
        builtIn = builtIn(plugin, ConfigFile.languagePath(ConfigFile.DEFAULT_LANGUAGE));
        builtInSwitches = builtIn(plugin, SWITCHES_FILE);
        language = builtIn;
        switches = builtInSwitches;
    }

    private static FileConfiguration builtIn(JavaPlugin plugin, String path) {
        InputStream stream = plugin.getResource(path);
        return stream == null
                ? new YamlConfiguration()
                : YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }

    /**
     * Puts a language file in place, once {@link ConfigFile} has read it.
     *
     * @param file the file as it was read, or {@code null} when there is no
     *             file for the language and the built-in one is used
     */
    void use(FileConfiguration file) {
        if (file == null) {
            language = builtIn;
            return;
        }
        file.setDefaults(builtIn);
        language = file;
    }

    /**
     * Puts the switches in place, once {@link ConfigFile} has read them: their
     * file, or while there is none the section of the language file they
     * stood in before.
     *
     * @param file the switches, or {@code null} when there are none and the built-in ones apply
     */
    void useSwitches(FileConfiguration file) {
        if (file == null) {
            switches = builtInSwitches;
            return;
        }
        file.setDefaults(builtInSwitches);
        switches = file;
    }

    public String getMessage(String path) {
        String text = language.getString("messages." + path);
        return text == null ? "" : colored(text);
    }

    /**
     * Turns the colour codes of a text into colours: the ones of the game
     * ({@code &a}, {@code &l}), and any colour as {@code &#ff8800}, which the
     * game itself writes digit by digit ({@code §x§f§f§8§8§0§0}). Every text
     * and every name of the language file goes through here.
     */
    static String colored(String text) {
        String codes = HEX_COLOR.matcher(text)
                .replaceAll(color -> "&x" + color.group(1).replaceAll(".", "&$0"));
        return ChatColor.translateAlternateColorCodes('&', codes);
    }

    public boolean isMessageEnabled(String path) {
        return isSwitchedOn("enabled") && isSwitchedOn(path);
    }

    /**
     * Whether a switch of {@code message-settings} is on. {@code actionbar}
     * counts as on, see {@link #isActionBar}. Any other value that is no truth
     * value counts as on as well and is reported, see {@link #check()}; so does
     * one that is in neither file, as a message without a switch of its own is
     * always sent.
     */
    private boolean isSwitchedOn(String key) {
        Object value = switches.get(SWITCHES + "." + key);
        return !(value instanceof Boolean on) || on;
    }

    /**
     * Whether the switch of a message says {@code actionbar}: it goes to a
     * player above the hotbar, for a few seconds, instead of into the chat.
     */
    public boolean isActionBar(String path) {
        return switches.get(SWITCHES + "." + path) instanceof String value
                && value.equalsIgnoreCase(ACTION_BAR);
    }

    /**
     * Where a message whose switch says {@code actionbar} goes, set once the
     * plugin has its action bar; until then the chat.
     */
    public void useActionBar(BiConsumer<Player, String> actionBar) {
        this.actionBar = actionBar;
    }

    /**
     * Checks the switches in one go. They are read one by
     * one while the server runs, so a wrong value would show up again and
     * again instead of once.
     *
     * @return a note for each switch that is neither a truth value nor
     *         {@code actionbar} - {@code enabled}, the switch of them all,
     *         takes a truth value alone
     */
    public List<ConfigIssue> check() {
        ConfigReader reader = new ConfigReader(switches);
        reader.checkSwitchSection(SWITCHES, ACTION_BAR, Set.of("enabled"));
        return reader.getWarnings();
    }

    /**
     * Sends a message unless its switch in {@code message-settings} is off
     * or its text is empty, as {@link #sendMessage} does.
     * Only a player is held to that switch: the console and command blocks
     * always get the answer to their command, which is also why
     * {@code no-player}, sent to them alone, has no switch at all.
     *
     * @param fills placeholder and value, one pair after the other
     */
    public void sendConfiguredMessage(CommandSender sender, String path, String... fills) {
        if (!(sender instanceof Player) || isMessageEnabled(path)) {
            String text = getMessage(path);
            if (text.isEmpty()) {
                return;
            }
            for (int i = 0; i + 1 < fills.length; i += 2) {
                text = text.replace(fills[i], fills[i + 1]);
            }
            deliver(sender, path, text);
        }
    }

    /**
     * Puts the finished text of a message in front of whom it is for: into
     * the chat, or above the hotbar while its switch says {@code actionbar}.
     * The console has no hotbar and always gets it as a line.
     */
    public void deliver(CommandSender to, String path, String text) {
        if (to instanceof Player player && actionBar != null && isActionBar(path)) {
            actionBar.accept(player, text);
        } else {
            to.sendMessage(text);
        }
    }

    /**
     * Sends a message with its placeholders filled in, unless it is switched
     * off or its text is empty - a blank line in the chat says nothing.
     *
     * @param fills placeholder and value, one pair after the other
     */
    public void sendMessage(Player player, String key, String... fills) {
        if (!isMessageEnabled(key)) {
            return;
        }
        String text = getMessage(key);
        if (text.isEmpty()) {
            return;
        }
        for (int i = 0; i + 1 < fills.length; i += 2) {
            text = text.replace(fills[i], fills[i + 1]);
        }
        deliver(player, key, text);
    }

    /**
     * A name from one of the lists in the language file that fill in a text:
     * {@code damage-names} for what hurt a body, {@code mob-names} for the mob
     * that attacked it, {@code effect-names}, {@code biome-names},
     * {@code structure-names}, {@code dimension-names} and
     * {@code portal-names}.
     *
     * <p>A name the language file leaves out comes from the English one, like
     * every text. One that neither of them has - something a data pack or
     * another plugin adds, or a newer version of the game - is the fallback,
     * and so is an empty one: a text with a gap where the name belongs says
     * less than a name that is not translated.</p>
     *
     * @param list     the list, {@code damage-names} for instance
     * @param key      the key of the thing, without its namespace
     * @param fallback what stands in for a name the list does not have
     */
    public String getName(String list, String key, String fallback) {
        String name = language.getString(list + "." + key);
        if (name == null || name.isEmpty()) {
            return fallback;
        }
        return colored(name);
    }

    /**
     * {@link #getName(String, String, String)} for a thing of the game, looked
     * up by its key without the namespace. Without a name it goes by that key,
     * with spaces for the underscores: {@code jump boost} reads better than
     * {@code jump_boost}, and still tells which line the list is missing.
     */
    public String getName(String list, NamespacedKey key) {
        return getName(list, key.getKey(), key.getKey().replace('_', ' '));
    }

    /**
     * What the language file calls a mob, see {@code mob-names}: the one that
     * attacked a body, or one that is after it. Players and mobs with a name
     * of their own go by that name, the way the game names them in a death
     * message.
     */
    public String getMobName(LivingEntity mob) {
        EntityType type = mob.getType();
        // A mob a mod adds has no key to look it up by.
        if (mob instanceof Player || mob.getCustomName() != null || type == EntityType.UNKNOWN) {
            return mob.getName();
        }
        return getName("mob-names", type.getKey().getKey(), mob.getName());
    }

    /**
     * Looks up the wording of a config note. Unlike {@link #getMessage(String)}
     * an empty entry falls back to the built-in text: a note that lost its
     * wording would be an empty line in the log and would hide the very problem
     * it is about. Use {@code message-settings.config-errors} to switch the
     * notes in the chat off instead.
     */
    public String configMessage(String key) {
        String raw = language.getString("messages." + key);
        if (raw == null || raw.isEmpty()) {
            raw = builtIn.getString("messages." + key, "");
        }
        return colored(raw);
    }
}
