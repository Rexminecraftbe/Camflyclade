package de.elia.cameraplugin.display;

import org.bukkit.ChatColor;

/**
 * The sixteen colours of the chat as the game draws them, as
 * {@code 0xRRGGBB}: in a text, as the colour of a team on the glowing
 * outline and on the names of its members.
 */
public final class ChatColorRgb {

    private ChatColorRgb() {
    }

    /**
     * The colour the game draws a colour of the chat in.
     *
     * @return the colour as {@code 0xRRGGBB}, or {@code null} for none -
     *         formats like bold and {@code RESET} are none
     */
    public static Integer of(ChatColor color) {
        if (color == null) {
            return null;
        }
        return switch (color) {
            case BLACK -> 0x000000;
            case DARK_BLUE -> 0x0000AA;
            case DARK_GREEN -> 0x00AA00;
            case DARK_AQUA -> 0x00AAAA;
            case DARK_RED -> 0xAA0000;
            case DARK_PURPLE -> 0xAA00AA;
            case GOLD -> 0xFFAA00;
            case GRAY -> 0xAAAAAA;
            case DARK_GRAY -> 0x555555;
            case BLUE -> 0x5555FF;
            case GREEN -> 0x55FF55;
            case AQUA -> 0x55FFFF;
            case RED -> 0xFF5555;
            case LIGHT_PURPLE -> 0xFF55FF;
            case YELLOW -> 0xFFFF55;
            case WHITE -> 0xFFFFFF;
            default -> null;
        };
    }
}
