package de.elia.cameraplugin.webmap;

import java.util.List;
import java.util.UUID;

/**
 * One pin as a web map shows it: a public spot, or a player in camera mode
 * at the camera or the body - where it is, with a name and, on a click,
 * what it is.
 *
 * @param id     what the map knows the pin by, never two the same
 * @param world  the name of the world it lies in
 * @param label  its name on the map, plain text
 * @param detail what a click on it shows, as HTML
 * @param kind   what it stands for, which picks its icon
 * @param player the player of a pin of camera mode, whose head BlueMap shows; {@code null} for a spot
 * @param color  the colour of its name as {@code 0xRRGGBB}, where a map shows it on a dark ground:
 *               that of the name over the body or the camera in the game; {@code null} for the
 *               map's own
 */
record MapPin(String id, String world, double x, double y, double z, String label, String detail, Kind kind,
              UUID player, Integer color) {

    /** What a pin stands for. */
    enum Kind {
        /** A public spot. */
        SPOT,
        /** The camera of a player in camera mode. */
        CAMERA,
        /** The body a player in camera mode left behind. */
        BODY
    }

    /** Whether any of these pins lies in the world of that name. */
    static boolean anyIn(List<MapPin> pins, String world) {
        for (MapPin pin : pins) {
            if (pin.world().equals(world)) {
                return true;
            }
        }
        return false;
    }

    /** A pin of a public spot. */
    static MapPin spot(String id, String world, double x, double y, double z, String label, String detail) {
        return new MapPin(id, world, x, y, z, label, detail, Kind.SPOT, null, null);
    }
}
