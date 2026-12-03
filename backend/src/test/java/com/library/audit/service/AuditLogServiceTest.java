package com.library.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.library.audit.dto.AuditLogFilter;
import com.library.audit.repository.AuditLogRepository;
import com.library.common.ApiException;
import com.library.common.LibraryTime;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import tools.jackson.databind.json.JsonMapper;

class AuditLogServiceTest {

    private final AuditLogRepository repository = mock(AuditLogRepository.class);
    private final AuditLogService service = new AuditLogService(repository,
            new LibraryTime(Clock.systemUTC(), ZoneId.of("Asia/Ho_Chi_Minh")), JsonMapper.builder().build());

    @Test
    void fromAfterToIs400InvalidDateRange() {
        AuditLogFilter filter = new AuditLogFilter(null, null, null, null, LocalDate.of(2026, 12, 3),
                LocalDate.of(2026, 12, 1));

        assertThatThrownBy(() -> service.search(filter, PageRequest.of(0, 20)))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(400);
                    assertThat(e.getCode()).isEqualTo("INVALID_DATE_RANGE");
                });
        verifyNoInteractions(repository);
    }

    @Test
    void blankTextFiltersMeanNoFilter() {
        AuditLogFilter filter = new AuditLogFilter(null, " ", "", null, null, null);

        assertThat(filter.action()).isNull();
        assertThat(filter.entityType()).isNull();
    }
}
