package iuh.fit.soleva.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity(name = "PurchaseOrder")
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_code", unique = true)
    private String orderCode;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "coupon_id")
    private Long couponId;

    @Column(name = "coupon_code_snapshot")
    private String couponCodeSnapshot;

    @Column(name = "recipient_name")
    private String recipientName;

    @Column(name = "recipient_email")
    private String recipientEmail;

    @Column(name = "recipient_phone")
    private String recipientPhone;

    @Column(name = "shipping_address")
    private String shippingAddress;

    @Column(name = "customer_note")
    private String customerNote;

    @Column(name = "shipping_carrier", length = 80)
    private String shippingCarrier;

    @Column(name = "tracking_code", length = 80)
    private String trackingCode;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status")
    private OrderStatus status = OrderStatus.PENDING_CONFIRMATION;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "payment_method")
    private PaymentMethod paymentMethod;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency")
    private String currency = "VND";

    @Column(name = "subtotal", precision = 19, scale = 0)
    private BigDecimal subtotal;

    @Column(
            name = "discount_amount",
            precision = 19,
            scale = 0
    )
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "shipping_fee", precision = 19, scale = 0)
    private BigDecimal shippingFee = BigDecimal.ZERO;

    @Column(name = "total_amount", precision = 19, scale = 0)
    private BigDecimal totalAmount;

    @Column(
            name = "free_shipping_threshold_snapshot",
            precision = 19,
            scale = 0
    )
    private BigDecimal freeShippingThresholdSnapshot;

    @Column(
            name = "base_shipping_fee_snapshot",
            precision = 19,
            scale = 0
    )
    private BigDecimal baseShippingFeeSnapshot;

    @Column(name = "coupon_policy_snapshot", columnDefinition = "LONGTEXT")
    private String couponPolicySnapshot;

    @Column(name = "stock_restored_at")
    private LocalDateTime stockRestoredAt;

    @Column(name = "ordered_at", updatable = false)
    private LocalDateTime orderedAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version")
    private Long version;

    @PrePersist
    protected void beforeInsert() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        orderedAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void beforeUpdate() {
        updatedAt = LocalDateTime.now(ZoneOffset.UTC);
    }
}
