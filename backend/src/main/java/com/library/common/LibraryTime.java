package com.library.common;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.springframework.stereotype.Component;

/**
 * The library's notion of "today" and "now". Use this instead of calling {@code LocalDate.now()}.
 *
 * <ul>
 *   <li>{@link #today()}: the calendar date in the library's time zone ({@code app.timezone}). Use it
 *       for due dates, overdue checks, fines and hold expiry.</li>
 *   <li>{@link #now()}: the current UTC date-time. Use it for {@code DATETIME} columns such as
 *       {@code checkout_at} and {@code returned_at}, which are stored in UTC like
 *       {@code created_at}.</li>
 * </ul>
 *
 * <p>Between 00:00 and 07:00 in Vietnam the UTC date is still yesterday, so mixing the two up moves
 * due dates and fines by a day. In unit tests, build it with a fixed clock:
 * {@code new LibraryTime(Clock.fixed(...), ZoneId.of("Asia/Ho_Chi_Minh"))}.
 */
@Component
public class LibraryTime {

    private final Clock clock;
    private final ZoneId zone;

    public LibraryTime(Clock clock, ZoneId libraryZone) {
        this.clock = clock;
        this.zone = libraryZone;
    }

    /** Today's date in the library's time zone. */
    public LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), zone);
    }

    /** The current date-time in UTC, for timestamp columns. */
    public LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }

    /** The library's time zone. */
    public ZoneId zone() {
        return zone;
    }

    /**
     * The UTC date-time at which {@code day} starts in the library's time zone. Use it to compare a
     * library date with UTC timestamp columns, e.g. "checked out today" is
     * {@code checkout_at >= startOfDayUtc(today) AND checkout_at < startOfDayUtc(today.plusDays(1))}.
     */
    public LocalDateTime startOfDayUtc(LocalDate day) {
        return LocalDateTime.ofInstant(day.atStartOfDay(zone).toInstant(), ZoneOffset.UTC);
    }
}
