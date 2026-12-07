package com.library.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.library.audit.service.AuditService;
import com.library.catalog.query.BookStatsQuery;
import com.library.catalog.service.BookSummaries;
import com.library.catalog.service.CatalogReadService;
import com.library.common.ApiException;
import com.library.common.FieldErrorItem;
import com.library.common.LibraryTime;
import com.library.common.ValidationException;
import com.library.config.ClockConfig;
import com.library.config.JpaAuditingConfig;
import com.library.inventory.dto.AddCopiesRequest;
import com.library.inventory.dto.CopyResponse;
import com.library.inventory.dto.UpdateCopyRequest;
import com.library.inventory.entity.CopyStatus;
import com.library.inventory.repository.BookCopyRepository;
import com.library.inventory.service.CopyWriteService;
import com.library.review.query.BookRatingQuery;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * F04 writes against a real MySQL with the V14 copies (three {@code AVAILABLE} copies per sample book,
 * {@code LIB-0001-1} ...). Each test rolls back. Skipped when Docker is not available.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({CopyWriteService.class, CatalogReadService.class, BookSummaries.class, BookStatsQuery.class,
        BookRatingQuery.class, LibraryTime.class, ClockConfig.class, JpaAuditingConfig.class})
@Testcontainers(disabledWithoutDocker = true)
class CopyWriteIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired CopyWriteService service;
    @Autowired CatalogReadService catalog;
    @Autowired BookCopyRepository copies;
    @Autowired LibraryTime time;
    @Autowired EntityManager entityManager;

    @MockitoBean AuditService audit;

    @Test
    void threeNewCopiesAreAvailableAndCounted() {
        List<CopyResponse> added = service.add(20L, batch(" lib-0020-4 ", "LIB-0020-5", "Lib-0020-6"));

        assertThat(added).extracting(CopyResponse::barcode).containsExactly("LIB-0020-4", "LIB-0020-5", "LIB-0020-6");
        assertThat(added).allSatisfy(copy -> {
            assertThat(copy.id()).isNotNull();
            assertThat(copy.status()).isEqualTo(CopyStatus.AVAILABLE);
            assertThat(copy.location()).isEqualTo("C-02-1");
            assertThat(copy.acquiredAt()).isEqualTo(time.today());
            assertThat(copy.book().id()).isEqualTo(20L);
        });
        entityManager.clear();
        assertThat(catalog.getBook(20L).availableCopies()).isEqualTo(6);
        assertThat(catalog.getBook(20L).totalCopies()).isEqualTo(6);
    }

    @Test
    void aBarcodeAlreadyUsedOrRepeatedRejectsTheWholeBatch() {
        assertThatThrownBy(() -> service.add(20L, batch("LIB-0020-4", "lib-0001-1")))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(409);
                    assertThat(e.getCode()).isEqualTo("BARCODE_EXISTS");
                    assertThat(e.getParams()).containsEntry("barcode", "LIB-0001-1");
                });
        assertThatThrownBy(() -> service.add(20L, batch("LIB-0020-4", " lib-0020-4")))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus().value()).isEqualTo(400);
                    assertThat(e.getCode()).isEqualTo("DUPLICATE_BARCODE");
                    assertThat(e.getParams()).containsEntry("barcode", "LIB-0020-4");
                });
        assertThat(copies.existsByBarcode("LIB-0020-4")).isFalse();
        assertCode(() -> service.add(999L, batch("LIB-9999-1")), 404, "BOOK_NOT_FOUND");
    }

    @Test
    void damagedCopiesAreNotAvailableAndChangesAreAudited() {
        long id = idOf("LIB-0001-2");

        CopyResponse damaged = service.changeStatus(id, "DAMAGED");

        assertThat(damaged.status()).isEqualTo(CopyStatus.DAMAGED);
        verify(audit).record("COPY_STATUS_CHANGED", "COPY", id,
                Map.of("barcode", "LIB-0001-2", "from", "AVAILABLE", "to", "DAMAGED"));
        entityManager.clear();
        assertThat(catalog.getBook(1L).availableCopies()).isEqualTo(2);
        assertThat(catalog.getBook(1L).totalCopies()).isEqualTo(3);

        assertThat(service.changeStatus(id, "AVAILABLE").status()).isEqualTo(CopyStatus.AVAILABLE);
    }

    @Test
    void onLoanAndOnHoldAreNeverSetByHand() {
        long id = idOf("LIB-0001-1");
        for (String status : List.of("ON_LOAN", "ON_HOLD")) {
            assertThatThrownBy(() -> service.changeStatus(id, status)).isInstanceOfSatisfying(ApiException.class,
                    e -> {
                        assertThat(e.getStatus().value()).isEqualTo(409);
                        assertThat(e.getCode()).isEqualTo("COPY_STATUS_NOT_ALLOWED");
                        assertThat(e.getParams()).containsEntry("from", "AVAILABLE").containsEntry("to", status);
                    });
        }
        assertThat(service.changeStatus(id, "AVAILABLE").status()).isEqualTo(CopyStatus.AVAILABLE);
        verifyNoInteractions(audit);
    }

    @Test
    void aLentCopyCanBeMarkedLostButNothingElse() {
        long id = idOf("LIB-0001-3");
        sql("UPDATE book_copies SET status = 'ON_LOAN' WHERE id = " + id);

        assertCode(() -> service.changeStatus(id, "AVAILABLE"), 409, "COPY_STATUS_NOT_ALLOWED");
        assertThat(service.changeStatus(id, "LOST").status()).isEqualTo(CopyStatus.LOST);
        assertCode(() -> service.changeStatus(id, "AVAILABLE"), 409, "COPY_STATUS_NOT_ALLOWED");
    }

    @Test
    void anUnknownStatusIsAFieldErrorAndAnUnknownCopyIs404() {
        assertThatThrownBy(() -> service.changeStatus(idOf("LIB-0001-1"), "BROKEN"))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getFieldErrors()).containsExactly(
                        new FieldErrorItem("status",
                                "must be one of AVAILABLE, ON_LOAN, ON_HOLD, LOST, DAMAGED, WITHDRAWN")));
        assertCode(() -> service.changeStatus(999_999L, "LOST"), 404, "COPY_NOT_FOUND");
        assertCode(() -> service.update(999_999L, new UpdateCopyRequest("A", null)), 404, "COPY_NOT_FOUND");
    }

    @Test
    void editingSetsTheLocationAndKeepsTheDateUnlessGiven() {
        long id = idOf("LIB-0001-1");
        LocalDate acquired = copies.findById(id).orElseThrow().getAcquiredAt();

        assertThat(service.update(id, new UpdateCopyRequest(" B-07-3 ", null)))
                .extracting(CopyResponse::location, CopyResponse::acquiredAt).containsExactly("B-07-3", acquired);
        assertThat(service.update(id, new UpdateCopyRequest("  ", LocalDate.of(2024, 5, 1))))
                .extracting(CopyResponse::location, CopyResponse::acquiredAt)
                .containsExactly(null, LocalDate.of(2024, 5, 1));
    }

    @Test
    void onlyACopyNeverLentOrHeldCanBeDeleted() {
        long fresh = service.add(20L, batch("LIB-0020-9")).get(0).id();
        service.delete(fresh);
        assertThat(copies.existsById(fresh)).isFalse();

        long lent = idOf("LIB-0002-1");
        sql("INSERT INTO loans (copy_id, member_id, issued_by, checkout_at, due_date, status, created_at, updated_at)"
                + " SELECT " + lent + ", m.id, s.id, UTC_TIMESTAMP(6), CURDATE(), 'RETURNED', UTC_TIMESTAMP(6),"
                + " UTC_TIMESTAMP(6) FROM users m, users s"
                + " WHERE m.email = 'member1@library.local' AND s.email = 'librarian@library.local'");
        assertThatThrownBy(() -> service.delete(lent)).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getStatus().value()).isEqualTo(409);
            assertThat(e.getCode()).isEqualTo("COPY_HAS_LOANS");
            assertThat(e.getParams()).containsEntry("barcode", "LIB-0002-1");
        });

        long held = idOf("LIB-0002-2");
        sql("INSERT INTO reservations (book_id, member_id, copy_id, status, created_at, updated_at)"
                + " SELECT 2, id, " + held + ", 'EXPIRED', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) FROM users"
                + " WHERE email = 'member1@library.local'");
        assertCode(() -> service.delete(held), 409, "COPY_HAS_LOANS");
        assertCode(() -> service.delete(999_999L), 404, "COPY_NOT_FOUND");
        assertThat(copies.existsById(lent)).isTrue();
        assertThat(copies.existsById(held)).isTrue();
    }

    // ---------------------------------------------------------------- helpers

    private static AddCopiesRequest batch(String... barcodes) {
        return new AddCopiesRequest(List.of(barcodes).stream()
                .map(code -> new AddCopiesRequest.Item(code, " C-02-1 ", null)).toList());
    }

    private long idOf(String barcode) {
        return copies.findByBarcode(barcode).orElseThrow().getId();
    }

    private static void assertCode(Runnable call, int status, String code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getStatus().value()).isEqualTo(status);
            assertThat(e.getCode()).isEqualTo(code);
        });
    }

    private void sql(String statement) {
        entityManager.flush();
        entityManager.createNativeQuery(statement).executeUpdate();
        entityManager.clear();
    }
}
