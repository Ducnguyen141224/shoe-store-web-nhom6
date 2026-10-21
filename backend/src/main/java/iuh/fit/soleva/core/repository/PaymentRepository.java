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

    Optional<Payment> findByOrderId(Long orderId);

    Optional<Payment> findByOrderCode(String orderCode);

    Optional<Payment> findByTransactionReference(String transactionReference);

    List<Payment> findByPaymentStatus(PaymentStatus paymentStatus);

    List<Payment> findByPaymentMethod(PaymentMethod paymentMethod);

    /**
     * Tổng doanh thu thực tế từ tất cả các đơn hàng đã thanh toán thành công (COMPLETED)
     */
    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.paymentStatus = iuh.fit.soleva.core.entity.PaymentStatus.COMPLETED")
    BigDecimal sumTotalRevenue();

    /**
     * Tổng doanh thu trong một khoảng thời gian xác định
     */
    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.paymentStatus = iuh.fit.soleva.core.entity.PaymentStatus.COMPLETED AND p.paidAt >= :start AND p.paidAt <= :end")
    BigDecimal sumRevenueBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}
