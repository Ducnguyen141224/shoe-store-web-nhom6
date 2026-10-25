package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.PaymentEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentEventRepository extends JpaRepository<PaymentEvent, Long> {

    Optional<PaymentEvent> findBySourceAndExternalEventKey(String source, String externalEventKey);

    boolean existsBySourceAndExternalEventKey(String source, String externalEventKey);

    List<PaymentEvent> findByPaymentId(Long paymentId);
}
