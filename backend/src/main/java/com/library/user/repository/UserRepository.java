package com.library.user.repository;

import com.library.user.entity.Role;
import com.library.user.entity.User;
import com.library.user.entity.UserStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /**
     * F02 user search. {@code pattern} is a LIKE pattern (escape {@code !}) matched against the name, email
     * and phone; the column collation ignores case and accents. A {@code null} argument does not filter.
     */
    @Query("""
            select u from User u
            where (:pattern is null or u.fullName like :pattern escape '!' or u.email like :pattern escape '!'
                   or u.phone like :pattern escape '!')
              and (:role is null or u.role = :role)
              and (:status is null or u.status = :status)""")
    Page<User> search(@Param("pattern") String pattern, @Param("role") Role role,
            @Param("status") UserStatus status, Pageable pageable);

    /**
     * F02 BR-4: the users with this role and status, locked until the transaction ends. Two admins
     * demoting each other at once then wait for each other, so the second one sees the first change.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.role = :role and u.status = :status order by u.id")
    List<User> lockByRoleAndStatus(@Param("role") Role role, @Param("status") UserStatus status);
}
