package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.RefundStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefundResponse {

    private Long id;
    private Long paymentId;
    private String operationKey;
    private BigDecimal amount;
    private RefundStatus status;
    private String reason;
    private String reference;
    private RefundBankAccountDtos.View bankAccount;
    private boolean bankAccountProvided;
    private long version;
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private LocalDateTime createdAt;

    // Helper aliases for compatibility
    public String getProcessedBy() {
        return confirmedBy != null ? confirmedBy.toString() : null;
    }

    public LocalDateTime getCompletedAt() {
        return confirmedAt;
    }
}
