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
        String html = BlueMapLink.playerHtml("maps/world/assets/playerheads/abc.png", "Alex's Cam", null);
        assertTrue(html.contains("<img src=\"maps/world/assets/playerheads/abc.png\""), html);
        assertTrue(html.contains("width:32px;height:32px;image-rendering:pixelated"), html);
    }

    @Test
    void nameStandsAboveTheHeadOnOneLine() {
        String html = BlueMapLink.playerHtml("head.png", "Alex's Cam", null);
        assertTrue(html.contains("transform:translate(-50%,-100%)"), html);
        // Unlike the names of BlueMap's own players, the text has spaces.
        assertTrue(html.contains("white-space:nowrap\">Alex&#39;s Cam</div>"), html);
    }

    @Test
    void textOfTheLanguageFileCountsAsNoHtml() {
        String html = BlueMapLink.playerHtml("head.png", "<b>Alex</b> & \"Sam\"", null);
        assertTrue(html.contains("&lt;b&gt;Alex&lt;/b&gt; &amp; &quot;Sam&quot;"), html);
        assertFalse(html.contains("<b>"), html);
    }

    @Test
    void withoutAHeadTheOneBlueMapShowsForNone() {
        String html = BlueMapLink.playerHtml("", "Alex's Body", null);
        assertTrue(html.contains("<img src=\"" + BlueMapLink.NO_HEAD + "\""), html);
    }

    @Test
    void frameInTheColourOfTheOutlineGoesAroundTheHead() {
        String html = BlueMapLink.playerHtml("head.png", "Alex's Cam", 0x55FFFF);
        assertTrue(html.contains("image-rendering:pixelated;outline:2px solid #55ffff\""), html);
    }

    @Test
    void withoutAnOutlineNoFrame() {
        assertFalse(BlueMapLink.playerHtml("head.png", "Alex's Cam", null).contains("outline"));
    }

    @Test
    void addressOfTheHeadCannotEndTheAttribute() {
        String html = BlueMapLink.playerHtml("a\"onerror=\"x.png", "Alex", null);
        assertTrue(html.contains("src=\"a&quot;onerror=&quot;x.png\""), html);
    }
}
