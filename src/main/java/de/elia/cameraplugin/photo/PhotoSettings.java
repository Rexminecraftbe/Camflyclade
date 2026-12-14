package de.elia.cameraplugin.photo;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.SettingValues;

import java.util.List;

/**
 * The section {@code photo-mode} of the config file, for {@code /cam photo}.
 * See {@link de.elia.cameraplugin.config.CamSettings#photo()}.
 *
 * <p>What photo mode hides is no longer up to the server: since the tenth
 * tidying up each player picks it for himself, see {@link PhotoKind}, and
 * {@code hide-players}, {@code hide-bodies}, {@code hide-mobs} and
 * {@code hide-items} are taken out of an older file,
 * {@link #OLD_KEYS}.</p>
 */
public final class PhotoSettings {

    /** What the section held before each player picked for himself, taken out of an older file. */
    public static final List<String> OLD_KEYS = List.of("photo-mode.hide-players", "photo-mode.hide-bodies",
            "photo-mode.hide-mobs", "photo-mode.hide-items");

    /** Whether {@code /cam photo} is there, {@code photo-mode.enabled}. */
    private final boolean photoModeEnabled;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public PhotoSettings(ConfigReader config) {
        photoModeEnabled = SettingValues.menuFeature(config, "photo-mode.enabled");
    }

    public boolean enabled() {
        return photoModeEnabled;
    }
}
