package iuh.fit.soleva.core.repository;
import iuh.fit.soleva.core.entity.EmailOutbox;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.List;
public interface EmailOutboxRepository extends JpaRepository<EmailOutbox, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<EmailOutbox> findTop10ByStatusAndNextAttemptAtLessThanEqualOrderById(String status, Instant now);
}
