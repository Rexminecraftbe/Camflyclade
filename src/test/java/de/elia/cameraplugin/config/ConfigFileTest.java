package de.elia.cameraplugin.config;

import de.elia.cameraplugin.log.ConsoleLog;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.java.JavaPluginLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ConfigFile} on a data folder of its own, the way the plugin starts
 * and reloads: a server from before the config folder and the files next to
 * config.yml has its files moved into the folder and split at its first
 * start, the switches of the messages leave the language files, a new server
 * gets every file out of the jar - and a broken file changes nothing.
 */
class ConfigFileTest {

    /** The folder of the config files below the data folder, as {@link ConfigFile#CONFIG_FOLDER}. */
    private static final String C = ConfigFile.CONFIG_FOLDER + "/";

    @TempDir
    Path folder;

    /** What the plugin wrote into the console. */
    private final List<String> console = new ArrayList<>();

    private Messages messages;
    private ConfigFile configFile;

    @BeforeEach
    void plugin() {
        JavaPlugin plugin = new TestPlugin(folder.toFile());
        plugin.getLogger().setUseParentHandlers(false);
        plugin.getLogger().addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                console.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        messages = new Messages(plugin);
        configFile = new ConfigFile(plugin, new ConsoleLog(plugin), messages);
    }

    @Test
    void serverFromBeforeThePartsIsSplitAndMovedIntoTheConfigFolderAtItsFirstStart() throws IOException {
        String oldConfig = BuiltIn.text("config-before-parts.yml");
        String oldLanguage = BuiltIn.text("lang-before-parts.yml");
        // As an older version kept them: right in the folder of the plugin.
        write("config.yml", oldConfig);
        write("lang/en.yml", oldLanguage);

        configFile.saveDefaultFiles();
        // Moved into the config folder before anything is written there.
        assertEquals(oldConfig, read(C + "config.yml"));
        assertFalse(exists("config.yml"));
        assertFalse(exists("lang"));
        // Not out of the jar: they come out of the files that hold them.
        assertFalse(exists(C + BuiltIn.MENU));
        assertFalse(exists(C + BuiltIn.SWITCHES));
        assertTrue(configFile.readConfigInto(null));

        // Each in its file, the old files kept in the folder of the backups.
        assertTrue(read(C + BuiltIn.MENU).contains("\nmenu:\n"));
        assertTrue(read(C + BuiltIn.SOUNDS).contains("\nsounds:\n"));
        assertEquals(BuiltIn.switchesInTheOldOrder(), read(C + BuiltIn.SWITCHES));
        assertEquals(oldConfig, read("backups/config.yml.bak"));
        assertEquals(oldLanguage, read("backups/lang/en.yml.bak"));
        YamlConfiguration config = BuiltIn.yaml(read(C + "config.yml"));
        assertFalse(config.contains("menu"));
        assertFalse(config.contains("sounds"));
        assertEquals(ConfigParts.IN_PARTS, config.getInt(ConfigUpdater.VERSION_KEY));
        assertFalse(BuiltIn.yaml(read(C + "lang/en.yml")).contains(Messages.SWITCHES));

        // Read as before.
        assertEquals("menu", configFile.getConfig().getString("menu.access"));
        assertEquals("block.beacon.activate", configFile.getConfig().getString("sounds.start.sound"));
        assertTrue(messages.isActionBar("battery-low"));
        assertTrue(messages.isMessageEnabled("afk-ended"));
        assertEquals(List.of(), messages.check());

        // And said, once each.
        assertTrue(said("The configuration has a folder of its own now, config/. Moved there: config.yml, "
                + "lang/en.yml."), String.valueOf(console));
        assertTrue(said("sounds has a file of its own now: sounds.yml. It was moved there out of config.yml, values "
                + "and all. The file as it was is kept as backups/config.yml.bak."));
        assertTrue(said("menu has a file of its own now: menu.yml. It was moved there out of config.yml"));
        assertTrue(said("message-settings has a file of its own now: message-settings.yml. It was moved there out "
                + "of lang/en.yml"));

        // The next start finds nothing to do.
        console.clear();
        String config2 = read(C + "config.yml");
        configFile.saveDefaultFiles();
        assertTrue(configFile.readConfigInto(null));
        assertEquals(config2, read(C + "config.yml"));
        assertEquals(List.of(), console);
    }

    /** YAML reads {@code no} as false, and Norwegian has no other name. */
    @Test
    void languageNoIsNorwegianAndNoTruthValue() throws IOException {
        configFile.saveDefaultFiles();
        write(C + "config.yml", read(C + "config.yml").replace("\nlanguage: en\n", "\nlanguage: no\n"));
        write(C + "lang/no.yml", read(C + "lang/en.yml").replace("camera-off: \"", "camera-off: \"Av: "));
        assertTrue(configFile.readConfigInto(null));

        assertTrue(messages.getMessage("camera-off").startsWith("Av: "), messages.getMessage("camera-off"));
        ConfigReader reader = new ConfigReader(configFile.getConfig());
        configFile.checkLanguage(reader);
        assertEquals(List.of(), reader.getWarnings());
    }

    @Test
    void linkInPlaceOfAFileStaysALink() throws IOException {
        configFile.saveDefaultFiles();
        String whole = read(C + "config.yml");
        Path real = folder.resolve("elsewhere/shared.yml");
        Files.createDirectories(real.getParent());
        Files.writeString(real, whole.replaceFirst("(?m)^config-version: .*\\R", ""), StandardCharsets.UTF_8);
        Path link = folder.resolve(C + "config.yml");
        Files.delete(link);
        Files.createSymbolicLink(link, real);

        assertTrue(configFile.readConfigInto(null));

        assertTrue(Files.isSymbolicLink(link));
        assertTrue(Files.readString(real).contains("config-version: "), "completed where the link leads to");
    }

    @Test
    void messageLeftEmptyIsNotSent() throws IOException {
        configFile.saveDefaultFiles();
        write(C + "lang/en.yml", read(C + "lang/en.yml").replaceFirst("(?m)^  no-permission: .*$", "  no-permission: \"\""));
        assertTrue(configFile.readConfigInto(null));
        List<Object> chat = new ArrayList<>();
        Player player = (Player) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("sendMessage")) {
                        chat.add(args[0]);
                    }
                    return null;
                });

        messages.sendConfiguredMessage(player, "no-permission");
        assertEquals(List.of(), chat);
        messages.sendConfiguredMessage(player, "trail-gone");
        assertEquals(List.of(messages.getMessage("trail-gone")), chat);
    }

    @Test
    void newServerGetsEveryFileOutOfTheJarInTheConfigFolder() throws IOException {
        configFile.saveDefaultFiles();

        for (String file : List.of("config.yml", BuiltIn.MENU, BuiltIn.SOUNDS, BuiltIn.SWITCHES, "lang/en.yml")) {
            assertEquals(BuiltIn.text(file), read(C + file), file);
            assertFalse(exists(file), file + " right in the folder of the plugin");
        }
        assertTrue(configFile.readConfigInto(null));
        // Nothing to complete, nothing to say.
        assertEquals(List.of(), console);
        assertFalse(exists("backups"));
    }

    @Test
    void fileLeftNextToTheConfigFolderStaysAndTheOneInItIsRead() throws IOException {
        configFile.saveDefaultFiles();
        // An older config.yml put back by hand, next to the folder: neither of the two goes.
        String own = BuiltIn.text("config.yml").replace("border-radius: 5", "border-radius: 9");
        write("config.yml", own);
        write("lang/xx.yml", "messages:\n  afk-ended: \"&cweg\"\n");

        assertTrue(configFile.readConfigInto(null));

        assertEquals(own, read("config.yml"));
        assertEquals(5, configFile.getConfig().getInt("camera-mode.border-radius"));
        assertTrue(said("config.yml is not read where it is any more, the one in config/ is."), String.valueOf(console));
        // One that the folder lacks moves in.
        assertEquals("messages:\n  afk-ended: \"&cweg\"\n", read(C + "lang/xx.yml"));
        assertTrue(said("Moved there: lang/xx.yml."), String.valueOf(console));
    }

    @Test
    void switchesOfTheLanguageInUseAreTakenOverAndThoseOfTheOthersGo() throws IOException {
        write(C + "config.yml", BuiltIn.text("config.yml").replace("language: en", "language: de"));
        write(C + BuiltIn.MENU, BuiltIn.text(BuiltIn.MENU));
        write(C + BuiltIn.SOUNDS, BuiltIn.text(BuiltIn.SOUNDS));
        String german = "messages:\n  afk-ended: \"&cInaktiv.\"\n\nmessage-settings:\n  battery-low: false\n";
        write(C + "lang/de.yml", german);
        write(C + "lang/en.yml", BuiltIn.text("lang-before-parts.yml").replace("  afk-ended: true\n",
                "  afk-ended: false\n"));

        assertTrue(configFile.readConfigInto(null));

        // The switches of the language in use, completed with those it lacked.
        YamlConfiguration switches = BuiltIn.yaml(read(C + BuiltIn.SWITCHES));
        assertEquals(false, switches.get("message-settings.battery-low"));
        assertTrue(switches.getBoolean("message-settings.afk-ended"));
        assertFalse(messages.isMessageEnabled("battery-low"));
        assertTrue(messages.isMessageEnabled("afk-ended"));
        // Out of both language files, which are kept as they were.
        assertEquals("messages:\n  afk-ended: \"&cInaktiv.\"\n", read(C + "lang/de.yml"));
        assertEquals(german, read("backups/lang/de.yml.bak"));
        assertFalse(BuiltIn.yaml(read(C + "lang/en.yml")).contains(Messages.SWITCHES));
        assertTrue(said("message-settings has a file of its own now: message-settings.yml. It was moved there out "
                + "of lang/de.yml"));
        assertTrue(said("lang/en.yml: message-settings was taken out, the switches that apply are in "
                + "message-settings.yml now - those of lang/en.yml were not in use."));
    }

    @Test
    void switchesStayInALanguageFileTheyCannotBeTakenOutOf() throws IOException {
        write(C + "config.yml", BuiltIn.text("config.yml").replace("language: en", "language: de"));
        write(C + BuiltIn.MENU, BuiltIn.text(BuiltIn.MENU));
        write(C + BuiltIn.SOUNDS, BuiltIn.text(BuiltIn.SOUNDS));
        // A document start: good YAML, but no file the updater dares to change.
        write(C + "lang/de.yml",
                "---\nmessages:\n  afk-ended: \"&cInaktiv.\"\nmessage-settings:\n  battery-low: false\n");

        assertTrue(configFile.readConfigInto(null));

        assertFalse(exists(C + BuiltIn.SWITCHES));
        // Read where they stand.
        assertFalse(messages.isMessageEnabled("battery-low"));
        assertTrue(said("message-settings has a file of its own now, message-settings.yml, but was left in "
                + "lang/de.yml"));
    }

    @Test
    void brokenFileOfAPartLeavesEverySettingAsItWas() throws IOException {
        configFile.saveDefaultFiles();
        assertTrue(configFile.readConfigInto(null));
        write(C + BuiltIn.MENU, BuiltIn.text(BuiltIn.MENU).replace("  access: menu", "  access: command")
                .replace("menu:\n", "menu:\n  - oops\n"));
        console.clear();

        assertFalse(configFile.readConfigInto(null));

        assertEquals("menu", configFile.getConfig().getString("menu.access"));
        assertTrue(said("The configuration has an error in menu.yml and was not applied"), String.valueOf(console));
    }

    @Test
    void valueYamlTakesForAnUnknownTypeIsAnErrorLikeAnyOther() throws IOException {
        configFile.saveDefaultFiles();
        assertTrue(configFile.readConfigInto(null));
        write(C + BuiltIn.MENU, BuiltIn.text(BuiltIn.MENU).replace("  access: menu", "  access: !command"));
        console.clear();

        assertFalse(configFile.readConfigInto(null));

        assertEquals("menu", configFile.getConfig().getString("menu.access"));
        assertTrue(said("The configuration has an error in menu.yml and was not applied"), String.valueOf(console));
    }

    @Test
    void deletedFileOfAPartComesBackWithTheNextReload() throws IOException {
        configFile.saveDefaultFiles();
        assertTrue(configFile.readConfigInto(null));
        Files.delete(folder.resolve(C + BuiltIn.SOUNDS));

        assertTrue(configFile.readConfigInto(null));

        assertEquals(BuiltIn.text(BuiltIn.SOUNDS), read(C + BuiltIn.SOUNDS));
        assertTrue(said("sounds.yml was missing and has been written anew with the default values."));
    }

    @Test
    void deletedConfigAndLanguageFileComeBackWithTheNextReload() throws IOException {
        configFile.saveDefaultFiles();
        assertTrue(configFile.readConfigInto(null));
        Files.delete(folder.resolve(C + "config.yml"));
        Files.delete(folder.resolve(C + "lang/en.yml"));

        assertTrue(configFile.readConfigInto(null));

        assertEquals(BuiltIn.text("config.yml"), read(C + "config.yml"));
        assertEquals(BuiltIn.text("lang/en.yml"), read(C + "lang/en.yml"));
        assertTrue(said("config.yml was missing and has been written anew with the default values."));
        assertTrue(said("lang/en.yml was missing and has been written anew with the default values."));
    }

    @Test
    void backupsOfOlderVersionsMoveIntoTheirFolderWithoutLosingOne() throws IOException {
        configFile.saveDefaultFiles();
        // As an older version left them: next to their files, right in the folder of the plugin.
        write("config.yml.bak", "# old config\n");
        write("lang/en.yml.bak", "# old language\n");
        write("lang/de.yml.bak", "# old translation\n");
        // And one that has a copy in the folder already: neither of the two goes.
        write("menu.yml.bak", "# older menu\n");
        write("backups/menu.yml.bak", "# newer menu\n");

        assertTrue(configFile.readConfigInto(null));

        assertEquals("# old config\n", read("backups/config.yml.bak"));
        assertEquals("# old language\n", read("backups/lang/en.yml.bak"));
        assertEquals("# old translation\n", read("backups/lang/de.yml.bak"));
        assertFalse(exists("config.yml.bak"));
        // The old folder of the language files goes with its last file.
        assertFalse(exists("lang"));
        assertEquals("# newer menu\n", read("backups/menu.yml.bak"));
        assertEquals("# older menu\n", read("menu.yml.bak"));
        // Nothing to say about it.
        assertEquals(List.of(), console);
    }

    // ---------------------------------------------------------------- helpers

    private boolean said(String piece) {
        return console.stream().anyMatch(line -> line.contains(piece));
    }

    private void write(String path, String text) throws IOException {
        Path file = folder.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    /**
     * A file of the data folder, with its lines ending in \n as those of
     * {@link BuiltIn#text}: on a checkout on Windows the files of the jar end
     * their lines in \r\n, and the plugin copies them as they are, or writes
     * a file anew with the line ending of config.yml. That each file keeps
     * its own is tested in ConfigPartsTest.
     */
    private String read(String path) throws IOException {
        return Files.readString(folder.resolve(path), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private boolean exists(String path) {
        return Files.exists(folder.resolve(path));
    }

    /** A plugin outside a server, on the constructor Bukkit has for that, with the classes and files of the jar. */
    private static final class TestPlugin extends JavaPlugin {

        @SuppressWarnings("deprecation")
        TestPlugin(File dataFolder) {
            super(new JavaPluginLoader(server()), new PluginDescriptionFile("CamFly", "test",
                    "de.elia.cameraplugin.camfly2.CameraPlugin"), dataFolder, new File(dataFolder, "CamFly.jar"));
        }

        /** A server that has a logger and nothing else. */
        private static Server server() {
            Logger logger = Logger.getLogger(ConfigFileTest.class.getName());
            // Silent: JavaPluginLoader tells it that it cannot set up its
            // LibraryLoader, which needs Maven classes only a server has - and
            // CamFly asks for no libraries. What the plugin says goes to the
            // handler of its own logger, see plugin().
            logger.setUseParentHandlers(false);
            return (Server) Proxy.newProxyInstance(Server.class.getClassLoader(), new Class<?>[]{Server.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getLogger" -> logger;
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        case "toString" -> "a server for the tests";
                        default -> method.getReturnType() == boolean.class ? false : null;
                    });
        }
    }
}
