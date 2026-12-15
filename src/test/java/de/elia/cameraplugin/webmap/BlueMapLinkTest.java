package de.elia.cameraplugin.webmap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link BlueMapLink#playerHtml}: a player in camera mode on BlueMap, drawn
 * like BlueMap's own players - the head, and the name above it -, in a
 * frame of the colour of the outline.
 */
class BlueMapLinkTest {

    @Test
    void headIsDrawnAtTheSizeOfBlueMapsOwnPlayers() {
        String html = BlueMapLink.playerHtml("maps/world/assets/playerheads/abc.png", "Alex's Cam", null, null);
        assertTrue(html.contains("<img src=\"maps/world/assets/playerheads/abc.png\""), html);
        assertTrue(html.contains("width:32px;height:32px;image-rendering:pixelated"), html);
    }

    @Test
    void nameStandsAboveTheHeadOnOneLine() {
        String html = BlueMapLink.playerHtml("head.png", "Alex's Cam", null, null);
        assertTrue(html.contains("transform:translate(-50%,-100%)"), html);
        // Unlike the names of BlueMap's own players, the text has spaces.
        assertTrue(html.contains("white-space:nowrap\">Alex&#39;s Cam</div>"), html);
    }

    @Test
    void textOfTheLanguageFileCountsAsNoHtml() {
        String html = BlueMapLink.playerHtml("head.png", "<b>Alex</b> & \"Sam\"", null, null);
        assertTrue(html.contains("&lt;b&gt;Alex&lt;/b&gt; &amp; &quot;Sam&quot;"), html);
        assertFalse(html.contains("<b>"), html);
    }

    @Test
    void withoutAHeadTheOneBlueMapShowsForNone() {
        String html = BlueMapLink.playerHtml("", "Alex's Body", null, null);
        assertTrue(html.contains("<img src=\"" + BlueMapLink.NO_HEAD + "\""), html);
    }

    @Test
    void frameInTheColourOfTheOutlineGoesAroundTheHead() {
        String html = BlueMapLink.playerHtml("head.png", "Alex's Cam", 0x55FFFF, null);
        assertTrue(html.contains("image-rendering:pixelated;outline:2px solid #55ffff;"), html);
    }

    @Test
    void frameLiesRightAgainstTheFace() {
        // BlueMap's heads have an edge of 4 of 48 pixels around the face,
        // a little under 3 of 32: the frame comes in by that, and what of
        // the second layer would stand out beyond it is cut off.
        String html = BlueMapLink.playerHtml("head.png", "Alex's Cam", 0x55FFFF, null);
        assertTrue(html.contains("outline:2px solid #55ffff;outline-offset:-3px;clip-path:inset(1px)\""), html);
    }

    @Test
    void nameHasItsColourOfTheGame() {
        String html = BlueMapLink.playerHtml("head.png", "Alex's Body", null, 0xFFFF55);
        assertTrue(html.contains("color:#ffff55;white-space:nowrap\">Alex&#39;s Body</div>"), html);
        // Without one, white as BlueMap writes its own players.
        assertTrue(BlueMapLink.playerHtml("head.png", "Alex's Cam", null, null).contains("color:#fff;"));
    }

    @Test
    void withoutAnOutlineNoFrame() {
        assertFalse(BlueMapLink.playerHtml("head.png", "Alex's Cam", null, null).contains("outline"));
    }

    @Test
    void addressOfTheHeadCannotEndTheAttribute() {
        String html = BlueMapLink.playerHtml("a\"onerror=\"x.png", "Alex", null, null);
        assertTrue(html.contains("src=\"a&quot;onerror=&quot;x.png\""), html);
    }
}
