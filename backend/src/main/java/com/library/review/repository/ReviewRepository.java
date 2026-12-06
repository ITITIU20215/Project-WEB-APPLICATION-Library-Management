package com.library.review.repository;

import com.library.circulation.entity.LoanStatus;
import com.library.review.entity.Review;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    @EntityGraph(attributePaths = "member")
    Page<Review> findByBookId(Long bookId, Pageable pageable);

    boolean existsByBookIdAndMemberId(Long bookId, Long memberId);

    /** One row {@code [bookId, average, count]} per given book that has reviews. */
    @Query("""
            select r.book.id, avg(r.rating), count(r)
            from Review r
            where r.book.id in :bookIds
            group by r.book.id""")
    List<Object[]> ratingsOf(@Param("bookIds") Collection<Long> bookIds);

    /**
     * F12 rule: a member reviews only a book they borrowed and returned. Reads {@code loans} here, so the
     * circulation repositories (F06) stay untouched.
     */
    @Query("""
            select case when count(l) > 0 then true else false end
            from Loan l
            where l.member.id = :memberId and l.copy.book.id = :bookId and l.status = :status""")
    boolean hasLoanWithStatus(@Param("memberId") Long memberId, @Param("bookId") Long bookId,
            @Param("status") LoanStatus status);

    default boolean hasReturnedLoan(Long memberId, Long bookId) {
        return hasLoanWithStatus(memberId, bookId, LoanStatus.RETURNED);
    }
}
