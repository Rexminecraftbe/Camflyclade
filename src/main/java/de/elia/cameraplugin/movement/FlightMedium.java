package de.elia.cameraplugin.movement;

import de.elia.cameraplugin.config.CamSettings;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a camera player can fly into besides air and be kept out of: lava,
 * water and powder snow, each behind a switch of its own under
 * {@code camera-mode}. All three are shut the same way: the camera stops at
 * the edge, see {@link CamMovementGuard} - under {@code border-mode: barrier}
 * at a wall, see {@link CamBorderWall} - and camera mode does not start
 * inside, see {@link de.elia.cameraplugin.start.StartChecks}.
 *
 * <p>The whole body counts, from the feet to the top of the head, and not only
 * the block the feet are in: flying up against a ceiling of powder snow, the
 * head gets there first - and a single layer of it is thin enough for the eyes
 * to come out above it before the feet have even reached it.</p>
 */
public enum FlightMedium {
    /**
     * Lava, {@code camera-mode.allow-lava-flight}. It used to end camera mode
     * the moment the feet reached it; now it stops the camera like the other
     * two.
     */
    LAVA("cant-fly-in-lava", "cam-lava-start"),
    /**
     * Water, {@code camera-mode.allow-water-flight}. The water standing in a
     * waterlogged block counts as well, and so does the water around kelp,
     * seagrass and in a bubble column: the server holds a player in any of
     * them to be in water.
     */
    WATER("cant-fly-in-water", "cam-water-start"),
    /**
     * Powder snow, {@code camera-mode.allow-powder-snow-flight}. Only leather
     * boots carry a player over it, and camera mode takes the armour off - the
     * camera sinks straight into it.
     */
    POWDER_SNOW("cant-fly-in-powder-snow", "cam-powder-snow-start");

    /** Blocks that always stand in water, whatever their block data says. */
    private static final Set<Material> ALWAYS_IN_WATER = Set.of(Material.WATER,
            Material.BUBBLE_COLUMN, Material.KELP, Material.KELP_PLANT,
            Material.SEAGRASS, Material.TALL_SEAGRASS);

    /**
     * Which kinds of block can stand in water at all, see
     * {@link #fills(Block)}. Asked once per kind and then kept: whether a
     * block can be waterlogged belongs to its kind and never changes.
     */
    private static final Map<Material, Boolean> WATERLOGGABLE = new EnumMap<>(Material.class);

    /**
     * How far the body is drawn in on every side before its blocks are looked
     * up, in blocks. Without it a block the body only touches from outside
     * would count as reached into: the ground it stands on, or the water it
     * skims along.
     */
    private static final double TOUCH_MARGIN = 1.0E-3;

    /** How many spots of one step are looked at at most, enough for the fastest camera. */
    private static final int MAX_SPOTS = 8;

    private final String flightMessage;
    private final String startMessage;

    FlightMedium(String flightMessage, String startMessage) {
        this.flightMessage = flightMessage;
        this.startMessage = startMessage;
    }

    /** The message for a step that is stopped at the edge. */
    public String getFlightMessage() {
        return flightMessage;
    }

    /** The message for a start that is refused because the player is in it. */
    public String getStartMessage() {
        return startMessage;
    }

    /** Whether its switch keeps camera mode out of it. */
    public boolean isClosed(CamSettings settings) {
        return switch (this) {
            case LAVA -> !settings.cameraMode().allowsLavaFlight();
            case WATER -> !settings.cameraMode().allowsWaterFlight();
            case POWDER_SNOW -> !settings.cameraMode().allowsPowderSnowFlight();
        };
    }

    /** Whether this block is filled with it. */
    public boolean fills(Block block) {
        return fills(block, block.getType());
    }

    /**
     * {@link #fills(Block)} for a block whose kind has been read already:
     * every read of it looks the block up in the world again.
     */
    boolean fills(Block block, Material type) {
        return switch (this) {
            case LAVA -> type == Material.LAVA;
            // Only a kind that can be waterlogged gets its block data read:
            // getBlockData creates a new object for every block, and the
            // wall asks about whole sections of stone at a time.
            case WATER -> ALWAYS_IN_WATER.contains(type) || (!type.isAir()
                    && WATERLOGGABLE.computeIfAbsent(type, kind -> kind.createBlockData() instanceof Waterlogged)
                    && block.getBlockData() instanceof Waterlogged waterlogged && waterlogged.isWaterlogged());
            case POWDER_SNOW -> type == Material.POWDER_SNOW;
        };
    }

    /**
     * What the body of the player reaches into at {@code to} that camera mode
     * keeps it out of - counting only the blocks it does not reach into at
     * {@code from} already.
     *
     * <p>That leaves a way out to a camera that is in there already, because
     * the water ran over it or a command put it there: it may move about in
     * the blocks it is in and out of them, just not into a further one.</p>
     *
     * <p>What lies between the two counts as well: a fast camera is past a
     * curtain of lava one block thick within a single step.</p>
     *
     * @param from where the step starts, or {@code null} when every block
     *             counts, as it does at the start of camera mode
     * @return what was found, in the order lava, water, powder snow, or
     *         {@code null} when the body stays clear of everything that is
     *         shut
     */
    public static FlightMedium reachedInto(Player player, CamSettings settings, Location from, Location to) {
        Set<FlightMedium> closed = EnumSet.noneOf(FlightMedium.class);
        for (FlightMedium medium : values()) {
            if (medium.isClosed(settings)) {
                closed.add(medium);
            }
        }
        World world = to.getWorld();
        if (closed.isEmpty() || world == null) {
            return null;
        }
        if (from == null || !world.equals(from.getWorld())) {
            return reachedInto(BodySpan.of(player, to), null, world, closed);
        }
        BodySpan already = BodySpan.of(player, from);
        for (Location spot : spotsOf(from, to)) {
            FlightMedium medium = reachedInto(BodySpan.of(player, spot), already, world, closed);
            if (medium != null) {
                return medium;
            }
        }
        return null;
    }

    /**
     * The spots of a step to look at, a block apart at most - no block fits
     * between two of them, as wide as the player is - and {@code to} the last.
     */
    static List<Location> spotsOf(Location from, Location to) {
        int count = (int) Math.clamp(Math.ceil(from.distance(to)), 1, MAX_SPOTS);
        List<Location> spots = new ArrayList<>(count);
        for (int i = 1; i < count; i++) {
            spots.add(from.clone().add(to.clone().subtract(from).multiply((double) i / count)));
        }
        spots.add(to);
        return spots;
    }

    private static FlightMedium reachedInto(BodySpan target, BodySpan already, World world, Set<FlightMedium> closed) {
        for (int x = target.minX(); x <= target.maxX(); x++) {
            for (int y = target.minY(); y <= target.maxY(); y++) {
                for (int z = target.minZ(); z <= target.maxZ(); z++) {
                    if (already != null && already.contains(x, y, z)) {
                        continue;
                    }
                    Block block = world.getBlockAt(x, y, z);
                    for (FlightMedium medium : closed) {
                        if (medium.fills(block)) {
                            return medium;
                        }
                    }
                }
            }
        }
        return null;
    }

    /**
     * The blocks the body of a player reaches into at one spot, as the
     * smallest and the largest block coordinate on each axis.
     */
    private record BodySpan(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {

        /**
         * Measured with the size the player has right now - in flight the full
         * height, as nobody flying crouches or swims.
         */
        static BodySpan of(Player player, Location where) {
            double halfWidth = player.getWidth() / 2.0 - TOUCH_MARGIN;
            double top = where.getY() + player.getHeight() - TOUCH_MARGIN;
            return new BodySpan(
                    Location.locToBlock(where.getX() - halfWidth),
                    Location.locToBlock(where.getY() + TOUCH_MARGIN),
                    Location.locToBlock(where.getZ() - halfWidth),
                    Location.locToBlock(where.getX() + halfWidth),
                    Location.locToBlock(top),
                    Location.locToBlock(where.getZ() + halfWidth));
        }

        boolean contains(int x, int y, int z) {
            return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
        }
    }
}
