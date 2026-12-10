package com.library.inventory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.library.audit.service.AuditService;
import com.library.catalog.entity.Book;
import com.library.catalog.repository.BookRepository;
import com.library.common.ApiException;
import com.library.common.LibraryTime;
import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;
import com.library.inventory.repository.BookCopyRepository;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;

/** F04 BR-3 for every pair of statuses: which manual changes are allowed. */
class CopyStatusTransitionTest {

    private static final Set<String> ALLOWED = Set.of("AVAILABLE>DAMAGED", "AVAILABLE>WITHDRAWN", "AVAILABLE>LOST",
            "DAMAGED>AVAILABLE", "ON_LOAN>LOST");

    static Stream<Arguments> pairs() {
        return Stream.of(CopyStatus.values())
                .flatMap(from -> Stream.of(CopyStatus.values()).map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("pairs")
    void onlyTheListedChangesAreAllowed(CopyStatus from, CopyStatus to) {
        BookCopyRepository copies = mock(BookCopyRepository.class);
        AuditService audit = mock(AuditService.class);
        BookCopy copy = new BookCopy();
        ReflectionTestUtils.setField(copy, "id", 7L);
        copy.setBarcode("LIB-0001-1");
        copy.setStatus(from);
        copy.setBook(new Book());
        when(copies.findByIdForUpdate(7L)).thenReturn(Optional.of(copy));
        CopyWriteService service = new CopyWriteService(copies, mock(BookRepository.class), audit,
                mock(LibraryTime.class));

        if (from == to) {
            assertThat(service.changeStatus(7L, to.name()).status()).isEqualTo(from);
            verify(audit, never()).record(anyString(), anyString(), anyLong(), anyMap());
        } else if (ALLOWED.contains(from + ">" + to)) {
            assertThat(service.changeStatus(7L, to.name()).status()).isEqualTo(to);
            verify(audit).record(any(), any(), any(), anyMap());
        } else {
            assertThatThrownBy(() -> service.changeStatus(7L, to.name()))
                    .isInstanceOfSatisfying(ApiException.class,
                            e -> assertThat(e.getCode()).isEqualTo("COPY_STATUS_NOT_ALLOWED"));
            assertThat(copy.getStatus()).isEqualTo(from);
        }
    }
}
