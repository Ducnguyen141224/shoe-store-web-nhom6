package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

@Entity @Table(name = "orders", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "idempotency_key"}))
public class StoreOrder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, unique = true, length = 50) public String orderCode;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id") public UserAccount user;
    @Column(name = "idempotency_key", nullable = false, length = 80) public String idempotencyKey;
    @Column(nullable = false, length = 64) public String requestFingerprint;
    @Column(nullable = false, length = 64) public String cartFingerprint;
    @Nationalized @Column(nullable = false, length = 120) public String recipient;
    @Column(nullable = false, length = 25) public String phone;
    @Nationalized @Column(nullable = false, length = 500) public String address;
    @Column(nullable = false, length = 30) public String status = "PENDING";
    @Column(nullable = false, length = 20) public String paymentMethod = "COD";
    @Column(nullable = false, length = 20) public String paymentStatus = "UNPAID";
    @Column(nullable = false, precision = 19, scale = 0) public BigDecimal subtotal;
    @Column(nullable = false, precision = 19, scale = 0) public BigDecimal discountAmount;
    @Column(nullable = false, precision = 19, scale = 0) public BigDecimal shippingFee;
    @Column(nullable = false, precision = 19, scale = 0) public BigDecimal totalAmount;
    @Column(length = 40) public String couponCode;
    @JdbcTypeCode(SqlTypes.TIMESTAMP) @Column(nullable = false) public Instant orderedAt;
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL) public List<StoreOrderItem> items = new ArrayList<>();
    @Version public long version;
}
