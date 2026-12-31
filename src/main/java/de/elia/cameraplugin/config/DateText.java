package de.elia.cameraplugin.config;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/** A moment written the way a pattern of the language file wants it, as {@code ban-date} does. */
public final class DateText {

    private DateText() {
    }

    /**
     * The moment in the time zone of the server. A pattern that is none falls
     * back on {@code instead} - and one that is, but not for this moment:
     * {@code hh:mm pm} pads the minute to a single digit, and from the tenth
     * minute of the hour on that throws.
     */
    public static String of(long millis, String pattern, String instead) {
        ZonedDateTime when = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault());
        try {
            return DateTimeFormatter.ofPattern(pattern).format(when);
        } catch (IllegalArgumentException | DateTimeException ex) {
            return DateTimeFormatter.ofPattern(instead).format(when);
        }
    }
}
