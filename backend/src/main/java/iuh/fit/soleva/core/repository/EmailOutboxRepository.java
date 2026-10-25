package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.EmailOutbox;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDateTime;
import java.util.List;

public interface EmailOutboxRepository extends JpaRepository<EmailOutbox, Long> {
    boolean existsByEventKey(String eventKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EmailOutbox e where e.status in ('PENDING','SENDING') " +
            "and e.nextAttemptAt <= :now order by e.id")
    List<EmailOutbox> findDue(LocalDateTime now, Pageable pageable);
}
