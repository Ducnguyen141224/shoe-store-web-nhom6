package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.Payment;
import iuh.fit.soleva.core.entity.PaymentMethod;
import iuh.fit.soleva.core.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id=:id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);

    Optional<Payment> findByOrderId(Long orderId);

    Optional<Payment> findByReference(String reference);

    List<Payment> findByStatus(PaymentStatus status);

    List<Payment> findByMethod(PaymentMethod method);

    /**
     * Tổng doanh thu thực tế từ tất cả các đơn hàng đã thanh toán thành công (PAID)
     */
    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = iuh.fit.soleva.core.entity.PaymentStatus.PAID")
    BigDecimal sumTotalRevenue();

    /**
     * Tổng doanh thu trong một khoảng thời gian xác định
     */
    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = iuh.fit.soleva.core.entity.PaymentStatus.PAID AND p.confirmedAt >= :start AND p.confirmedAt <= :end")
    BigDecimal sumRevenueBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
    @Query(value = """
        SELECT COALESCE(SUM(amount),0) FROM payments
        WHERE method=:method AND confirmed_at>=:start AND confirmed_at<:end
          AND status IN ('PAID','REFUND_PENDING','PARTIALLY_REFUNDED','REFUNDED')
        """, nativeQuery = true)
    BigDecimal sumCollectedBetween(@Param("method") String method,
            @Param("start") String start, @Param("end") String end);
}
