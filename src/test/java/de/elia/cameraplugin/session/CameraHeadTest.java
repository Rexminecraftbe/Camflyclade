package de.elia.cameraplugin.session;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@code camera-head.texture} as {@link CameraHead#textureUrl} reads it: a
 * skin of the texture server by its address, its hash or the Base64 value of
 * a head site - and nothing the client would not load.
 */
class CameraHeadTest {

    private static final String HASH = "bfef5141d0d29154efa496144e117d18c257b4705ad10d29ba07ec7f45fcabc3";
    private static final String OTHER = "4cb3acdc11ca747bf710e59f4c8e9b3d949fdd364c6869831ca878f0763d1787";

    @Test
    void theDefaultIsTheCameraItHasAlwaysBeen() {
        assertEquals("http://textures.minecraft.net/texture/" + HASH, CameraHead.DEFAULT_TEXTURE);
        assertEquals(CameraHead.DEFAULT_TEXTURE, CameraHead.textureUrl(CameraHead.DEFAULT_TEXTURE));
    }

    @Test
    void anAddressOfTheTextureServerWithHttpOrHttps() {
        String url = "http://textures.minecraft.net/texture/" + OTHER;
        assertEquals(url, CameraHead.textureUrl(url));
        assertEquals(url, CameraHead.textureUrl("https://textures.minecraft.net/texture/" + OTHER));
        assertEquals(url, CameraHead.textureUrl("  HTTP://Textures.Minecraft.net/texture/" + OTHER.toUpperCase() + " "));
    }

    @Test
    void theHashAlone() {
        assertEquals("http://textures.minecraft.net/texture/" + OTHER, CameraHead.textureUrl(OTHER));
    }

    @Test
    void theBase64ValueOfAHeadSite() {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + OTHER + "\"}}}";
        String value = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        assertEquals("http://textures.minecraft.net/texture/" + OTHER, CameraHead.textureUrl(value));
        // As some sites write it: with escaped slashes, and broken over lines.
        String escaped = json.replace("/", "\\/");
        String broken = Base64.getMimeEncoder().encodeToString(escaped.getBytes(StandardCharsets.UTF_8));
        assertEquals("http://textures.minecraft.net/texture/" + OTHER, CameraHead.textureUrl(broken));
    }

    @Test
    void nothingTheClientWouldNotLoad() {
        assertNull(CameraHead.textureUrl(null));
        assertNull(CameraHead.textureUrl(""));
        assertNull(CameraHead.textureUrl("camera"));
        assertNull(CameraHead.textureUrl("https://example.com/texture/" + OTHER));
        assertNull(CameraHead.textureUrl("https://textures.minecraft.net/skin/" + OTHER));
        assertNull(CameraHead.textureUrl("https://textures.minecraft.net/texture/" + OTHER + "?x=1"));
        assertNull(CameraHead.textureUrl("ftp://textures.minecraft.net/texture/" + OTHER));
        assertNull(CameraHead.textureUrl("http://textures.minecraft.net/texture/not-a-hash"));
        String elsewhere = "{\"textures\":{\"SKIN\":{\"url\":\"http://example.com/texture/" + OTHER + "\"}}}";
        assertNull(CameraHead.textureUrl(Base64.getEncoder().encodeToString(elsewhere.getBytes(StandardCharsets.UTF_8))));
    }

    @Test
    void theSameSkinAlwaysHasTheSameProfileAndTheDefaultTheOneOfBefore() {
        String other = "http://textures.minecraft.net/texture/" + OTHER;
        assertEquals(CameraHead.profileId(other), CameraHead.profileId(other));
        assertNotEquals(CameraHead.profileId(CameraHead.DEFAULT_TEXTURE), CameraHead.profileId(other));
        assertEquals(java.util.UUID.nameUUIDFromBytes("CamFly:camera_head".getBytes(StandardCharsets.UTF_8)),
                CameraHead.profileId(CameraHead.DEFAULT_TEXTURE));
    }
}
