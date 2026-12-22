package de.elia.cameraplugin.display;

import org.bukkit.ChatColor;

import java.util.regex.Pattern;

/**
 * The sixteen colours of the chat as the game draws them, as
 * {@code 0xRRGGBB}: in a text, as the colour of a team on the glowing
 * outline and on the names of its members.
 */
public final class ChatColorRgb {

    /** A hex colour in a text, {@code §x§r§r§g§g§b§b}. */
    private static final Pattern HEX = Pattern.compile("§[xX](?:§[0-9a-fA-F]){6}");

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

    /**
     * The colour a run of colour codes leaves a text in, as the game reads
     * them one after the other: one of the sixteen ({@code §e}), a hex colour
     * ({@code §x§r§r§g§g§b§b}), or none after {@code §r}. Formats like bold
     * change no colour.
     *
     * @return the colour as {@code 0xRRGGBB}, or {@code null} for none
     */
    public static Integer ofCodes(String codes) {
        Integer rgb = null;
        for (int i = 0; i + 1 < codes.length(); i++) {
            if (codes.charAt(i) != ChatColor.COLOR_CHAR) {
                continue;
            }
            char code = Character.toLowerCase(codes.charAt(i + 1));
            if (code == 'x') {
                Integer hex = hex(codes, i + 2);
                if (hex != null) {
                    rgb = hex;
                    i += 13;
                    continue;
                }
            } else if (code == 'r') {
                rgb = null;
            } else {
                ChatColor color = ChatColor.getByChar(code);
                if (color != null && color.isColor()) {
                    rgb = of(color);
                }
            }
            i++;
        }
        return rgb;
    }

    /** The six digits of a hex colour after {@code §x}, each behind a {@code §}, or {@code null}. */
    private static Integer hex(String codes, int from) {
        if (from + 12 > codes.length()) {
            return null;
        }
        StringBuilder digits = new StringBuilder(6);
        for (int i = from; i < from + 12; i += 2) {
            char digit = codes.charAt(i + 1);
            if (codes.charAt(i) != ChatColor.COLOR_CHAR || Character.digit(digit, 16) < 0) {
                return null;
            }
            digits.append(digit);
        }
        return Integer.parseInt(digits.toString(), 16);
    }

    /** The one of the sixteen colours closest to this one, {@code 0xRRGGBB}. */
    static ChatColor nearest(int rgb) {
        ChatColor nearest = ChatColor.WHITE;
        int least = Integer.MAX_VALUE;
        for (ChatColor color : ChatColor.values()) {
            Integer other = of(color);
            if (other == null) {
                continue;
            }
            int red = (rgb >> 16 & 0xFF) - (other >> 16 & 0xFF);
            int green = (rgb >> 8 & 0xFF) - (other >> 8 & 0xFF);
            int blue = (rgb & 0xFF) - (other & 0xFF);
            int distance = red * red + green * green + blue * blue;
            if (distance < least) {
                least = distance;
                nearest = color;
            }
        }
        return nearest;
    }

    /**
     * A text with the nearest of the sixteen colours in place of every hex
     * colour, for a client that knows none: Bedrock reads
     * {@code §x§f§f§8§8§0§0} code by code and ends up in black. In the chat
     * Geyser does the same on the way; what goes to the client past it, such
     * as the windows of Bedrock itself, needs it done here.
     */
    public static String withoutHex(String text) {
        return HEX.matcher(text).replaceAll(color -> nearest(ofCodes(color.group())).toString());
    }
}
