package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.InventoryMovementType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryMovementResponse {

    private Long id;
    private Long variantId;
    private Long orderId;
    private String orderCode;
    private Integer quantityDelta;
    private InventoryMovementType movementType;
    private Integer previousStock;
    private Integer newStock;
    private String operationKey;
    private String reason;
    private String operatedBy;
    private LocalDateTime createdAt;
}
