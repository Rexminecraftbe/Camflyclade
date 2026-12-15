package de.elia.cameraplugin.webmap;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.profile.PlayerProfile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * The faces of the players in camera mode, for the maps whose pins show a
 * picture the plugin hands them: Dynmap and squaremap. BlueMap keeps the
 * heads of the players itself, see {@link BlueMapLink}; Dynmap makes faces
 * as well, but does not hand them out to plugins.
 *
 * <p>Made the way Dynmap makes the faces of its own players: the face of
 * the skin, eight pixels square, and over it the second layer - a hat, hair,
 * glasses - where the skin has one, see {@link #overlay}. Drawn four times
 * as big, {@value #SIZE} pixels, with sharp pixels. While the players in
 * camera mode glow, the face has a frame in the colour of their outline, so
 * the map tells them from the others at a glance, see {@link #frame}.</p>
 *
 * <p>The skin is where the profile of the player points to, and is loaded
 * from there only when that is textures.minecraft.net, the place of the
 * skins of Mojang, in the background. A server that does not check the
 * players with Mojang has no skins in their profiles, unless a plugin puts
 * them there; their pins keep the icons of the plugin then. The faces are
 * kept by the address of the skin, so a new skin is a new face.</p>
 *
 * <p>Everything but the loading runs on the main thread.</p>
 */
final class PlayerFaces {

    /** How big a face is, in pixels. */
    static final int SIZE = 32;
    /** How thick the frame of a face is, in pixels: the face itself gets smaller by twice that. */
    static final int FRAME = 2;

    private static final String HOST = "textures.minecraft.net";
    /** The path of a skin on {@link #HOST}: its hash. */
    private static final Pattern PATH = Pattern.compile("/texture/[0-9a-fA-F]{1,128}");
    private static final int TIMEOUT_MILLIS = 5000;
    /** A skin is a few kilobytes; more is no skin. */
    private static final int MAX_BYTES = 1 << 20;
    /** The biggest skin taken, in pixels a side: high resolution skins go up to 1024 or so. */
    private static final int MAX_SIDE = 1024;
    /** How many faces are kept, the ones used last. */
    private static final int KEPT = 100;
    /** How long a skin that could not be loaded is left alone before it is tried again. */
    private static final long RETRY_MILLIS = 5L * 60L * 1000L;

    /**
     * A face, as a picture and as the PNG of it. Two faces are the same
     * only when they are one: a face is made once for each skin and kept.
     */
    static final class Face {
        private final BufferedImage image;
        private final byte[] png;

        Face(BufferedImage image, byte[] png) {
            this.image = image;
            this.png = png;
        }

        BufferedImage image() {
            return image;
        }

        /** The PNG, to be read as a stream: every reader gets its own. */
        InputStream png() {
            return new ByteArrayInputStream(png);
        }
    }

    private final Plugin plugin;
    /** Told on the main thread when a face has come in, so the pins are put up anew. */
    private final Runnable ready;
    /** Told, once a start, when a skin could not be loaded. */
    private final Consumer<String> problem;

    /** The faces, by the address of their skin, the one used last at the end. */
    private final Map<String, Face> faces = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Face> eldest) {
            return size() > KEPT;
        }
    };
    /** The skins being loaded right now. */
    private final Set<String> loading = new HashSet<>();
    /** When a skin could not be loaded, by its address. */
    private final Map<String, Long> failed = new HashMap<>();
    /** The skin of each player, as read last. */
    private final Map<UUID, String> skins = new HashMap<>();
    /** The faces with their frame, by the address of their skin, made once for each. */
    private final Map<String, Face> framedFaces = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Face> eldest) {
            return size() > KEPT;
        }
    };
    /** The colour of the frame as {@code 0xRRGGBB}, or {@code null} for none. */
    private Integer frame;
    private boolean problemReported;

    PlayerFaces(Plugin plugin, Runnable ready, Consumer<String> problem) {
        this.plugin = plugin;
        this.ready = ready;
        this.problem = problem;
    }

    /** At a start: a skin that could not be loaded is tried again, and told about again. */
    void newStart() {
        failed.clear();
        problemReported = false;
    }

    /**
     * The colour of the frame around each face: that of the outline of the
     * players in camera mode, while anybody sees one.
     *
     * @param rgb the colour as {@code 0xRRGGBB}, or {@code null} for no frame
     */
    void frame(Integer rgb) {
        if (!java.util.Objects.equals(frame, rgb)) {
            frame = rgb;
            framedFaces.clear();
        }
    }

    /**
     * Reads the skin of a player and has the face of it loaded, where it is
     * not yet. {@link #of} hands it out once it is there.
     */
    void ask(Player player) {
        String skin = skinOf(player);
        if (skin == null) {
            skins.remove(player.getUniqueId());
            return;
        }
        skins.put(player.getUniqueId(), skin);
        if (!faces.containsKey(skin)) {
            load(skin);
        }
    }

    /** Forgets the skins of all players but these: the ones on the maps right now. */
    void keepOnly(Collection<UUID> players) {
        skins.keySet().retainAll(Set.copyOf(players));
    }

    /** The face of a player, as asked for last - with its frame, if any -, or {@code null} while there is none. */
    Face of(UUID player) {
        String skin = skins.get(player);
        Face face = skin == null ? null : faces.get(skin);
        if (face == null || frame == null) {
            return face;
        }
        Face framed = framedFaces.get(skin);
        if (framed == null) {
            try {
                framed = framed(face, frame);
            } catch (IOException ex) {
                return face;
            }
            framedFaces.put(skin, framed);
        }
        return framed;
    }

    /** The face of each player with a pin among these, where there is one. */
    Map<UUID, Face> of(List<MapPin> pins) {
        Map<UUID, Face> found = new HashMap<>();
        for (MapPin pin : pins) {
            Face face = pin.player() == null ? null : of(pin.player());
            if (face != null) {
                found.put(pin.player(), face);
            }
        }
        return found;
    }

    private void load(String skin) {
        Long when = failed.get(skin);
        if (loading.contains(skin) || (when != null && System.currentTimeMillis() - when < RETRY_MILLIS)
                || !plugin.isEnabled()) {
            return;
        }
        loading.add(skin);
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Face face;
            String trouble;
            try {
                face = face(download(skin));
                trouble = null;
            } catch (IOException | RuntimeException ex) {
                face = null;
                trouble = ex.toString();
            }
            Face done = face;
            String why = trouble;
            try {
                Bukkit.getScheduler().runTask(plugin, () -> loaded(skin, done, why));
            } catch (RuntimeException disabled) {
                // The plugin was switched off in the meantime: nobody waits for it.
            }
        });
    }

    private void loaded(String skin, Face face, String trouble) {
        loading.remove(skin);
        if (face == null) {
            failed.put(skin, System.currentTimeMillis());
            if (!problemReported) {
                problemReported = true;
                problem.accept("The skin " + skin + " could not be loaded for a face on the web map - the pins"
                        + " keep their icons until it can: " + trouble);
            }
            return;
        }
        failed.remove(skin);
        faces.put(skin, face);
        ready.run();
    }

    /**
     * Where the skin of a player is to be loaded from, or {@code null} for no
     * skin. Read at runtime, as {@code getPlayerProfile} hands out a type of
     * its own on Paper, see {@code body/PlayerSkins}.
     */
    static String skinOf(Player player) {
        try {
            Object profile = Player.class.getMethod("getPlayerProfile").invoke(player);
            if (profile instanceof PlayerProfile bukkit) {
                URL skin = bukkit.getTextures().getSkin();
                return skin == null ? null : address(skin.toString());
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            // No profile to be read: no face.
        }
        return null;
    }

    /**
     * The address to load a skin from: on textures.minecraft.net, which
     * hands out its skins over https as well, or {@code null} for any other
     * place - the plugin only ever asks Mojang.
     */
    static String address(String skin) {
        try {
            URI uri = new URI(skin);
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    || !HOST.equalsIgnoreCase(uri.getHost()) || uri.getPort() != -1 || uri.getRawUserInfo() != null
                    || uri.getRawQuery() != null || uri.getRawFragment() != null || uri.getRawPath() == null
                    || !PATH.matcher(uri.getRawPath()).matches()) {
                return null;
            }
            return "https://" + HOST + uri.getRawPath();
        } catch (URISyntaxException ex) {
            return null;
        }
    }

    /** Loads a skin, on a thread of its own. */
    private static BufferedImage download(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(address).toURL().openConnection();
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("User-Agent", "CamFly");
        try {
            int answer = connection.getResponseCode();
            if (answer != HttpURLConnection.HTTP_OK) {
                throw new IOException("answered " + answer);
            }
            try (InputStream in = connection.getInputStream()) {
                byte[] bytes = in.readNBytes(MAX_BYTES + 1);
                if (bytes.length > MAX_BYTES) {
                    throw new IOException("more than " + MAX_BYTES + " bytes");
                }
                return decode(bytes);
            }
        } finally {
            connection.disconnect();
        }
    }

    /** The picture of a skin, after its size is found to be one of a skin - before it takes up any memory. */
    static BufferedImage decode(byte[] bytes) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = in == null ? null : ImageIO.getImageReaders(in);
            if (readers == null || !readers.hasNext()) {
                throw new IOException("not a picture");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (!skinSize(width, height)) {
                    throw new IOException("not the size of a skin: " + width + "x" + height);
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    /** Whether a picture has the size of a skin: 64 pixels wide or a multiple, as high, or half as high for an old one. */
    static boolean skinSize(int width, int height) {
        return width >= 64 && width <= MAX_SIDE && width % 64 == 0 && (height == width || height * 2 == width);
    }

    /** The face of a skin, see the head of this class. */
    static Face face(BufferedImage skin) throws IOException {
        int width = skin.getWidth();
        if (!skinSize(width, skin.getHeight())) {
            throw new IOException("not the size of a skin: " + width + "x" + skin.getHeight());
        }
        int scale = width / 64;
        int side = 8 * scale;
        int[] face = skin.getRGB(8 * scale, 8 * scale, side, side, null, 0, side);
        int[] over = skin.getRGB(40 * scale, 8 * scale, side, side, null, 0, side);
        for (int i = 0; i < face.length; i++) {
            // The game draws the face itself without anything see-through.
            face[i] |= 0xFF000000;
        }
        BufferedImage out = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = out.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            graphics.drawImage(picture(face, side), 0, 0, SIZE, SIZE, null);
            if (overlay(over)) {
                graphics.drawImage(picture(over, side), 0, 0, SIZE, SIZE, null);
            }
        } finally {
            graphics.dispose();
        }
        return new Face(out, png(out));
    }

    /**
     * A face in a frame of this colour, {@value #FRAME} pixels thick: the
     * face drawn smaller inside it, so the frame covers none of it.
     */
    static Face framed(Face face, int rgb) throws IOException {
        BufferedImage out = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = out.createGraphics();
        try {
            graphics.setColor(new Color(rgb));
            graphics.fillRect(0, 0, SIZE, SIZE);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            graphics.drawImage(face.image(), FRAME, FRAME, SIZE - 2 * FRAME, SIZE - 2 * FRAME, null);
        } finally {
            graphics.dispose();
        }
        return new Face(out, png(out));
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", png)) {
            throw new IOException("no way to write a PNG");
        }
        return png.toByteArray();
    }

    /**
     * Whether the second layer goes over the face, as Dynmap has it: unless
     * it is all one colour without anything see-through - what old skins,
     * made before there was a second layer, often have there.
     */
    static boolean overlay(int[] layer) {
        int first = layer[0];
        for (int pixel : layer) {
            if ((pixel >>> 24) == 0 || pixel != first) {
                return true;
            }
        }
        return false;
    }

    private static BufferedImage picture(int[] pixels, int side) {
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, side, side, pixels, 0, side);
        return image;
    }
}
