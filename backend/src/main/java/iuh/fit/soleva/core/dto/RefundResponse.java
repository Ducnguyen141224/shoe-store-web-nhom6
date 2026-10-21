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
    private Long orderId;
    private String orderCode;
    private BigDecimal amount;
    private String reason;
    private String proofImageUrl;
    private RefundStatus status;
    private String processedBy;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}
