package com.library.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.library.common.LibraryTime;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ClockConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(ClockConfig.class, LibraryTime.class);

    @Test
    void wiresUtcClockAndLibraryZone() {
        runner.withPropertyValues("app.timezone=Asia/Ho_Chi_Minh").run(context -> {
            assertThat(context.getBean(Clock.class).getZone()).isEqualTo(ZoneOffset.UTC);
            assertThat(context.getBean(ZoneId.class)).isEqualTo(ZoneId.of("Asia/Ho_Chi_Minh"));
            assertThat(context.getBean(LibraryTime.class).zone()).isEqualTo(ZoneId.of("Asia/Ho_Chi_Minh"));
        });
    }

    @Test
    void unknownZoneFailsAtStartup() {
        runner.withPropertyValues("app.timezone=Mars/Olympus").run(context ->
                assertThat(context).hasFailed());
    }
}
