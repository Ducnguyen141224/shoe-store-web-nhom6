package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Lịch sử biến động tồn kho theo thiết kế ERD dbdiagram.io:
 * inventory_movements (id, variant_id, order_id, delta_quantity, reason, operation_key, actor_id, occurred_at)
 */
@Entity
@Table(
        name = "inventory_movements",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_movement_operation_key", columnNames = {"operation_key"})
        },
        indexes = {
                @Index(name = "idx_movement_variant", columnList = "variant_id"),
                @Index(name = "idx_movement_order", columnList = "order_id"),
                @Index(name = "idx_movement_actor", columnList = "actor_id"),
                @Index(name = "idx_movement_occurred", columnList = "occurred_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** FK → product_variants.id */
    @Column(name = "variant_id", nullable = false)
    private Long variantId;

    /** FK → orders.id, null nếu là điều chỉnh thủ công không gắn đơn */
    @Column(name = "order_id")
    private Long orderId;

    /**
     * Số lượng biến động (+ hoặc -) theo cột delta_quantity trong ERD.
     */
    @Column(name = "delta_quantity", nullable = false)
    private Integer deltaQuantity;

    /** Lý do biến động */
    @Column(name = "reason", length = 255)
    private String reason;

    /**
     * Khóa thao tác duy nhất để đảm bảo idempotency, chống trừ/hoàn kho lặp lại.
     */
    @Column(name = "operation_key", nullable = false, length = 128)
    private String operationKey;

    /** FK → users.id của người thực hiện; null nếu do hệ thống tự động */
    @Column(name = "actor_id")
    private Long actorId;

    /** Thời điểm phát sinh biến động */
    @CreationTimestamp
    @Column(name = "occurred_at", nullable = false, updatable = false)
    private LocalDateTime occurredAt;

    // Helper aliases for compatibility
    public Integer getDelta() {
        return deltaQuantity;
    }

    public void setDelta(Integer delta) {
        this.deltaQuantity = delta;
    }

    public Integer getQuantityDelta() {
        return deltaQuantity;
    }

    public void setQuantityDelta(Integer quantityDelta) {
        this.deltaQuantity = quantityDelta;
    }

    public LocalDateTime getCreatedAt() {
        return occurredAt;
    }
}
