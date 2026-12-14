package de.elia.cameraplugin.webmap;

/**
 * The values of {@code web-map.cam-players}: where the web map shows a
 * player in camera mode - at the body, at the camera, or not at all.
 */
public enum CamPlayerPins {
    /** A pin where the body stands: where the player is, as far as the map was concerned before. */
    BODY,
    /** A pin where the camera flies. */
    CAMERA,
    /** No pin: the map shows the player in camera mode the way it does on its own. */
    OFF
}
