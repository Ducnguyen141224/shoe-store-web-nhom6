package iuh.fit.soleva.core.dto;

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
    /** delta_quantity: âm = trừ kho, dương = cộng kho */
    private Integer deltaQuantity;
    private String reason;
    private String operationKey;
    /** FK → users.id */
    private Long actorId;
    private LocalDateTime occurredAt;

    // Helper aliases for backwards compatibility
    public Integer getDelta() {
        return deltaQuantity;
    }

    public Integer getQuantityDelta() {
        return deltaQuantity;
    }

    public LocalDateTime getCreatedAt() {
        return occurredAt;
    }
}
