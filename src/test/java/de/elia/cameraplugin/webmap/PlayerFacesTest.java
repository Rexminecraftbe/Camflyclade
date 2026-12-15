package de.elia.cameraplugin.webmap;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link PlayerFaces}: the face of a skin for Dynmap and squaremap, and the
 * only place a skin is loaded from.
 */
class PlayerFacesTest {

    private static final int SKIN = 0xFF8A5A3C;
    private static final int HAT = 0xFF2040C0;
    private static final String HASH = "bfef5141d0d29154efa496144e117d18c257b4705ad10d29ba07ec7f45fcabc3";

    /** A skin of one colour, the face in another, at this size. */
    private static BufferedImage skin(int width, int height, int scale) {
        BufferedImage skin = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                skin.setRGB(x, y, 0xFF000000);
            }
        }
        fill(skin, 8 * scale, 8 * scale, 8 * scale, SKIN);
        // The second layer see-through, as on most skins.
        fill(skin, 40 * scale, 8 * scale, 8 * scale, 0x00000000);
        return skin;
    }

    private static void fill(BufferedImage image, int left, int top, int side, int colour) {
        for (int x = left; x < left + side; x++) {
            for (int y = top; y < top + side; y++) {
                image.setRGB(x, y, colour);
            }
        }
    }

    @Test
    void faceIsThirtyTwoPixelsOfTheFaceOfTheSkin() throws IOException {
        PlayerFaces.Face face = PlayerFaces.face(skin(64, 64, 1));
        BufferedImage image = face.image();
        assertEquals(PlayerFaces.SIZE, image.getWidth());
        assertEquals(PlayerFaces.SIZE, image.getHeight());
        assertEquals(SKIN, image.getRGB(0, 0));
        assertEquals(SKIN, image.getRGB(31, 31));
    }

    @Test
    void secondLayerGoesOverTheFaceWithSharpPixels() throws IOException {
        BufferedImage skin = skin(64, 64, 1);
        // One pixel of a hat, at the top left of the face.
        skin.setRGB(40, 8, HAT);
        BufferedImage image = PlayerFaces.face(skin).image();
        // Four times as big, not smeared: the pixel is a square of 4.
        assertEquals(HAT, image.getRGB(0, 0));
        assertEquals(HAT, image.getRGB(3, 3));
        assertEquals(SKIN, image.getRGB(4, 4));
    }

    @Test
    void oldSkinWithASolidSecondLayerShowsTheFace() throws IOException {
        BufferedImage skin = skin(64, 32, 1);
        fill(skin, 40, 8, 8, 0xFF000000);
        assertEquals(SKIN, PlayerFaces.face(skin).image().getRGB(16, 16));
    }

    @Test
    void skinOfHighResolutionGivesTheSameFace() throws IOException {
        BufferedImage skin = skin(128, 128, 2);
        skin.setRGB(80, 16, HAT);
        BufferedImage image = PlayerFaces.face(skin).image();
        assertEquals(32, image.getWidth());
        // One pixel of 128 is half of one of 64: a square of 2.
        assertEquals(HAT, image.getRGB(0, 0));
        assertEquals(HAT, image.getRGB(1, 1));
        assertEquals(SKIN, image.getRGB(2, 2));
    }

    @Test
    void seeThroughFaceIsDrawnSolidAsInTheGame() throws IOException {
        BufferedImage skin = skin(64, 64, 1);
        skin.setRGB(9, 9, 0x00FFFFFF);
        assertEquals(0xFF, PlayerFaces.face(skin).image().getRGB(5, 5) >>> 24);
    }

    @Test
    void faceComesAsAPngOfThirtyTwoPixels() throws IOException {
        BufferedImage read = ImageIO.read(PlayerFaces.face(skin(64, 64, 1)).png());
        assertEquals(32, read.getWidth());
        assertEquals(SKIN, read.getRGB(10, 10));
    }

    @Test
    void frameInTheColourOfTheOutlineGoesAroundTheFaceWithoutCoveringIt() throws IOException {
        BufferedImage skin = skin(64, 64, 1);
        // One pixel of a hat at each corner of the face.
        skin.setRGB(40, 8, HAT);
        skin.setRGB(47, 15, HAT);
        BufferedImage image = PlayerFaces.framed(PlayerFaces.face(skin), 0x55FFFF).image();
        assertEquals(PlayerFaces.SIZE, image.getWidth());
        int frame = 0xFF55FFFF;
        assertEquals(frame, image.getRGB(0, 0));
        assertEquals(frame, image.getRGB(1, 31));
        assertEquals(frame, image.getRGB(31, 16));
        // The face inside, whole: both corners of it still there.
        assertEquals(HAT, image.getRGB(2, 2));
        assertEquals(HAT, image.getRGB(29, 29));
        assertEquals(SKIN, image.getRGB(16, 16));
        assertEquals(frame, ImageIO.read(PlayerFaces.framed(PlayerFaces.face(skin), 0x55FFFF).png()).getRGB(0, 0));
    }

    @Test
    void onlyThePicturesOfSkinsAreTaken() throws IOException {
        assertTrue(PlayerFaces.skinSize(64, 64));
        assertTrue(PlayerFaces.skinSize(64, 32));
        assertTrue(PlayerFaces.skinSize(512, 512));
        assertFalse(PlayerFaces.skinSize(32, 32));
        assertFalse(PlayerFaces.skinSize(64, 48));
        assertFalse(PlayerFaces.skinSize(100, 100));
        assertFalse(PlayerFaces.skinSize(2048, 2048));
        assertThrows(IOException.class, () -> PlayerFaces.face(new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB)));
    }

    @Test
    void pictureTooBigIsTurnedDownBeforeItIsRead() throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1088, 1088, BufferedImage.TYPE_INT_ARGB), "png", png);
        IOException ex = assertThrows(IOException.class, () -> PlayerFaces.decode(png.toByteArray()));
        assertTrue(ex.getMessage().contains("1088x1088"), ex.getMessage());
        assertThrows(IOException.class, () -> PlayerFaces.decode("no picture".getBytes()));
    }

    @Test
    void skinThatIsAPictureOfASkinIsRead() throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(skin(64, 64, 1), "png", png);
        BufferedImage read = PlayerFaces.decode(png.toByteArray());
        assertEquals(64, read.getWidth());
        assertEquals(SKIN, read.getRGB(8, 8));
    }

    @Test
    void skinsComeFromMojangOnlyAndOverHttps() {
        assertEquals("https://textures.minecraft.net/texture/" + HASH,
                PlayerFaces.address("http://textures.minecraft.net/texture/" + HASH));
        assertEquals("https://textures.minecraft.net/texture/" + HASH,
                PlayerFaces.address("https://Textures.Minecraft.Net/texture/" + HASH));
        assertNull(PlayerFaces.address("https://example.com/texture/" + HASH));
        assertNull(PlayerFaces.address("https://textures.minecraft.net.example.com/texture/" + HASH));
        assertNull(PlayerFaces.address("https://textures.minecraft.net:8080/texture/" + HASH));
        assertNull(PlayerFaces.address("https://user@textures.minecraft.net/texture/" + HASH));
        assertNull(PlayerFaces.address("https://textures.minecraft.net/texture/" + HASH + "?a=b"));
        assertNull(PlayerFaces.address("https://textures.minecraft.net/other/" + HASH));
        assertNull(PlayerFaces.address("https://textures.minecraft.net/texture/../../etc"));
        assertNull(PlayerFaces.address("file:///texture/" + HASH));
        assertNull(PlayerFaces.address("not an address"));
    }
}
