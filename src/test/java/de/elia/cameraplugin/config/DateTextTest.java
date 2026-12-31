package de.elia.cameraplugin.config;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@link DateText}: a moment as a pattern of the language file writes it. */
class DateTextTest {

    private static final String INSTEAD = "yyyy-MM-dd HH:mm";

    private static long at(int hour, int minute) {
        return LocalDateTime.of(2026, 3, 7, hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    @Test
    void writesWhatThePatternSays() {
        assertEquals("07.03.2026 18:45", DateText.of(at(18, 45), "dd.MM.yyyy HH:mm", INSTEAD));
    }

    @Test
    void patternThatIsNoneFallsBack() {
        assertEquals("2026-03-07 18:45", DateText.of(at(18, 45), "dd.MM. HH:mm Uhr {x}", INSTEAD));
    }

    @Test
    void patternThatCannotWriteThisMomentFallsBackAsWell() {
        assertEquals("2026-03-07 18:45", DateText.of(at(18, 45), "MM/dd hh:mm pm", INSTEAD));
        assertEquals("03/07 06:05 5", DateText.of(at(18, 5), "MM/dd hh:mm pm", INSTEAD));
    }
}
