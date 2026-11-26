package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name = "coupons")
public class Coupon {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, unique = true, length = 60) public String code;
    @Column(nullable = false, length = 16) public String discountType;
    @Column(nullable = false, precision = 19, scale = 0) public BigDecimal discountValue;
    @Column(name="max_discount_amount", precision=19, scale=0) public BigDecimal maximumDiscount;
    @Column(name="minimum_subtotal",nullable = false, precision = 19, scale = 0) public BigDecimal minimumSubtotal = BigDecimal.ZERO;
    @JdbcTypeCode(SqlTypes.TIMESTAMP) @Column(name = "starts_at") public Instant startsAt;
    @JdbcTypeCode(SqlTypes.TIMESTAMP) @Column(name="ends_at") public Instant expiresAt;
    @Column(name="max_redemptions") public Integer usageLimit;
    @Column(name="max_per_customer") public Integer perUserLimit;
    @Column(name="redemption_count",nullable = false) public int usedCount;
    @Column(nullable = false) public boolean active = true;
    @Version public long version;
}
