package de.elia.cameraplugin.webmap;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The link to one layer of the plugin on one web map on the server -
 * BlueMap, Dynmap or squaremap -: it puts pins on it, the public spots or
 * the players in camera mode, and takes them off again.
 */
interface MapLink {

    /** The name of the plugin of the map, as the server knows it. */
    String plugin();

    /** Sets up what the link needs once the map is there, e.g. a hook into its reloads. */
    default void start() throws ReflectiveOperationException {
    }

    /**
     * Puts these pins on the map, in place of those it showed before -
     * nothing at all when the list is empty. A map that already shows
     * exactly these may leave them as they are.
     */
    void show(List<MapPin> pins) throws ReflectiveOperationException;

    /**
     * Keeps the map's own point of exactly these players off it - the
     * players in camera mode, whom the pins of the plugin stand in for -,
     * and gives it back to whoever it kept off before and is not among them
     * any more. A player the map hid already, for a reason of its own, is
     * left to it: the link gives back only what it took. Only the link of
     * the players in camera mode is asked; a map that cannot hide a player
     * does nothing.
     *
     * @param players the id of each, with the name a map may go by
     */
    default void hidePlayers(Map<UUID, String> players) throws ReflectiveOperationException {
    }

    /**
     * Takes every pin of the layer off the map again, gives back the points
     * of the players it hid, and takes back the hooks of {@link #start()}.
     */
    void stop() throws ReflectiveOperationException;
}
