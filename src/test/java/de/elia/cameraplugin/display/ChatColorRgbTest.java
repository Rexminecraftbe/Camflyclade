package de.elia.cameraplugin.display;

import org.bukkit.ChatColor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** {@link ChatColorRgb}: the colours of the chat as the game draws them. */
class ChatColorRgbTest {

    @Test
    void everyColourHasItsColourOfTheGame() {
        assertEquals(0x55FFFF, ChatColorRgb.of(ChatColor.AQUA));
        assertEquals(0x000000, ChatColorRgb.of(ChatColor.BLACK));
        assertEquals(0xFFAA00, ChatColorRgb.of(ChatColor.GOLD));
        assertEquals(0xFFFFFF, ChatColorRgb.of(ChatColor.WHITE));
        for (ChatColor color : ChatColor.values()) {
            if (color.isColor()) {
                assertNotNull(ChatColorRgb.of(color), color.name());
            }
        }
    }

    @Test
    void formatsAreNoColour() {
        assertNull(ChatColorRgb.of(ChatColor.BOLD));
        assertNull(ChatColorRgb.of(ChatColor.RESET));
        assertNull(ChatColorRgb.of(null));
    }
}
