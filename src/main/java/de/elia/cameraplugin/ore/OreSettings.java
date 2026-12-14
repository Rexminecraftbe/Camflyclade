package de.elia.cameraplugin.ore;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.Messages;
import de.elia.cameraplugin.config.SettingValues;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The section {@code hide-ores} of the config file: which ores a camera
 * player sees as plain stone, and where. See {@link de.elia.cameraplugin.config.CamSettings#hideOres()}.
 *
 * <p>Until the tenth tidying up it had {@code where: biomes} as well, with a
 * list {@code biomes}: the ores of these biomes alone, under the sky or not.
 * Out of the box they were the caves the game has as biomes of their own -
 * the very ones {@code cam-area.forbidden-biomes} keeps the camera out of -,
 * and an ordinary cave kept its ores. The caves of {@code where: caves} hold
 * them all, so that is the one way now; the update takes both keys out, see
 * {@link #OLD_KEYS}.</p>
 */
public final class OreSettings {

    /** The brightest light the game has, sky or block. */
    private static final int MAX_LIGHT = 15;

    /** The word of {@code hide-ores.max-y} for no limit at all, as for every other setting that is off. */
    private static final String NO_LIMIT = "false";

    /**
     * What the file said for no limit before it was {@code false}. YAML reads
     * an {@code off} without quotes as {@code false} anyway; this is the one
     * in quotes.
     */
    private static final String OLD_NO_LIMIT = "off";

    /**
     * The keys of {@code where: biomes} that went in the tenth tidying up. A
     * file the update could not change still has them; they are reported
     * there as keys the plugin does not know, and the ores of every cave are
     * hidden.
     */
    public static final List<String> OLD_KEYS = List.of("hide-ores.where", "hide-ores.biomes");

    /** The ores of the game and what they look like for a camera player, as the file built into the jar has them. */
    private static final Map<String, String> DEFAULT_ORE_COVERS = defaultOreCovers();

    /** Whether a camera player sees the ores of caves as stone, {@code hide-ores.enabled}. */
    private boolean hideOres;
    /** What each ore looks like for him, {@code hide-ores.blocks}, in the order of the file. */
    private final Map<Material, BlockData> oreCovers = new LinkedHashMap<>();
    /** The most sky light an ore may have at its open side and still count as one of a cave, {@code hide-ores.max-sky-light}. */
    private int oreMaxSkyLight;
    /** The highest ore that is hidden, {@code hide-ores.max-y}; {@link Integer#MAX_VALUE} for no limit. */
    private int oreMaxY;

    /**
     * Reads the section from the config file. What does not fit is replaced
     * and noted in the reader, see {@link ConfigReader#getWarnings()}.
     */
    public OreSettings(ConfigReader config, Messages messages) {
        hideOres = config.getBoolean("hide-ores.enabled", true);
        readOreCovers(config, messages);
        oreMaxSkyLight = config.getInt("hide-ores.max-sky-light", 0, 0, MAX_LIGHT);
        oreMaxY = readOreMaxY(config, messages);
    }

    /**
     * Reads {@code hide-ores.blocks}: each ore with the block it looks like
     * for a camera player. An ore or a block that is none - mistyped, an
     * item, a block of a newer version - is reported, and the entry left
     * out. Without the section at all, the ores of the game as the file
     * built into the jar has them.
     */
    private void readOreCovers(ConfigReader config, Messages messages) {
        oreCovers.clear();
        String path = "hide-ores.blocks";
        Map<String, String> entries = config.getNames(path);
        if (!config.has(path)) {
            entries = DEFAULT_ORE_COVERS;
        }
        String allowed = messages.configMessage("config-allowed-blocks");
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            Material ore = Material.matchMaterial(entry.getKey().trim());
            if (ore == null || !ore.isBlock() || ore.isAir()) {
                config.warnUnknownEntry(path, entry.getKey());
                continue;
            }
            BlockData cover = SettingValues.parseBlock(entry.getValue());
            if (cover == null) {
                config.warnUnknownValue(path + "." + entry.getKey(), entry.getValue(), allowed, "-");
                continue;
            }
            oreCovers.put(ore, cover);
        }
    }

    /**
     * Reads {@code hide-ores.max-y}: the height of the highest ore that is
     * hidden, out of the box 15 - where the diamonds begin -, or
     * {@code false} for ores of every height.
     */
    private int readOreMaxY(ConfigReader config, Messages messages) {
        String path = "hide-ores.max-y";
        String raw = config.getString(path, "15").trim();
        Integer height = maxY(raw);
        if (height == null) {
            config.warnUnknownValue(path, raw, messages.configMessage("config-allowed-height"), "15");
            return 15;
        }
        return height;
    }

    /**
     * The height a value of {@code hide-ores.max-y} stands for, as
     * {@link ConfigReader#getString} hands it over: a whole number, or
     * {@link Integer#MAX_VALUE} for {@code false} - also an {@code off}
     * without quotes, which YAML reads as {@code false} - and an
     * {@code "off"} in quotes.
     *
     * @return the height, or {@code null} when the value is none of these
     */
    static Integer maxY(String raw) {
        String value = raw.trim();
        if (value.equalsIgnoreCase(NO_LIMIT) || value.equalsIgnoreCase(OLD_NO_LIMIT)) {
            return Integer.MAX_VALUE;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Map<String, String> defaultOreCovers() {
        Map<String, String> covers = new LinkedHashMap<>();
        for (String ore : List.of("coal", "iron", "copper", "gold", "redstone", "lapis", "emerald", "diamond")) {
            covers.put(ore + "_ore", "stone");
            covers.put("deepslate_" + ore + "_ore", "deepslate");
        }
        covers.put("raw_iron_block", "tuff");
        covers.put("raw_copper_block", "granite");
        covers.put("ancient_debris", "netherrack");
        return Collections.unmodifiableMap(covers);
    }

    /** Whether a camera player sees the ores of caves as stone, {@code hide-ores.enabled}. */
    public boolean enabled() {
        return hideOres && !oreCovers.isEmpty();
    }

    /** What each ore looks like for a camera player, {@code hide-ores.blocks}; not to be changed. */
    public Map<Material, BlockData> covers() {
        return Collections.unmodifiableMap(oreCovers);
    }

    /**
     * The most sky light the open side of an ore may have for it to count
     * as one of a cave, {@code hide-ores.max-sky-light}: 0 out of the box,
     * the dark of a cave; at 15 the sky does not matter at all.
     */
    public int maxSkyLight() {
        return oreMaxSkyLight;
    }

    /**
     * The height of the highest ore that is hidden, {@code hide-ores.max-y};
     * {@link Integer#MAX_VALUE} while every height is.
     */
    public int maxY() {
        return oreMaxY;
    }
}
