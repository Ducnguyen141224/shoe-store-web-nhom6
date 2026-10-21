package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Đơn hàng theo thiết kế ERD dbdiagram.io:
 * orders (id, order_code, user_id, coupon_id, coupon_code_snapshot, recipient_name, recipient_email, recipient_phone,
 *         shipping_address, customer_note, status, payment_method, currency, subtotal, discount_amount,
 *         shipping_fee, total_amount, free_shipping_threshold_snapshot, base_shipping_fee_snapshot,
 *         coupon_policy_snapshot, client_ordered_at, ordered_at, updated_at, version)
 */
@Entity
@Table(
        name = "orders",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_orders_order_code", columnNames = {"order_code"})
        },
        indexes = {
                @Index(name = "idx_orders_user", columnList = "user_id"),
                @Index(name = "idx_orders_status", columnList = "status"),
                @Index(name = "idx_orders_ordered_at", columnList = "ordered_at"),
                @Index(name = "idx_orders_code", columnList = "order_code")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_code", nullable = false, length = 40)
    private String orderCode;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "coupon_id")
    private Long couponId;

    @Column(name = "coupon_code_snapshot", length = 40)
    private String couponCodeSnapshot;

    @Column(name = "recipient_name", nullable = false, length = 120)
    private String recipientName;

    @Column(name = "recipient_email", nullable = false, length = 191)
    private String recipientEmail;

    @Column(name = "recipient_phone", nullable = false, length = 20)
    private String recipientPhone;

    @Column(name = "shipping_address", nullable = false, length = 500)
    private String shippingAddress;

    @Column(name = "customer_note", length = 500)
    private String customerNote;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "payment_method", nullable = false, length = 32)
    private String paymentMethod;

    @Column(name = "currency", nullable = false, length = 3)
    @Builder.Default
    private String currency = "VND";

    @Column(name = "subtotal", nullable = false, precision = 19, scale = 4)
    private BigDecimal subtotal;

    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "shipping_fee", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal shippingFee = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalAmount;

    @Column(name = "free_shipping_threshold_snapshot", precision = 19, scale = 4)
    private BigDecimal freeShippingThresholdSnapshot;

    @Column(name = "base_shipping_fee_snapshot", precision = 19, scale = 4)
    private BigDecimal baseShippingFeeSnapshot;

    @Column(name = "coupon_policy_snapshot", length = 500)
    private String couponPolicySnapshot;

    @Column(name = "client_ordered_at")
    private LocalDateTime clientOrderedAt;

    @CreationTimestamp
    @Column(name = "ordered_at", nullable = false, updatable = false)
    private LocalDateTime orderedAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
