package com.library.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LibraryTimeTest {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private static LibraryTime at(String instant) {
        return new LibraryTime(Clock.fixed(Instant.parse(instant), ZoneOffset.UTC), VIETNAM);
    }

    @Test
    void todayUsesTheLibraryZoneWhenUtcIsStillYesterday() {
        // 01:30 on 29 Nov in Vietnam, 18:30 on 28 Nov in UTC
        LibraryTime time = at("2026-11-28T18:30:00Z");

        assertThat(time.today()).isEqualTo(LocalDate.of(2026, 11, 29));
    }

    @Test
    void todayMatchesUtcDateDuringTheVietnameseAfternoon() {
        LibraryTime time = at("2026-11-29T08:00:00Z");

        assertThat(time.today()).isEqualTo(LocalDate.of(2026, 11, 29));
    }

    @Test
    void nowIsUtc() {
        LibraryTime time = at("2026-11-28T18:30:00Z");

        assertThat(time.now()).isEqualTo(LocalDateTime.of(2026, 11, 28, 18, 30));
    }

    @Test
    void startOfDayUtcIsMidnightInTheLibraryZone() {
        LibraryTime time = at("2026-11-29T08:00:00Z");

        // 00:00 on 29 Nov in Vietnam (UTC+7) is 17:00 on 28 Nov in UTC
        assertThat(time.startOfDayUtc(LocalDate.of(2026, 11, 29)))
                .isEqualTo(LocalDateTime.of(2026, 11, 28, 17, 0));
    }

    @Test
    void exposesTheZone() {
        assertThat(at("2026-11-29T08:00:00Z").zone()).isEqualTo(VIETNAM);
    }
}
