package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.PaymentMethod;
import iuh.fit.soleva.core.entity.PaymentStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentResponse {

    private Long id;
    private Long orderId;
    private PaymentMethod method;
    private BigDecimal amount;
    private String currency;
    private PaymentStatus status;
    private Integer paymentRevision;
    private String reference;
    private LocalDateTime dueAt;
    private LocalDateTime cancelAfterAt;
    private String claimStatus;
    private String claimReference;
    private String claimNote;
    private String claimStaffNote;
    private LocalDateTime claimedAt;
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;

    // Helper aliases for backwards compatibility
    public PaymentMethod getPaymentMethod() {
        return method;
    }

    public PaymentStatus getPaymentStatus() {
        return status;
    }

    public String getTransactionReference() {
        return reference;
    }

    public LocalDateTime getPaidAt() {
        return confirmedAt;
    }
}
