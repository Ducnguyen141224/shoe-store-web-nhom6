package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.Refund;
import iuh.fit.soleva.core.entity.RefundStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface RefundRepository extends JpaRepository<Refund, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Refund r where r.id=:id")
    Optional<Refund> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
    List<Refund> findAllByPaymentIdOrderByIdAsc(Long id);

    Optional<Refund> findByPaymentId(Long paymentId);

    Optional<Refund> findByOperationKey(String operationKey);

    boolean existsByOperationKey(String operationKey);

    List<Refund> findByStatus(RefundStatus status);

    @Query(value = "SELECT COALESCE(SUM(r.amount), 0) FROM refunds r JOIN payments p ON p.id = r.payment_id JOIN orders o ON o.id = p.order_id WHERE r.status = 'COMPLETED' AND o.status = 'COMPLETED'", nativeQuery = true)
    BigDecimal sumTotalRefunded();
    @Query(value = """
        SELECT COALESCE(SUM(r.amount),0) FROM refunds r
        JOIN payments p ON p.id=r.payment_id JOIN orders o ON o.id=p.order_id
        WHERE r.status='COMPLETED' AND o.status='COMPLETED'
          AND o.ordered_at>=:start AND o.ordered_at<:end
        """, nativeQuery = true)
    BigDecimal sumRefundedForOrdersBetween(
            @org.springframework.data.repository.query.Param("start") String start,
            @org.springframework.data.repository.query.Param("end") String end);
}
