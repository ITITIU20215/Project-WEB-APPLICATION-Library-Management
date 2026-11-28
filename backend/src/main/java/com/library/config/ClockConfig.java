package com.library.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Single source of "now". Inject {@link com.library.common.LibraryTime} (or {@link Clock}) instead
 * of calling {@code LocalDate.now()} so tests can fix today's date (due dates, fines, hold expiry).
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    /** UTC, so JPA auditing and timestamp columns stay in UTC. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * The library's time zone ({@code app.timezone}). It decides which calendar day "today" is. An
     * unknown zone id fails at startup.
     */
    @Bean
    public ZoneId libraryZone(@Value("${app.timezone}") String timezone) {
        return ZoneId.of(timezone);
    }
}
