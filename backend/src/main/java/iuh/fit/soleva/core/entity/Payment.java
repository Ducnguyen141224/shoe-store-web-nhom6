package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Giao dịch thanh toán theo thiết kế ERD dbdiagram.io:
 * payments (id, order_id, method, amount, currency, status, payment_revision, reference, due_at, confirmed_by, confirmed_at, created_at, updated_at, version)
 */
@Entity
@Table(
        name = "payments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_payment_order_id", columnNames = {"order_id"})
        },
        indexes = {
                @Index(name = "idx_payment_order", columnList = "order_id"),
                @Index(name = "idx_payment_status", columnList = "status"),
                @Index(name = "idx_payment_method", columnList = "method"),
                @Index(name = "idx_payment_reference", columnList = "reference")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** FK → orders.id; Mỗi đơn hàng chỉ có một bản ghi payment duy nhất */
    @Column(name = "order_id", nullable = false, unique = true)
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "method", nullable = false, length = 32)
    private PaymentMethod method;

    @Column(name = "amount", nullable = false, precision = 19, scale = 0)
    private BigDecimal amount;

    /** Đơn vị tiền tệ, mặc định VND theo chuẩn ERD char(3) */
    @Column(name = "currency", nullable = false, length = 3, columnDefinition="char(3)")
    @Builder.Default
    private String currency = "VND";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private PaymentStatus status;

    /** Số lần điều chỉnh phương thức/số tiền thanh toán */
    @Column(name = "payment_revision", nullable = false)
    @Builder.Default
    private Integer paymentRevision = 0;

    /** Mã tham chiếu giao dịch (VietQR transfer code, receipt code, etc.) */
    @Column(name = "reference", length = 120)
    private String reference;

    /** Hạn chót phiên mã QR (thường 15 phút) */
    @Column(name = "due_at")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.LOCAL_DATE_TIME)
    private LocalDateTime dueAt;

    /** Hạn chót giữ đơn chờ đối soát chuyển khoản QR (mặc định 24 giờ) */
    @Column(name = "cancel_after_at")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.LOCAL_DATE_TIME)
    private LocalDateTime cancelAfterAt;

    @Column(name = "claim_status", length = 24)
    private String claimStatus;

    @Column(name = "claim_reference", length = 140)
    private String claimReference;

    @Column(name = "claim_note", length = 500)
    private String claimNote;

    @Column(name = "claim_staff_note", length = 500)
    private String claimStaffNote;

    @Column(name = "claimed_at")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.LOCAL_DATE_TIME)
    private LocalDateTime claimedAt;

    /** FK → users.id của Admin/Shipper đã xác nhận thu tiền */
    @Column(name = "confirmed_by")
    private Long confirmedBy;

    /** Thời điểm xác nhận thu tiền thành công */
    @Column(name = "confirmed_at")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.LOCAL_DATE_TIME)
    private LocalDateTime confirmedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    // Helper aliases for backwards compatibility with existing callers
    public PaymentMethod getPaymentMethod() {
        return method;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.method = paymentMethod;
    }

    public PaymentStatus getPaymentStatus() {
        return status;
    }

    public void setPaymentStatus(PaymentStatus paymentStatus) {
        this.status = paymentStatus;
    }

    public String getTransactionReference() {
        return reference;
    }

    public void setTransactionReference(String transactionReference) {
        this.reference = transactionReference;
    }

    public LocalDateTime getPaidAt() {
        return confirmedAt;
    }

    public void setPaidAt(LocalDateTime paidAt) {
        this.confirmedAt = paidAt;
    }
}
