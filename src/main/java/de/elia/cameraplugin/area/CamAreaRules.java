package de.elia.cameraplugin.area;

import de.elia.cameraplugin.config.ConfigReader;
import de.elia.cameraplugin.config.Messages;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.structure.GeneratedStructure;
import org.bukkit.generator.structure.StructurePiece;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Where camera mode is allowed at all: the section {@code cam-area} of the
 * config file.
 *
 * <p>The lists are not all read from the same side. The forbidden ones name
 * the places camera mode is not allowed in, {@code dimensions} names the
 * dimensions it is allowed in. That keeps every one of them short: there are
 * hundreds of biomes and dozens of structures but only three dimensions.
 * An empty list forbids nothing; there is no switch besides it.</p>
 *
 * <p>Worlds are named in {@code forbidden-worlds} by the name of their folder,
 * for the worlds a server sets up itself - a lobby, a world for an event -,
 * which no dimension tells apart from the others.</p>
 *
 * <p>Structures are named in two lists, which decide how closely they are
 * measured: {@code forbidden-structures-box} takes the whole box a structure
 * occupies, {@code forbidden-structures-components} only the boxes of its
 * single pieces. The nether fortress is the reason for the second one - its
 * box holds far more empty nether than fortress. Out of the box the ones
 * hostile mobs live in are named, each in the list that fits it: the pieces of
 * a mansion leave some of its rooms and corridors open to the camera, the
 * whole box of a fortress would be most of the nether around it.</p>
 *
 * <p>This class only says whether a spot is forbidden, see
 * {@link #forbiddenArea(Location)}. What follows from that - no start, or no
 * start and no way in - is decided by {@link AreaRuleLevel}.</p>
 */
public final class CamAreaRules {

    /** The name each dimension carries in the config file. */
    private static final Map<World.Environment, String> DIMENSIONS =
            new EnumMap<>(World.Environment.class);

    static {
        DIMENSIONS.put(World.Environment.NORMAL, "overworld");
        DIMENSIONS.put(World.Environment.NETHER, "nether");
        DIMENSIONS.put(World.Environment.THE_END, "end");
    }

    /** The dimensions camera mode is allowed in out of the box. */
    private static final Set<String> ALLOWED_BY_DEFAULT = Set.of("overworld", "nether", "end");

    /**
     * The switches of the three lists, until an empty list said the same. The
     * update of the file takes them out; only a file it could not change still
     * has them, and is read as it was written.
     */
    public static final List<String> OLD_SWITCHES = List.of("cam-area.biomes-enabled",
            "cam-area.structures-enabled", "cam-area.worlds-enabled");

    /** The structures forbidden out of the box as a whole: compact ones that hostile mobs live in. */
    private static final List<String> DEFAULT_BOX_STRUCTURES =
            List.of("monument", "swamp_hut", "pillager_outpost", "mansion", "bastion_remnant");

    /** The ones forbidden piece by piece: far apart, with a lot of world between the pieces. */
    private static final List<String> DEFAULT_COMPONENT_STRUCTURES =
            List.of("fortress", "ancient_city", "trial_chambers", "end_city");

    /**
     * How many chunks the structure lookup keeps at once, some 50 KB: enough
     * for the chunks around every camera on a busy server, the least recently
     * used one giving way first.
     */
    private static final int REMEMBERED_CHUNKS = 256;

    private AreaRuleLevel level = AreaRuleLevel.START_AND_FLIGHT;
    /** Whether the list of biomes counts: off only by its old switch, see {@link #OLD_SWITCHES}. */
    private boolean biomesEnabled = true;
    /** The same for the two lists of structures. */
    private boolean structuresEnabled = true;
    /** The same for the list of worlds. */
    private boolean worldsEnabled = true;
    /** The names of the forbidden worlds, in small letters: the server does not tell them apart by case. */
    private final Set<String> forbiddenWorlds = new HashSet<>();
    private final Set<NamespacedKey> forbiddenBiomes = new HashSet<>();
    private final Set<NamespacedKey> boxStructures = new HashSet<>();
    private final Set<NamespacedKey> componentStructures = new HashSet<>();
    private final Set<World.Environment> allowedDimensions =
            EnumSet.noneOf(World.Environment.class);

    /**
     * What has already been worked out for a chunk, the least recently used
     * entry giving way first once {@link #REMEMBERED_CHUNKS} is reached.
     * Worth keeping because a structure does not move: it is placed once while
     * the chunk is generated and stays as it is. Only one that is set
     * afterwards, by hand or by another plugin, is missed until the next
     * {@code /cam reload}, which empties this.
     */
    private final Map<ChunkKey, List<ForbiddenStructure>> knownChunks =
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(
                        Map.Entry<ChunkKey, List<ForbiddenStructure>> eldest) {
                    return size() > REMEMBERED_CHUNKS;
                }
            };

    /** One chunk of one world. */
    private record ChunkKey(UUID world, int x, int z) {
    }

    /** A forbidden structure reaching into a chunk, with the boxes to test against. */
    private record ForbiddenStructure(NamespacedKey key, List<BoundingBox> boxes) {
    }

    /**
     * Where an area gets the name it goes by in the messages to the player,
     * see {@link #forbiddenArea}.
     */
    private final Messages messages;

    public CamAreaRules(Messages messages) {
        this.messages = messages;
    }

    /** Reads the whole section out of the config file. */
    public void load(ConfigReader config) {
        level = AreaRuleLevel.byName(config.getChoice("cam-area.level", AreaRuleLevel.START_AND_FLIGHT.getConfigName(),
                AreaRuleLevel.oldValues(), AreaRuleLevel.configNames()));
        // An empty list forbids nothing. The lists of a file that still has
        // the old switch off are read all the same, so that a mistyped name
        // is reported now.
        biomesEnabled = config.getBoolean(OLD_SWITCHES.get(0), true);
        readKeys(config, "cam-area.forbidden-biomes", List.of(),
                Registry.BIOME, forbiddenBiomes);
        structuresEnabled = config.getBoolean(OLD_SWITCHES.get(1), true);
        readKeys(config, "cam-area.forbidden-structures-box", DEFAULT_BOX_STRUCTURES,
                Registry.STRUCTURE, boxStructures);
        readKeys(config, "cam-area.forbidden-structures-components", DEFAULT_COMPONENT_STRUCTURES,
                Registry.STRUCTURE, componentStructures);
        dropStructuresInBothLists(config);
        knownChunks.clear();
        allowedDimensions.clear();
        for (Map.Entry<World.Environment, String> dimension : DIMENSIONS.entrySet()) {
            boolean allowed = config.getBoolean("cam-area.dimensions." + dimension.getValue(),
                    ALLOWED_BY_DEFAULT.contains(dimension.getValue()));
            if (allowed) {
                allowedDimensions.add(dimension.getKey());
            }
        }
        worldsEnabled = config.getBoolean(OLD_SWITCHES.get(2), true);
        readWorlds(config);
    }

    /**
     * Reads {@code cam-area.forbidden-worlds}. The names are not looked up:
     * a world may well be loaded only later, by another plugin, and is to be
     * kept out all the same. Only an empty entry is reported, it names none.
     */
    private void readWorlds(ConfigReader config) {
        forbiddenWorlds.clear();
        for (String entry : config.getStringList("cam-area.forbidden-worlds", List.of())) {
            String name = entry.trim();
            if (name.isEmpty()) {
                config.warnUnknownEntry("cam-area.forbidden-worlds", entry);
                continue;
            }
            forbiddenWorlds.add(name.toLowerCase(Locale.ROOT));
        }
    }

    public AreaRuleLevel getLevel() {
        return level;
    }

    /**
     * The area that keeps camera mode out of this spot. The world is asked
     * first: whoever is not allowed to be in the Nether at all does not need to
     * hear which of its biomes or structures he is standing in. Of the other
     * two the biome comes first, as it does in the config file.
     *
     * @return the name of the world, dimension, biome or structure, the way
     *         the language file calls it under {@code area-world},
     *         {@code dimension-names}, {@code biome-names} and
     *         {@code structure-names}, or {@code null} when camera mode is
     *         allowed there
     */
    public String forbiddenArea(Location location) {
        World world = location == null ? null : location.getWorld();
        if (world == null) {
            return null;
        }
        String whole = forbiddenWorld(location);
        if (whole != null) {
            return whole;
        }
        String biome = forbiddenBiome(world, location.getBlockX(), location.getBlockY(), location.getBlockZ());
        return biome != null ? biome : forbiddenStructure(world, location);
    }

    /**
     * Whether any biome or structure is forbidden at all. Without one there is
     * nothing to look for block by block, see {@link #blockLookup(World)}.
     */
    public boolean forbidsBlocks() {
        return (biomesEnabled && !forbiddenBiomes.isEmpty())
                || (structuresEnabled && (!boxStructures.isEmpty() || !componentStructures.isEmpty()));
    }

    /**
     * A lookup for many blocks of one world in a row, the way the wall of
     * {@code border-mode: barrier} asks: every block around the player, each
     * time the player crosses into the next one.
     */
    public BlockLookup blockLookup(World world) {
        return new BlockLookup(world);
    }

    /**
     * The world of this spot, when camera mode is not allowed in it at all:
     * by its name, {@code forbidden-worlds}, or by its dimension,
     * {@code dimensions}. Asked on its own by the portal rules: a portal into
     * a forbidden world does not let a camera player through in the first
     * place, while a portal standing in a forbidden biome or structure does
     * and brings him back.
     *
     * @return the name of the world, the way {@code area-world} in the
     *         language file puts it, or of its dimension, the way
     *         {@code dimension-names} calls it, or {@code null} when camera
     *         mode is allowed in it
     */
    public String forbiddenWorld(Location location) {
        World world = location == null ? null : location.getWorld();
        if (world == null) {
            return null;
        }
        if (worldsEnabled && forbiddenWorlds.contains(world.getName().toLowerCase(Locale.ROOT))) {
            return messages.getMessage("area-world").replace("{world}", world.getName());
        }
        String dimension = DIMENSIONS.get(world.getEnvironment());
        // A world carrying a dimension of its own belongs to none of the three
        // and is therefore forbidden by none of them.
        return dimension != null && !allowedDimensions.contains(world.getEnvironment())
                ? messages.getName("dimension-names", dimension, dimension)
                : null;
    }

    /** The name of the biome at this block, when it is a forbidden one. */
    @SuppressWarnings("deprecation")
    private String forbiddenBiome(World world, int x, int y, int z) {
        if (!biomesEnabled || forbiddenBiomes.isEmpty()) {
            return null;
        }
        Biome biome = world.getBiome(x, y, z);
        // getKey and not getKeyOrNull: the latter comes from RegistryAware,
        // which the Spigot API puts on a biome but Paper does not - the call
        // would fail there. getKey sits on Keyed, which both of them have, and
        // a biome read out of a world is registered and therefore has a key.
        NamespacedKey key = biome == null ? null : biome.getKey();
        return key != null && forbiddenBiomes.contains(key) ? messages.getName("biome-names", key) : null;
    }

    /**
     * The name of the structure this spot lies in, when it is a forbidden one.
     *
     * <p>What counts as inside depends on the list the structure stands in: the
     * box it occupies as a whole, or only the boxes of its single pieces. The
     * first takes the cellar of a mansion along with the air above its roof,
     * the second leaves the gaps between the corridors of a fortress open.
     * A structure named in both lists is measured by neither, see
     * {@link #dropStructuresInBothLists(ConfigReader)}.</p>
     */
    private String forbiddenStructure(World world, Location location) {
        if (!structuresEnabled || (boxStructures.isEmpty() && componentStructures.isEmpty())) {
            return null;
        }
        for (ForbiddenStructure structure : structuresAround(world,
                location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            for (BoundingBox box : structure.boxes()) {
                if (box.contains(location.getX(), location.getY(), location.getZ())) {
                    return messages.getName("structure-names", structure.key());
                }
            }
        }
        return null;
    }

    /**
     * The forbidden structures reaching into this chunk, worked out once and
     * then kept, see {@link #knownChunks}.
     *
     * <p>Worth keeping because the same chunk is asked again and again: a step
     * of one block sets off this check, so flying straight through a chunk asks
     * about it some sixteen times.</p>
     */
    private List<ForbiddenStructure> structuresAround(World world, int chunkX, int chunkZ) {
        ChunkKey chunk = new ChunkKey(world.getUID(), chunkX, chunkZ);
        List<ForbiddenStructure> known = knownChunks.get(chunk);
        if (known == null) {
            known = lookUpStructures(world, chunkX, chunkZ);
            knownChunks.put(chunk, known);
        }
        return known;
    }

    /**
     * Asks the world which forbidden structures reach into this chunk and works
     * out the boxes to measure against.
     *
     * <p>Only the boxes reaching into the chunk are taken, so a fortress with a
     * hundred pieces does not leave all hundred of them to be measured at every
     * step.</p>
     */
    private List<ForbiddenStructure> lookUpStructures(World world, int chunkX, int chunkZ) {
        BoundingBox chunkBox = new BoundingBox(chunkX << 4, world.getMinHeight(), chunkZ << 4,
                (chunkX << 4) + 16, world.getMaxHeight(), (chunkZ << 4) + 16);
        List<ForbiddenStructure> found = new ArrayList<>();
        for (GeneratedStructure generated : world.getStructures(chunkX, chunkZ)) {
            NamespacedKey structure = structureKey(generated);
            boolean byPieces = componentStructures.contains(structure);
            if (!byPieces && !boxStructures.contains(structure)) {
                continue;
            }
            List<BoundingBox> boxes = byPieces
                    ? pieceBoxesIn(generated, chunkBox)
                    : List.of(wholeBlocks(generated.getBoundingBox()));
            if (!boxes.isEmpty()) {
                found.add(new ForbiddenStructure(structure, boxes));
            }
        }
        return List.copyOf(found);
    }

    /**
     * The boxes of the pieces that reach into this chunk. A structure carrying
     * no pieces at all falls back to its own box, so that naming it under
     * {@code forbidden-structures-components} does not quietly forbid nothing.
     */
    private static List<BoundingBox> pieceBoxesIn(GeneratedStructure generated, BoundingBox chunk) {
        Collection<StructurePiece> pieces = generated.getPieces();
        if (pieces.isEmpty()) {
            return List.of(wholeBlocks(generated.getBoundingBox()));
        }
        List<BoundingBox> boxes = new ArrayList<>();
        for (StructurePiece piece : pieces) {
            BoundingBox box = wholeBlocks(piece.getBoundingBox());
            if (box.overlaps(chunk)) {
                boxes.add(box);
            }
        }
        return List.copyOf(boxes);
    }

    /**
     * The box of a structure or a piece with all of its blocks in it. The
     * server hands over the numbers of its first and its last block, and a
     * {@link BoundingBox} ends at the near side of the last one: without the
     * block added here, the last layer towards east, south and up is left out,
     * and between two pieces of a corridor there is a gap to look in through.
     */
    static BoundingBox wholeBlocks(BoundingBox box) {
        return new BoundingBox(box.getMinX(), box.getMinY(), box.getMinZ(),
                box.getMaxX() + 1.0, box.getMaxY() + 1.0, box.getMaxZ() + 1.0);
    }

    // getKey is marked as outdated on both sides, but it is the only way both
    // of them offer: the getKeyOrThrow of the Spigot API is not on Paper, and
    // Paper's key() is not in the Spigot API the plugin is built against.
    @SuppressWarnings({"deprecation", "removal"})
    private static NamespacedKey structureKey(GeneratedStructure generated) {
        return generated.getStructure().getKey();
    }

    /**
     * Takes every structure standing in both lists out of both of them.
     *
     * <p>The two lists say how closely a structure is measured, so naming one in
     * both says two things about it at once. That is a mistake and not a choice
     * between them: it is reported and the structure is left alone, as if it
     * stood in neither list.</p>
     */
    private void dropStructuresInBothLists(ConfigReader config) {
        Set<NamespacedKey> inBoth = new HashSet<>(boxStructures);
        inBoth.retainAll(componentStructures);
        for (NamespacedKey structure : inBoth) {
            config.warnEntryInBothLists("cam-area.forbidden-structures-box",
                    "cam-area.forbidden-structures-components", displayName(structure));
        }
        boxStructures.removeAll(inBoth);
        componentStructures.removeAll(inBoth);
    }

    /**
     * Reads one list of names out of the config file and keeps the keys of the
     * entries the server knows.
     *
     * @param registry the registry the names are looked up in
     * @param into     the set that is filled, emptied first
     */
    private void readKeys(ConfigReader config, String path, List<String> defaults,
                          Registry<?> registry, Set<NamespacedKey> into) {
        into.clear();
        for (String entry : config.getStringList(path, defaults)) {
            NamespacedKey key = toKey(entry, registry);
            if (key == null) {
                config.warnUnknownEntry(path, entry);
                continue;
            }
            into.add(key);
        }
    }

    /**
     * Turns one entry of a list into the key of a biome or a structure.
     * Capitals and spaces do not matter, so {@code lush_caves},
     * {@code LUSH_CAVES} and {@code Lush Caves} all mean the same biome. An
     * entry without a namespace is a vanilla one and gets {@code minecraft:}
     * put in front of it.
     *
     * <p>The name is looked up in the registry of the server, so that a typo is
     * noticed instead of quietly matching nothing for the rest of the run. A
     * biome or structure from a datapack is in that registry as well: datapacks
     * are read before the plugins are started.</p>
     *
     * @return the key, or {@code null} when the server knows nothing by that
     *         name
     */
    public static NamespacedKey toKey(String entry, Registry<?> registry) {
        String text = entry.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (text.isEmpty()) {
            return null;
        }
        if (text.indexOf(':') < 0) {
            text = NamespacedKey.MINECRAFT + ":" + text;
        }
        NamespacedKey key = NamespacedKey.fromString(text);
        return key != null && registry.get(key) != null ? key : null;
    }

    /** The name of a biome or structure the way it is written in the config file. */
    private static String displayName(NamespacedKey key) {
        return NamespacedKey.MINECRAFT.equals(key.getNamespace()) ? key.getKey() : key.toString();
    }

    /**
     * {@link #forbiddenArea(Location)} for whole blocks of one world, asked
     * one after the other.
     *
     * <p>A block counts as forbidden when its middle does. That is exact and
     * not a guess: a biome is the same across each cube of four by four by
     * four blocks, and the boxes of structures run along the edges of blocks.
     * A body that keeps out of every forbidden block therefore never stands
     * with its feet in one either, and the feet are what
     * {@link #forbiddenArea} looks at.</p>
     *
     * <p>The world is left out: whoever stands in a forbidden one is in a
     * forbidden area already, and the wall leaves the way out of it open.
     * What a cube of biome or a chunk said once is kept for the life of the
     * lookup, which is one look around the player - hundreds of blocks share
     * a handful of them.</p>
     */
    public final class BlockLookup {

        private final World world;
        private final Map<Long, String> biomes = new HashMap<>();
        private final Map<Long, List<ForbiddenStructure>> chunks = new HashMap<>();

        private BlockLookup(World world) {
            this.world = world;
        }

        /**
         * The biome or structure that keeps camera mode out of this block, or
         * {@code null} when it is allowed there. Outside the height of the
         * world nothing is forbidden, there is neither biome nor structure.
         */
        public String forbidden(int x, int y, int z) {
            if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                return null;
            }
            String biome = forbiddenCube(x, y, z);
            if (biome != null) {
                return biome;
            }
            if (!structuresEnabled || (boxStructures.isEmpty() && componentStructures.isEmpty())) {
                return null;
            }
            List<ForbiddenStructure> around = chunks.computeIfAbsent(key(x >> 4, 0, z >> 4),
                    chunk -> structuresAround(world, x >> 4, z >> 4));
            for (ForbiddenStructure structure : around) {
                for (BoundingBox box : structure.boxes()) {
                    if (box.contains(x + 0.5, y + 0.5, z + 0.5)) {
                        return messages.getName("structure-names", structure.key());
                    }
                }
            }
            return null;
        }

        /**
         * Marks every block of one section - sixteen by sixteen by sixteen
         * blocks, counted in sections like a chunk is counted in chunks - that
         * {@link #forbidden(int, int, int)} would name an area for.
         *
         * <p>Much less work than asking block by block: a biome is looked up
         * once for each of its cubes of four, and the box of a structure is
         * laid over the section as a whole.</p>
         *
         * @param into one entry for each column of the section, at
         *             {@code x * 16 + z}, one bit for each block from its
         *             bottom up; the forbidden ones are added
         * @return whether any block of the section is forbidden
         */
        public boolean markSection(int sectionX, int sectionY, int sectionZ, char[] into) {
            int x0 = sectionX << 4;
            int y0 = sectionY << 4;
            int z0 = sectionZ << 4;
            int bottom = Math.max(y0, world.getMinHeight());
            int top = Math.min(y0 + 15, world.getMaxHeight() - 1);
            if (bottom > top) {
                return false;
            }
            boolean any = false;
            if (biomesEnabled && !forbiddenBiomes.isEmpty()) {
                for (int y = bottom; y <= top; y = (y & ~3) + 4) {
                    int bits = layers(Math.max(y, bottom) - y0, Math.min((y & ~3) + 3, top) - y0);
                    for (int x = 0; x < 16; x += 4) {
                        for (int z = 0; z < 16; z += 4) {
                            // Straight to the world: every cube is asked once
                            // here, keeping it would only cost.
                            if (CamAreaRules.this.forbiddenBiome(world, x0 + x, y, z0 + z) == null) {
                                continue;
                            }
                            any = true;
                            for (int cx = x; cx < x + 4; cx++) {
                                for (int cz = z; cz < z + 4; cz++) {
                                    into[cx * 16 + cz] |= (char) bits;
                                }
                            }
                        }
                    }
                }
            }
            if (!structuresEnabled || (boxStructures.isEmpty() && componentStructures.isEmpty())) {
                return any;
            }
            List<ForbiddenStructure> around = chunks.computeIfAbsent(key(sectionX, 0, sectionZ),
                    chunk -> structuresAround(world, sectionX, sectionZ));
            for (ForbiddenStructure structure : around) {
                for (BoundingBox box : structure.boxes()) {
                    // The blocks whose middle the box contains, the way
                    // forbidden() measures them.
                    int fromX = Math.max(x0, (int) Math.ceil(box.getMinX() - 0.5));
                    int toX = Math.min(x0 + 15, (int) Math.ceil(box.getMaxX() - 0.5) - 1);
                    int fromY = Math.max(bottom, (int) Math.ceil(box.getMinY() - 0.5));
                    int toY = Math.min(top, (int) Math.ceil(box.getMaxY() - 0.5) - 1);
                    int fromZ = Math.max(z0, (int) Math.ceil(box.getMinZ() - 0.5));
                    int toZ = Math.min(z0 + 15, (int) Math.ceil(box.getMaxZ() - 0.5) - 1);
                    if (fromX > toX || fromY > toY || fromZ > toZ) {
                        continue;
                    }
                    any = true;
                    int bits = layers(fromY - y0, toY - y0);
                    for (int x = fromX; x <= toX; x++) {
                        for (int z = fromZ; z <= toZ; z++) {
                            into[(x - x0) * 16 + z - z0] |= (char) bits;
                        }
                    }
                }
            }
            return any;
        }

        /** The forbidden biome of the cube of four this block lies in, kept once asked. */
        private String forbiddenCube(int x, int y, int z) {
            long cube = key(x >> 2, y >> 2, z >> 2);
            if (biomes.containsKey(cube)) {
                return biomes.get(cube);
            }
            String biome = CamAreaRules.this.forbiddenBiome(world, x, y, z);
            biomes.put(cube, biome);
            return biome;
        }

        /** The bits of the layers {@code from} to {@code to} of a section, both included. */
        private static int layers(int from, int to) {
            return (0xFFFF >>> (15 - to)) & (0xFFFF << from);
        }

        /** Three coordinates in one number, each well inside what a world can hold. */
        private static long key(int x, int y, int z) {
            return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | (y & 0xFFF);
        }
    }
}
