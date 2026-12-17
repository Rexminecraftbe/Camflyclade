package de.elia.cameraplugin.menu;

import java.util.EnumMap;
import java.util.Map;

/**
 * The buttons of the main page of {@code /cam menu}, each with its section
 * under {@code menu.buttons} and the item and slot it has out of the box.
 *
 * <p>{@code start} and {@code end} are never there at the same time - one
 * starts camera mode, the other ends it -, so they may share a slot; every
 * other button needs one of its own.</p>
 *
 * <p>back, resume, spots and follow stand from the left in the order the
 * line of {@code menu.access} and the config name them. Until the
 * seventeenth tidying up they stood the other way round, follow leftmost,
 * see {@link #oldDefaultSlot()}.</p>
 */
public enum MenuButton implements MenuSlot {
    NIGHT_VISION("nightvision", MenuIcon.NIGHT_VISION_POTION, 17),
    BACK("back", "ender_pearl", 9),
    RESUME("resume", "recovery_compass", 10),
    SPOTS("spots", "filled_map", 11),
    /** {@code /cam follow}, called {@code tour} before. */
    FOLLOW("follow", "saddle", 12, "tour"),
    PHOTO("photo", "painting", 14),
    TIME("time", "clock", 15),
    WEATHER("weather", "sunflower", 16),
    STATS("stats", "book", 21),
    START("start", MenuIcon.CAMERA_HEAD, 22),
    END("end", "barrier", 22),
    ADMIN("admin", "command_block", 23);

    /** How many slots the main page has: three rows. */
    public static final int SLOTS = 27;

    /** The slots of out of the box until the seventeenth tidying up, of the buttons that have moved since. */
    private static final Map<MenuButton, Integer> OLD_SLOTS =
            new EnumMap<>(Map.of(BACK, 11, RESUME, 12, SPOTS, 10, FOLLOW, 9));

    private final String key;
    private final String defaultItem;
    private final int defaultSlot;
    private final String oldKey;

    MenuButton(String key, String defaultItem, int defaultSlot) {
        this(key, defaultItem, defaultSlot, null);
    }

    MenuButton(String key, String defaultItem, int defaultSlot, String oldKey) {
        this.key = key;
        this.defaultItem = defaultItem;
        this.defaultSlot = defaultSlot;
        this.oldKey = oldKey;
    }

    /** Its section under {@code menu.buttons}. */
    @Override
    public String key() {
        return key;
    }

    @Override
    public String oldKey() {
        return oldKey;
    }

    @Override
    public String defaultItem() {
        return defaultItem;
    }

    @Override
    public int defaultSlot() {
        return defaultSlot;
    }

    @Override
    public int oldDefaultSlot() {
        return OLD_SLOTS.getOrDefault(this, -1);
    }

    /** Whether two buttons may stand in the same slot: only start and end, which are never there together. */
    @Override
    public boolean mayShareWith(MenuSlot other) {
        return (this == START && other == END) || (this == END && other == START);
    }
}
