package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity @Table(name = "coupon_redemptions")
public class CouponRedemption {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "coupon_id") public Coupon coupon;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id") public UserAccount user;
    @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "order_id", unique = true) public Order order;
    @Column(nullable = false, length = 20) public String status = "USED";
    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 0) public BigDecimal discountAmount = BigDecimal.ZERO;
}
