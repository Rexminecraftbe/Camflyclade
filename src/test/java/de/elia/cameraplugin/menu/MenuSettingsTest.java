package de.elia.cameraplugin.menu;

import de.elia.cameraplugin.config.ConfigReader;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link MenuSettings}: how the players and the admins get at what the menu
 * offers - and that the admins are not sent to a menu that does not open.
 */
class MenuSettingsTest {

    private static ConfigReader reader(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return new ConfigReader(config);
    }

    /** The notes as {@code key path=value}, to compare in one go. */
    private static List<String> notes(ConfigReader reader) {
        return reader.getWarnings().stream()
                .map(issue -> issue.format(issue.getMessageKey() + " {path}={value} {other} {used}"))
                .toList();
    }

    private static MenuAccess admins(ConfigReader config) {
        return MenuSettings.readAdminAccess(config, MenuSettings.readPlayerAccess(config));
    }

    @Test
    void adminsGetAtTheirsAsTheFileSaysWhileThereIsAMenu() throws InvalidConfigurationException {
        ConfigReader menu = reader("menu:\n  access: menu\n  admin-access: menu\n");
        ConfigReader both = reader("menu:\n  access: both\n  admin-access: command\n");
        ConfigReader none = reader("other: 1\n");

        assertEquals(MenuAccess.MENU, admins(menu));
        assertEquals(MenuAccess.COMMAND, admins(both));
        assertEquals(MenuAccess.MENU, admins(none));
        assertEquals(List.of(), notes(menu));
        assertEquals(List.of(), notes(both));
        assertEquals(List.of(), notes(none));
    }

    @Test
    void menuForTheAdminsWithoutAMenuIsTheirCommandsWithANote() throws InvalidConfigurationException {
        ConfigReader config = reader("menu:\n  access: command\n  admin-access: menu\n");

        assertEquals(MenuAccess.COMMAND, admins(config));
        assertEquals(List.of("config-menu-off menu.admin-access=menu menu.access: command command"), notes(config));
    }

    @Test
    void adminsWithoutTheirKeyAndWithoutAMenuGetTheirCommandsAsWell() throws InvalidConfigurationException {
        ConfigReader config = reader("menu:\n  access: command\n");

        assertEquals(MenuAccess.COMMAND, admins(config));
        assertEquals(1, notes(config).size());
    }

    @Test
    void bothForTheAdminsWithoutAMenuStaysWithoutANote() throws InvalidConfigurationException {
        ConfigReader config = reader("menu:\n  access: command\n  admin-access: both\n");

        assertEquals(MenuAccess.BOTH, admins(config));
        assertEquals(List.of(), notes(config));
    }

    @Test
    void menuOffOfBeforeTheEighthTidyUpIsTheCommandsForTheAdminsAsWell() throws InvalidConfigurationException {
        ConfigReader config = reader("menu:\n  access: false\n  admin-access: false\n");

        assertEquals(MenuAccess.COMMAND, MenuSettings.readPlayerAccess(config));
        assertEquals(MenuAccess.COMMAND, admins(config));
        assertEquals(List.of("config-menu-off menu.admin-access=false menu.access: command command"), notes(config));
    }
}
