package de.elia.cameraplugin.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@link Messages#colored}: the colour codes of the language file. */
class MessagesTest {

    @Test
    void codesOfTheGameBecomeColours() {
        assertEquals("§aBody: §f§l12", Messages.colored("&aBody: &f&l12"));
        assertEquals("Rock & Roll", Messages.colored("Rock & Roll"));
        assertEquals("", Messages.colored(""));
    }

    @Test
    void shortFormIsAnyColour() {
        assertEquals("§x§f§f§8§8§0§0Body", Messages.colored("&#ff8800Body"));
        // In capitals as well, more than once, and next to the codes of the game.
        assertEquals("§x§f§f§8§8§0§0§lA §x§0§0§a§a§f§fB§7C", Messages.colored("&#FF8800&lA &#00AAFFB&7C"));
        // Six digits are the colour, what comes after them is the text.
        assertEquals("§x§1§2§3§4§5§67 spots", Messages.colored("&#1234567 spots"));
        // The long form of the game goes on working.
        assertEquals("§x§f§f§8§8§0§0Body", Messages.colored("&x&f&f&8&8&0&0Body"));
    }

    @Test
    void whatIsNoColourStaysAsItIsWritten() {
        assertEquals("&#ff88 Body", Messages.colored("&#ff88 Body"));
        assertEquals("&#gg8800Body", Messages.colored("&#gg8800Body"));
        assertEquals("#ff8800Body", Messages.colored("#ff8800Body"));
    }

    /** The texts of the web map are HTML, where a sign may be written by its number. */
    @Test
    void signOfHtmlByItsNumberIsNoColour() {
        assertEquals("&#128512; Spot", Messages.colored("&#128512; Spot"));
        assertEquals("it&#39;s", Messages.colored("it&#39;s"));
    }
}
