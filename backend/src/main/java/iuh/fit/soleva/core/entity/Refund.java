package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Hoàn tiền theo thiết kế ERD dbdiagram.io:
 * refunds (id, payment_id, operation_key, amount, status, reason, reference, confirmed_by, confirmed_at, created_at)
 */
@Entity
@Table(
        name = "refunds",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_refund_operation_key", columnNames = {"operation_key"})
        },
        indexes = {
                @Index(name = "idx_refund_payment", columnList = "payment_id"),
                @Index(name = "idx_refund_status", columnList = "status"),
                @Index(name = "idx_refund_confirmed_by", columnList = "confirmed_by")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Refund {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** FK → payments.id */
    @Column(name = "payment_id", nullable = false)
    private Long paymentId;

    /** Khóa thao tác duy nhất để chống yêu cầu/xác nhận hoàn tiền trùng lặp */
    @Column(name = "operation_key", nullable = false, length = 128)
    private String operationKey;

    @Column(name = "amount", nullable = false, precision = 19, scale = 0)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private RefundStatus status;

    @Column(name = "reason", length = 500)
    private String reason;

    /** Mã tham chiếu giao dịch chuyển tiền hoàn (mã chuyển khoản ngân hàng) */
    @Column(name = "reference", length = 140)
    private String reference;

    @Column(name="bank_name",length=160)
    private String bankName;

    @Column(name="account_number",length=40)
    private String accountNumber;

    @Column(name="account_holder",length=160)
    private String accountHolder;

    @Column(name="bank_account_updated_at")
    private LocalDateTime bankAccountUpdatedAt;

    @Version
    @Column(nullable=false)
    private long version;

    public boolean hasBankAccount() {
        return bankName!=null && !bankName.isBlank() && accountNumber!=null && !accountNumber.isBlank()
                && accountHolder!=null && !accountHolder.isBlank();
    }

    /** FK → users.id của Admin thực hiện/xác nhận hoàn tiền */
    @Column(name = "confirmed_by")
    private Long confirmedBy;

    /** Thời điểm xác nhận hoàn tiền thành công */
    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Helper aliases for compatibility
    public LocalDateTime getCompletedAt() {
        return confirmedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.confirmedAt = completedAt;
    }

    public String getProcessedBy() {
        return confirmedBy != null ? confirmedBy.toString() : null;
    }

    public void setProcessedBy(String processedBy) {
        if (processedBy != null) {
            try {
                this.confirmedBy = Long.valueOf(processedBy);
            } catch (NumberFormatException e) {
                // Ignore or keep null
            }
        }
    }
}
