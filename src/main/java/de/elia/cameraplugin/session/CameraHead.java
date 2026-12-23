package de.elia.cameraplugin.session;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.profile.PlayerProfile;

import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The head the camera player wears while {@code camera-head.enabled} is on,
 * and the button {@code camera_head} of {@code /cam menu}, with the skin of
 * {@code camera-head.texture}.
 */
public final class CameraHead {

    /** Where the client loads skins from; it loads none from anywhere else. */
    private static final String TEXTURE_SERVER = "http://textures.minecraft.net/texture/";

    /** The skin of the head out of the box, the camera it has always been. */
    public static final String DEFAULT_TEXTURE =
            TEXTURE_SERVER + "bfef5141d0d29154efa496144e117d18c257b4705ad10d29ba07ec7f45fcabc3";

    /** Where the skin of the head out of the box comes from, on its lore. */
    private static final String DEFAULT_SOURCE = "https://namemc.com/skin/437c1be7c3e403c1";

    /** The name of a skin on the texture server: its hash, in hexadecimal digits. */
    private static final Pattern HASH = Pattern.compile("[0-9a-f]{16,128}");

    /** The address of the skin in the text of a profile's textures, as the Base64 of a head site holds it. */
    private static final Pattern URL_IN_VALUE = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"");

    /** What tells a camera head from the heads the players have. */
    private static final NamespacedKey MARK = new NamespacedKey("camfly", "camera_head");

    /** The skin of {@code camera-head.texture} as last read, always one of the texture server. */
    private static String texture = DEFAULT_TEXTURE;

    /** The head as it was made the first time with this skin; every other one is a copy of it, the very same item. */
    private static ItemStack template;

    private CameraHead() {
    }

    /**
     * Puts the skin of {@code camera-head.texture} in place, after every read
     * of the config file. Heads made from now on have it; one with the skin
     * of before is made anew only if the skin changed.
     *
     * @param url the skin, as {@link #textureUrl} gave it
     */
    public static void use(String url) {
        if (!url.equals(texture)) {
            texture = url;
            template = null;
        }
    }

    /** A new camera head, the same in everything as every other one. */
    public static ItemStack create(Logger logger) {
        if (template == null) {
            template = build(logger);
        }
        return template.clone();
    }

    /** Whether this item is a camera head, also one with another skin, from before a reload. */
    public static boolean isOne(ItemStack item) {
        return item.getType() == Material.PLAYER_HEAD && item.getItemMeta() instanceof SkullMeta meta
                && meta.getPersistentDataContainer().has(MARK, PersistentDataType.INTEGER);
    }

    /**
     * The address of a skin on the texture server, out of what
     * {@code camera-head.texture} may say:
     * <ul>
     *   <li>the address itself, {@code http://textures.minecraft.net/texture/<hash>}
     *       - or with {@code https} -, as head sites call it the URL,</li>
     *   <li>only the hash at its end,</li>
     *   <li>or the Base64 of the textures of a profile, as head sites give
     *       it for commands, their "Value".</li>
     * </ul>
     *
     * @return the address with {@code http}, as the game writes it, or
     *         {@code null} when the text is none of these - or an address
     *         somewhere else, which the client would not load
     */
    public static String textureUrl(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        String hash = hashOf(value);
        if (hash == null) {
            String decoded = decode(value);
            Matcher url = decoded == null ? null : URL_IN_VALUE.matcher(decoded);
            if (url != null && url.find()) {
                hash = hashOf(url.group(1).replace("\\/", "/"));
            }
        }
        return hash == null ? null : TEXTURE_SERVER + hash;
    }

    /** The hash of a skin, from the hash alone or an address of the texture server; otherwise {@code null}. */
    private static String hashOf(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        if (HASH.matcher(lower).matches()) {
            return lower;
        }
        URI uri;
        try {
            uri = new URI(value);
        } catch (java.net.URISyntaxException ex) {
            return null;
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        String path = uri.getPath() == null ? "" : uri.getPath();
        if (!(scheme.equals("http") || scheme.equals("https")) || !host.equals("textures.minecraft.net")
                || !path.startsWith("/texture/") || uri.getQuery() != null) {
            return null;
        }
        String name = path.substring("/texture/".length()).toLowerCase(Locale.ROOT);
        return HASH.matcher(name).matches() ? name : null;
    }

    /** The text of a Base64 value, or {@code null} for what is none. */
    private static String decode(String value) {
        try {
            return new String(Base64.getDecoder().decode(value.replaceAll("\\s", "")), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException notBase64) {
            return null;
        }
    }

    private static ItemStack build(Logger logger) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            try {
                // The same profile for the same skin: the client keeps a skin it loaded under the profile
                // and its texture, and with a new profile each time - a random id - it loaded the skin anew
                // and showed the plain head meanwhile, so the button of the menu, drawn anew every second,
                // flickered. The skin out of the box keeps the id it has always had.
                PlayerProfile profile = Bukkit.createPlayerProfile(profileId(texture));
                profile.getTextures().setSkin(URI.create(texture).toURL());
                meta.setOwnerProfile(profile);
            } catch (MalformedURLException | IllegalArgumentException e) {
                logger.warning("Failed to set camera head texture: " + e.getMessage());
            }
            if (texture.equals(DEFAULT_TEXTURE)) {
                meta.setLore(Collections.singletonList(DEFAULT_SOURCE));
            }
            meta.getPersistentDataContainer().set(MARK, PersistentDataType.INTEGER, 1);
            head.setItemMeta(meta);
        }
        return head;
    }

    /** The id of the profile the head carries for a skin, always the same for the same skin. */
    static UUID profileId(String url) {
        String name = url.equals(DEFAULT_TEXTURE) ? "CamFly:camera_head" : "CamFly:camera_head:" + url;
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
