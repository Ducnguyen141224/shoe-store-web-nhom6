package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "promotions")
public class Promotion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 160) public String name;
    @Column(nullable = false, length = 16) public String discountType;
    @Column(nullable = false, precision = 19, scale = 0) public BigDecimal discountValue;
    @JdbcTypeCode(SqlTypes.TIMESTAMP) @Column(nullable = false) public Instant startsAt;
    @JdbcTypeCode(SqlTypes.TIMESTAMP) @Column(name = "ends_at", nullable = false) public Instant endsAt;
    @Column(nullable = false) public boolean active = true;
    @Version public long version;
    @ElementCollection
    @CollectionTable(name = "promotion_products", joinColumns = @JoinColumn(name = "promotion_id"))
    @Column(name = "product_id", nullable = false)
    public Set<Long> productIds = new LinkedHashSet<>();
}
