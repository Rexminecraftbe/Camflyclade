package de.elia.cameraplugin.ban;

import de.elia.cameraplugin.log.ConsoleLog;
import de.elia.cameraplugin.spot.SpotBans;
import de.elia.cameraplugin.tour.TourBans;
import org.bukkit.Server;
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
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The three files of bans with a line an admin wrote by hand and YAML cannot
 * read: {@code reason: !Griefing} is an unknown type for it, and it says so
 * with another exception than for a line that is no YAML at all. The plugin
 * starts all the same, and the file is put aside with everything in it.
 */
class BrokenBanFilesTest {

    private static final UUID SOMEBODY = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final String TEXT = "players:\n  " + SOMEBODY + ":\n    name: Alex\n    until: 0\n"
            + "    reason: !Griefing\n";

    @TempDir
    Path folder;

    private JavaPlugin plugin;

    @BeforeEach
    void plugin() {
        plugin = new TestPlugin(folder.toFile());
        plugin.getLogger().setUseParentHandlers(false);
    }

    @Test
    void bansWithAnUnknownTypeArePutAside() throws IOException {
        write("bans.yml");
        BanList bans = new BanList(plugin, new ConsoleLog(plugin));

        bans.load();

        assertNull(bans.get(SOMEBODY));
        assertPutAside("bans.yml");
    }

    @Test
    void spotBansWithAnUnknownTypeArePutAside() throws IOException {
        write("spot-bans.yml");
        SpotBans bans = new SpotBans(plugin, new ConsoleLog(plugin));

        bans.load();

        assertNull(bans.get(SOMEBODY));
        assertPutAside("spot-bans.yml");
    }

    @Test
    void tourBansWithAnUnknownTypeArePutAside() throws IOException {
        write("tour-bans.yml");
        TourBans bans = new TourBans(plugin, new ConsoleLog(plugin));

        bans.load();

        assertNull(bans.get(SOMEBODY));
        assertPutAside("tour-bans.yml");
    }

    // ---------------------------------------------------------------- helpers

    private Path file(String name) {
        return folder.resolve("playerdata").resolve(name);
    }

    private void write(String name) throws IOException {
        Files.createDirectories(file(name).getParent());
        Files.writeString(file(name), TEXT, StandardCharsets.UTF_8);
    }

    private void assertPutAside(String name) throws IOException {
        assertFalse(Files.exists(file(name)));
        assertEquals(TEXT, Files.readString(file(name + ".broken"), StandardCharsets.UTF_8));
    }

    /** A plugin outside a server, on the constructor Bukkit has for that. */
    private static final class TestPlugin extends JavaPlugin {

        @SuppressWarnings("deprecation")
        TestPlugin(File dataFolder) {
            super(new JavaPluginLoader(server()), new PluginDescriptionFile("CamFly", "test",
                    "de.elia.cameraplugin.camfly2.CameraPlugin"), dataFolder, new File(dataFolder, "CamFly.jar"));
        }

        /** A server that has a logger and nothing else. */
        private static Server server() {
            Logger logger = Logger.getLogger(BrokenBanFilesTest.class.getName());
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
