package de.elia.cameraplugin.mob;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** {@link WardenWarning}: how it wears off during a flight, and the way through the crash file. */
class WardenWarningTest {

    @Test
    void wearsOffByOneEveryTenMinutes() {
        WardenWarning own = new WardenWarning(3, 11_000, 100);

        assertEquals(new WardenWarning(3, 11_040, 60), own.after(40));
        assertEquals(new WardenWarning(2, 0, 0), own.after(1_000));
        assertEquals(new WardenWarning(1, 500, 0), own.after(13_500));
        assertEquals(new WardenWarning(0, 11_000, 0), own.after(120_000));
    }

    @Test
    void comesBackFromTheCrashFile() {
        WardenWarning own = new WardenWarning(2, 340, 12);

        assertEquals(own, WardenWarning.of(own.values()));
        assertNull(WardenWarning.of(List.of()));
    }
}
