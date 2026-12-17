package de.elia.cameraplugin.menu;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.config.SettingValues;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The section {@code menu} of the config file, for {@code /cam menu}: who
 * gets the menu and who the commands, and where its buttons stand with which
 * item. See {@link de.elia.cameraplugin.config.CamSettings#menu()}.
 */
public final class MenuSettings {

    /** How the players get at back, spot, photo and the rest, {@code menu.access}. */
    private MenuAccess menuAccess;
    /** How admins get at list, stop, ban, trail and the rest, {@code menu.admin-access}. */
    private MenuAccess adminAccess;
    /** What each button of the main page of the menu shows, {@code menu.buttons.<button>.item}. */
    private final Map<MenuButton, MenuIcon> menuIcons = new EnumMap<>(MenuButton.class);
    /** Where it stands, {@code menu.buttons.<button>.slot}. */
    private final Map<MenuButton, Integer> menuSlots = new EnumMap<>(MenuButton.class);
    /** The same for the admin page, {@code menu.admin-buttons}. */
    private final Map<AdminButton, MenuIcon> adminIcons = new EnumMap<>(AdminButton.class);
    private final Map<AdminButton, Integer> adminSlots = new EnumMap<>(AdminButton.class);

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public MenuSettings(ConfigReader config, Messages messages) {
        menuAccess = readPlayerAccess(config);
        adminAccess = readAdminAccess(config, menuAccess);
        readButtons(config, messages, "menu.buttons", MenuButton.values(), menuIcons, menuSlots);
        readButtons(config, messages, "menu.admin-buttons", AdminButton.values(), adminIcons, adminSlots);
    }

    /** How admins get at list, stop, ban, trail and the rest. */
    public static final String ADMIN_ACCESS = "menu.admin-access";

    /**
     * What the value false of {@code menu.access} counts as since the eighth
     * tidying up, when it switched off everything the players get at there:
     * command - there was no {@code /cam menu} either -, with the switch of
     * each of them off, see {@link SettingValues#menuFeature}.
     */
    public static final Map<String, String> OLD_ACCESS_OFF = Map.of("false", "command");

    /**
     * What the value false of {@code menu.admin-access} counts as since the
     * eighth tidying up: the default, as the rights say who gets at it.
     */
    public static final Map<String, String> OLD_ADMIN_ACCESS_OFF = Map.of("false", "menu");

    /** Reads how the players get at back, spot, photo and the rest, {@code menu.access}. */
    static MenuAccess readPlayerAccess(ConfigReader config) {
        return readMenuAccess(config, SettingValues.MENU_ACCESS, OLD_ACCESS_OFF);
    }

    /**
     * Reads how admins get at list, stop, ban and the rest,
     * {@code menu.admin-access}. Their page is a page of {@code /cam menu}:
     * while {@code menu.access: command} switches that off, menu would send
     * them to a menu that does not open. Their commands go instead, and the
     * reader notes it.
     *
     * @param players how the players get at theirs, {@link #readPlayerAccess}
     */
    static MenuAccess readAdminAccess(ConfigReader config, MenuAccess players) {
        MenuAccess admins = readMenuAccess(config, ADMIN_ACCESS, OLD_ADMIN_ACCESS_OFF);
        if (admins == MenuAccess.MENU && !players.allowsMenu()) {
            config.warnMenuOff(ADMIN_ACCESS, config.getString(ADMIN_ACCESS, "menu"),
                    SettingValues.MENU_ACCESS + ": command", "command");
            return MenuAccess.COMMAND;
        }
        return admins;
    }

    /**
     * Reads how something is got at, the values menu, both and command - and
     * false of before the eighth tidying up as {@code oldOff} says, the way
     * the update of the file writes it.
     */
    private static MenuAccess readMenuAccess(ConfigReader config, String path, Map<String, String> oldOff) {
        String access = config.getChoice(path, "menu", oldOff, "menu", "both", "command");
        return switch (access) {
            case "both" -> MenuAccess.BOTH;
            case "command" -> MenuAccess.COMMAND;
            default -> MenuAccess.MENU;
        };
    }

    /**
     * Reads a section of buttons, {@code menu.buttons} or
     * {@code menu.admin-buttons}: the item and the slot of each, see
     * {@link #readSlots} for the slots.
     */
    private <B extends MenuSlot> void readButtons(ConfigReader config, Messages messages, String section, B[] buttons,
                                                  Map<B, MenuIcon> icons, Map<B, Integer> slots) {
        icons.clear();
        String allowed = messages.configMessage("config-allowed-menu-items");
        for (B button : buttons) {
            String path = path(config, section, button);
            String raw = config.getString(path + ".item", button.defaultItem());
            MenuIcon icon = MenuIcon.parse(raw);
            if (icon == null) {
                config.warnUnknownValue(path + ".item", raw, allowed, button.defaultItem());
                icon = MenuIcon.parse(button.defaultItem());
            }
            icons.put(button, icon);
        }
        slots.clear();
        slots.putAll(readSlots(config, section, buttons));
    }

    /**
     * Reads the slots of a section of buttons. A slot that another button of
     * the same page has taken already - other than start and end, which are
     * never there together - is noted, and the button goes to its own slot of
     * out of the box, or the first one free.
     *
     * <p>A button that moved ({@link MenuSlot#oldDefaultSlot()}) and whose
     * slot the file leaves out has its old slot of out of the box, while
     * another one that moved with it still stands at its old one - as the
     * update of the file writes it.</p>
     */
    static <B extends MenuSlot> Map<B, Integer> readSlots(ConfigReader config, String section, B[] buttons) {
        boolean oldPlaces = false;
        for (B button : buttons) {
            if (button.oldDefaultSlot() >= 0
                    && config.holds(path(config, section, button) + ".slot", button.oldDefaultSlot())) {
                oldPlaces = true;
            }
        }
        Map<B, Integer> slots = new LinkedHashMap<>();
        for (B button : buttons) {
            String path = path(config, section, button) + ".slot";
            int own = oldPlaces && button.oldDefaultSlot() >= 0 ? button.oldDefaultSlot() : button.defaultSlot();
            int slot = config.isSet(path) ? config.getInt(path, own, 0, MenuButton.SLOTS - 1) : own;
            B other = slotTakenBy(slots, button, slot);
            if (other != null) {
                int free = slotTakenBy(slots, button, own) == null ? own : 0;
                while (slotTakenBy(slots, button, free) != null) {
                    free++;
                }
                config.warnSlotTaken(path, slot, section + "." + other.key() + ".slot", free);
                slot = free;
            }
            slots.put(button, slot);
        }
        return slots;
    }

    /** Where the file has a button: its section, or the one of its old name while the file has only that. */
    private static String path(ConfigReader config, String section, MenuSlot button) {
        return button.oldKey() == null ? section + "." + button.key()
                : config.renamed(section + "." + button.key(), section + "." + button.oldKey());
    }

    /** The button that has this slot already and may not share it with this one, or {@code null}. */
    private static <B extends MenuSlot> B slotTakenBy(Map<B, Integer> slots, B button, int slot) {
        for (Map.Entry<B, Integer> entry : slots.entrySet()) {
            if (entry.getValue() == slot && !button.mayShareWith(entry.getKey())) {
                return entry.getKey();
            }
        }
        return null;
    }

    public MenuAccess access() {
        return menuAccess;
    }

    public MenuAccess adminAccess() {
        return adminAccess;
    }

    /** What a button of the main page of the menu shows. */
    public MenuIcon icon(MenuButton button) {
        return menuIcons.get(button);
    }

    /** Where a button of the main page of the menu stands, 0 being the top left. */
    public int slot(MenuButton button) {
        return menuSlots.get(button);
    }

    /** What a button of the admin page of the menu shows. */
    public MenuIcon adminIcon(AdminButton button) {
        return adminIcons.get(button);
    }

    /** Where a button of the admin page of the menu stands. */
    public int adminSlot(AdminButton button) {
        return adminSlots.get(button);
    }
}
