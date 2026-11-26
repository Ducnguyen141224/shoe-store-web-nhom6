package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.UserAccount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserAccount, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserAccount u where u.id=:id")
    Optional<UserAccount> lockById(@org.springframework.data.repository.query.Param("id") Long id);
    Optional<UserAccount> findByNormalizedEmail(String normalizedEmail);
    boolean existsByNormalizedEmail(String normalizedEmail);

    @Query("select u from UserAccount u where u.role.code = 'CUSTOMER' and " +
            "(:query is null or lower(u.fullName) like lower(concat('%', :query, '%')) " +
            "or u.normalizedEmail like concat('%', :query, '%') or u.phone like concat('%', :query, '%')) and " +
            "(:status is null or u.status = :status)")
    Page<UserAccount> searchCustomers(String query, String status, Pageable pageable);

    @Query("select u from UserAccount u where u.role.code = 'STAFF' and " +
            "(:query is null or lower(u.fullName) like concat('%', :query, '%') " +
            "or u.normalizedEmail like concat('%', :query, '%') or u.phone like concat('%', :query, '%')) and " +
            "(:status is null or u.status = :status)")
    Page<UserAccount> searchStaff(String query, String status, Pageable pageable);
}
