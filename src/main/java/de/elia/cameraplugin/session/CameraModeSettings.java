package de.elia.cameraplugin.session;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.config.NameStyle;
import de.elia.cameraplugin.config.SettingValues;
import de.elia.cameraplugin.display.GlowMode;
import de.elia.cameraplugin.display.NameMode;
import de.elia.cameraplugin.movement.BorderMode;
import de.elia.cameraplugin.movement.DistanceMode;
import de.elia.cameraplugin.movement.FlightMedium;
import de.elia.cameraplugin.visibility.VisibilityMode;
import org.bukkit.ChatColor;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The section {@code camera-mode} of the config file: how far the camera
 * gets and what holds it back, where it flies and in which game mode - and
 * the section {@code appearance}, who sees the camera player, his outline and
 * his name, which {@code camera-mode} had as well until the eleventh tidying
 * up, and whether mobs look at him, which it had until the fifteenth. Read anew with every load, see {@link de.elia.cameraplugin.config.CamSettings#cameraMode()}.
 */
public final class CameraModeSettings {

    /**
     * The switch that said whether {@code max-distance} held the camera at
     * all, before {@code max-distance-mode} had the value {@code false} for
     * it. The update of the file takes it out; only a file it could not
     * change still has it.
     */
    public static final String OLD_DISTANCE_SWITCH = "camera-mode.max-distance-enabled";

    /**
     * The old value of {@code camera-mode.border-mode} for no border at all,
     * which {@code max-distance-mode: false} and {@code cam-area.level: start}
     * say now. The update of the file writes those in its place; only a file
     * it could not change still has it, and is read as it was written.
     */
    public static final String OLD_BORDER_OFF = "false";

    /**
     * The smallest {@code camera-mode.border-radius}. A wall built nowhere
     * around the player stopped nobody, and was no border at all - a second
     * way of saying {@link #OLD_BORDER_OFF}.
     */
    public static final double MIN_BORDER_RADIUS = 1.0;

    /**
     * What {@code appearance.invisible} was called until it said what it
     * does, in {@code camera-mode}, where it stood then. Still read in a file
     * the update could not change.
     */
    public static final String OLD_INVISIBLE = "camera-mode.allow-invisibility-potion";

    /**
     * How the others see a camera player: who does, his invisibility, his
     * outline and his name - and since the fifteenth tidying up whether mobs
     * look at him, see {@link #MOBS_LOOK}. Part of {@link #OLD_APPEARANCE}
     * until the eleventh tidying up gave it a section of its own, next to the
     * other things the others see of him - his particles and the camera head.
     */
    public static final String APPEARANCE = "appearance";

    /** The section that had what {@link #APPEARANCE} has until then. */
    public static final String OLD_APPEARANCE = "camera-mode";

    /**
     * The keys that went from {@link #OLD_APPEARANCE} into {@link #APPEARANCE}
     * then, under the same names - those of the name one by one, as the
     * update moves only keys with a value. Still read where they were in a
     * file the update could not change.
     */
    public static final List<String> APPEARANCE_KEYS = List.of("player-visibility", "invisible", "glowing-outline",
            "outline-color", "name-visible", "name-mode", "name.through-walls", "name.view-distance",
            "name.background", "name.shadow", "name.scale");

    /**
     * Whether mobs look at a camera player. In {@link #APPEARANCE} since the
     * fifteenth tidying up, next to who else sees him: a mob that turns its
     * head to an invisible camera shows the others where it is. Until then it
     * stood in {@link #OLD_APPEARANCE}, at {@link #OLD_MOBS_LOOK}.
     */
    public static final String MOBS_LOOK = APPEARANCE + ".mobs-look-at-player";

    /**
     * Where {@link #MOBS_LOOK} stood until the fifteenth tidying up. The
     * update of the file moves it; only a file it could not change still has
     * it there, and is read as it was written.
     */
    public static final String OLD_MOBS_LOOK = OLD_APPEARANCE + ".mobs-look-at-player";

    /**
     * The block of the wall when {@code camera-mode.border-block} names one
     * that can be walked through. Air, water or grass built nobody a wall:
     * every border was gone with it - the distance, the areas, shut lava,
     * water and powder snow -, a third way of saying {@link #OLD_BORDER_OFF}
     * and one that hardly looked like it. Such a block is reported and the
     * barrier taken instead; the update of the file writes what it meant, see
     * {@link de.elia.cameraplugin.config.ConfigMigrations}.
     */
    public static final String SOLID_DEFAULT = "barrier";

    /** The block of the wall, see {@link #SOLID_DEFAULT}. */
    public static final String BORDER_BLOCK = "camera-mode.border-block";

    // Configurable values
    private double maxDistance;
    /** How max-distance holds the camera, {@code camera-mode.max-distance-mode}. */
    private DistanceMode distanceMode;
    /** What happens at the border of camera mode, {@code camera-mode.border-mode}. */
    private BorderMode borderMode;
    /** What the wall of the mode barrier is made of, {@code camera-mode.border-block}. */
    private BlockData borderBlock;
    /**
     * What the wall shows in place of water, lava and powder snow,
     * {@code camera-mode.border-block-water}, {@code -lava} and
     * {@code -powder-snow}.
     */
    private final Map<FlightMedium, BlockData> mediumBorderBlocks = new EnumMap<>(FlightMedium.class);
    /** How far around the player that wall is built, {@code camera-mode.border-radius}. */
    private double borderRadius;
    /**
     * Whether the border of {@code max-distance} and {@code cam-area} holds
     * the camera back at all.
     *
     * <p>{@code push-back} and {@code barrier} do - the wall is always of a
     * block that cannot be walked through, see {@link #SOLID_DEFAULT}. Only
     * the old value {@link #OLD_BORDER_OFF} leaves the camera free, in flight
     * and behind portals alike.</p>
     */
    private boolean bordersHold;
    private VisibilityMode playerVisibilityMode;
    /** Whether the camera player has the effect of invisibility, {@code appearance.invisible}. */
    private boolean invisible;
    private GlowMode glowMode;
    /** The colour of the outline, {@code appearance.outline-color}. */
    private ChatColor outlineColor;
    /** Whether the camera player carries a name of the plugin, {@code appearance.name-visible}. */
    private boolean playerNameVisible;
    /** How that name keeps to him, {@code appearance.name-mode}. */
    private NameMode playerNameMode;
    /** How the name over the camera player looks, the section {@code appearance.name}. */
    private NameStyle playerNameStyle;
    /** Whether the camera may fly into lava, {@code camera-mode.allow-lava-flight}. */
    private boolean allowLavaFlight;
    /** Whether the camera may fly into water, {@code camera-mode.allow-water-flight}. */
    private boolean allowWaterFlight;
    /** Whether the camera may fly into powder snow, {@code camera-mode.allow-powder-snow-flight}. */
    private boolean allowPowderSnowFlight;
    /** The mode the camera player flies in, {@code camera-mode.gamemode}. */
    private CamGameMode camGameMode;
    /** Whether mobs look at a camera player, {@code appearance.mobs-look-at-player}, see {@link #MOBS_LOOK}. */
    private boolean mobsLookAtPlayer;

    /**
     * Whether the border of {@code max-distance} and {@code cam-area} holds
     * the camera back at all, see the field of the same name.
     */
    public boolean bordersHold() {
        return bordersHold;
    }

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public CameraModeSettings(ConfigReader config, Messages messages, JavaPlugin plugin) {
        maxDistance = config.getDouble("camera-mode.max-distance", 100.0, 0.0);
        String distance = config.getChoice("camera-mode.max-distance-mode", "fixed", "fixed", "signal", "false")
                .toLowerCase(Locale.ROOT);
        distanceMode = switch (distance) {
            case "signal" -> DistanceMode.SIGNAL;
            case "false" -> DistanceMode.OFF;
            default -> DistanceMode.FIXED;
        };
        // Switched off with a key of its own before false was a value of the
        // mode. A file the update could not change says so there still.
        if (!config.getBoolean(OLD_DISTANCE_SWITCH, true)) {
            distanceMode = DistanceMode.OFF;
        }
        String border = config.getChoice("camera-mode.border-mode", "barrier",
                Map.of(OLD_BORDER_OFF, OLD_BORDER_OFF), "barrier", "push-back");
        borderMode = switch (border) {
            case "push-back" -> BorderMode.PUSH_BACK;
            case OLD_BORDER_OFF -> BorderMode.OFF;
            default -> BorderMode.BARRIER;
        };
        borderBlock = SettingValues.block(config, messages, BORDER_BLOCK, SOLID_DEFAULT);
        if (!borderBlock.getMaterial().isSolid()) {
            config.warnUnknownValue(BORDER_BLOCK, config.getString(BORDER_BLOCK, SOLID_DEFAULT),
                    messages.configMessage("config-allowed-solid-blocks"), SOLID_DEFAULT);
            borderBlock = SettingValues.parseBlock(SOLID_DEFAULT);
        }
        mediumBorderBlocks.clear();
        readMediumBorderBlock(config, messages, FlightMedium.WATER, "camera-mode.border-block-water", "blue_stained_glass");
        readMediumBorderBlock(config, messages, FlightMedium.LAVA, "camera-mode.border-block-lava", "magma_block");
        readMediumBorderBlock(config, messages, FlightMedium.POWDER_SNOW, "camera-mode.border-block-powder-snow",
                "snow_block");
        // No further than the server sends the world to a client, sixteen
        // blocks for each chunk of its view-distance: the client throws away
        // every block beyond that. A world with a smaller view-distance of
        // its own cuts it back further, see CamBorderWall.
        borderRadius = config.getDouble("camera-mode.border-radius", 5.0, MIN_BORDER_RADIUS,
                plugin.getServer().getViewDistance() * 16.0);
        bordersHold = borderMode != BorderMode.OFF;
        // What the others see of him stood under camera-mode until the
        // eleventh tidying up, and the keys with underscores got hyphens like
        // all others before; an older file is read as it was written.
        String visibility = config.getChoice(config.renamed("appearance.player-visibility",
                config.renamed("camera-mode.player-visibility", "camera-mode.player_visibility_mode")),
                "true", "cam", "true", "false").toLowerCase(Locale.ROOT);
        playerVisibilityMode = switch (visibility) {
            case "cam" -> VisibilityMode.CAM;
            case "false" -> VisibilityMode.NONE;
            default -> VisibilityMode.ALL;
        };
        // Called allow-invisibility-potion, which sounded like a potion the
        // player may drink, and allow_invisibility_potion before that.
        invisible = config.getBoolean(config.renamed("appearance.invisible", config.renamed(
                config.renamed("camera-mode.invisible", OLD_INVISIBLE),
                "camera-mode.allow_invisibility_potion")), true);
        String glow = config.getChoice(inAppearance(config, "appearance.glowing-outline"),
                "true", "true", "false", "sight").toLowerCase(Locale.ROOT);
        glowMode = switch (glow) {
            case "false" -> GlowMode.OFF;
            case "sight" -> GlowMode.SIGHT;
            default -> GlowMode.ALWAYS;
        };
        outlineColor = config.getChatColor(inAppearance(config, "appearance.outline-color"), ChatColor.AQUA);
        playerNameVisible = config.getBoolean(inAppearance(config, "appearance.name-visible"), true);
        playerNameMode = NameMode.byName(config.getChoice(inAppearance(config, "appearance.name-mode"),
                NameMode.FOLLOW.getConfigName(), NameMode.oldValues(), NameMode.configNames()));
        playerNameStyle = NameStyle.read(config, inAppearance(config, "appearance.name"), nameDefaultColor());
        allowLavaFlight = config.getBoolean(
                config.renamed("camera-mode.allow-lava-flight", "camera-mode.allow_lava_flight"), true);
        allowWaterFlight = config.getBoolean(
                config.renamed("camera-mode.allow-water-flight", "camera-mode.allow_water_flight"), true);
        allowPowderSnowFlight = config.getBoolean(
                config.renamed("camera-mode.allow-powder-snow-flight", "camera-mode.allow_powder_snow_flight"), true);
        String camMode = config.getChoice("camera-mode.gamemode",
                "adventure", "adventure", "survival", "creative", "keep").toLowerCase(Locale.ROOT);
        camGameMode = switch (camMode) {
            case "survival" -> CamGameMode.SURVIVAL;
            case "creative" -> CamGameMode.CREATIVE;
            case "keep" -> CamGameMode.KEEP;
            default -> CamGameMode.ADVENTURE;
        };
        mobsLookAtPlayer = config.getBoolean(config.renamed(MOBS_LOOK, OLD_MOBS_LOOK), false);
    }

    /**
     * Where a key of {@link #APPEARANCE} is read: there, or where it stood
     * until the eleventh tidying up while the file has it only there - one
     * the update could not change, see {@link ConfigReader#renamed}.
     *
     * @param path the key where it stands now, e.g. {@code appearance.name-mode}
     */
    private static String inAppearance(ConfigReader config, String path) {
        return config.renamed(path, OLD_APPEARANCE + path.substring(APPEARANCE.length()));
    }

    /**
     * Reads what the wall shows in place of water, lava or powder snow.
     *
     * <p>A block that can be walked through would leave a hole in the wall
     * right there. The wall takes its own block, {@code border-block}, in
     * such a place instead. A barrier stands under water, so with the barrier
     * as {@code border-block} an entry of {@code water} keeps the water as it
     * looks.</p>
     */
    private void readMediumBorderBlock(ConfigReader config, Messages messages, FlightMedium medium, String path, String def) {
        BlockData block = SettingValues.block(config, messages, path, def);
        mediumBorderBlocks.put(medium, block.getMaterial().isSolid() ? block : borderBlock.clone());
    }


    public double maxDistance() {
        return maxDistance;
    }

    /** A copy of the block the wall is made of, free to be changed by the caller. */
    public BlockData borderBlock() {
        return borderBlock.clone();
    }

    /** A copy of the block the wall shows in place of this medium, free to be changed by the caller. */
    public BlockData borderBlock(FlightMedium medium) {
        return mediumBorderBlocks.get(medium).clone();
    }

    public double borderRadius() {
        return borderRadius;
    }

    /**
     * Whether the wall of {@code border-mode: barrier} is built. Not under the
     * old value {@link #OLD_BORDER_OFF}, see {@link #bordersHold}.
     */
    public boolean buildsBorderWall() {
        return borderMode == BorderMode.BARRIER && bordersHold;
    }

    /**
     * Whether {@code max-distance} holds the camera back at a border: in the
     * mode {@code fixed}, and a border that holds. Under
     * {@code signal} it is the signal that holds it, see {@link #usesSignal()},
     * and there is no border at the distance.
     */
    public boolean limitsDistance() {
        return distanceMode == DistanceMode.FIXED && bordersHold;
    }

    /**
     * Whether the camera flies on a radio signal from its body,
     * {@code max-distance-mode: signal}.
     * Whatever {@code border-mode} says: the signal is no border, nothing is
     * run into at its end.
     */
    public boolean usesSignal() {
        return distanceMode == DistanceMode.SIGNAL;
    }

    public VisibilityMode visibilityMode() {
        return playerVisibilityMode;
    }

    /** Whether the camera player has the effect of invisibility, {@code appearance.invisible}. */
    public boolean invisible() {
        return invisible;
    }

    public GlowMode glowMode() {
        return glowMode;
    }

    /**
     * Whether anybody sees an outline around the camera player: with
     * {@code glowing-outline} on, and not in mode NONE, where nobody is meant
     * to see him at all.
     */
    public boolean showsOutline() {
        return glowMode != GlowMode.OFF && playerVisibilityMode != VisibilityMode.NONE;
    }

    /**
     * The colour of the outline, {@code appearance.outline-color}: one of the
     * sixteen colours of the chat, as the game takes it from the colour of
     * the team, see {@code NoCollisionTeam}.
     */
    public ChatColor outlineColor() {
        return outlineColor;
    }

    /**
     * The colour of the name over the camera player when
     * {@code player.name-format} starts without a colour code of its own:
     * that of the outline, the colour the camera player has in the tab list
     * as well - so the outline and the name over it look like one. White
     * where nobody sees an outline: the team has no colour then either, see
     * {@code NoCollisionTeam}.
     */
    private ChatColor nameDefaultColor() {
        return showsOutline() ? outlineColor : ChatColor.WHITE;
    }

    /**
     * Whether a camera player carries the name of {@code appearance.name} in
     * place of his own name tag. Not in mode NONE: nobody is meant to see him
     * there, and a name would give away where he is.
     */
    public boolean showsName() {
        return playerNameVisible && playerVisibilityMode != VisibilityMode.NONE;
    }

    public NameMode nameMode() {
        return playerNameMode;
    }

    public NameStyle nameStyle() {
        return playerNameStyle;
    }

    public boolean allowsLavaFlight() {
        return allowLavaFlight;
    }

    public boolean allowsWaterFlight() {
        return allowWaterFlight;
    }

    public boolean allowsPowderSnowFlight() {
        return allowPowderSnowFlight;
    }

    public CamGameMode gameMode() {
        return camGameMode;
    }

    public boolean mobsLookAtPlayer() {
        return mobsLookAtPlayer;
    }
}
