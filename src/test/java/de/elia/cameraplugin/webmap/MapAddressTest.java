package de.elia.cameraplugin.webmap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link CamWebMap#address}: {@code web-map.link} with a spot filled in, only
 * where it is an address a client can open.
 */
class MapAddressTest {

    @Test
    void placeholdersAreFilledIn() {
        assertEquals("https://map.example.org/#world:-12:70:34",
                CamWebMap.address("https://map.example.org/#{world}:{x}:{y}:{z}", "world", -12, 70, 34));
    }

    @Test
    void nameOfTheWorldIsWrittenAsAnAddressHasIt() {
        assertEquals("http://localhost:8100/?w=my%20world%26more&x=1",
                CamWebMap.address("http://localhost:8100/?w={world}&x={x}", "my world&more", 1, 2, 3));
        assertEquals("http://localhost/B%C3%A4ume", CamWebMap.address("http://localhost/{world}", "Bäume", 1, 2, 3));
    }

    @Test
    void whatNoClientCanOpenIsNoAddress() {
        assertNull(CamWebMap.address("map.example.org/{world}", "world", 1, 2, 3));
        assertNull(CamWebMap.address("ftp://map.example.org/{world}", "world", 1, 2, 3));
        assertNull(CamWebMap.address("https://map.example.org/my map/{x}", "world", 1, 2, 3));
        assertNull(CamWebMap.address("https://map.example.org/{unknown}", "world", 1, 2, 3));
    }
}
