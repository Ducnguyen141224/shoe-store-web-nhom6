package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import org.hibernate.annotations.Nationalized;

@Entity @Table(name = "order_items")
public class StoreOrderItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "order_id") public StoreOrder order;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "variant_id") public ProductVariant variant;
    @Column(nullable = false, length = 80) public String sku;
    @Nationalized @Column(nullable = false, length = 160) public String productName;
    @Nationalized @Column(nullable = false, length = 80) public String color;
    @Column(nullable = false, length = 20) public String sizeLabel;
    @Column(length = 1000) public String imageUrl;
    @Column(nullable = false) public int quantity;
    @Column(nullable = false, precision = 19, scale = 0) public BigDecimal unitPrice;
    @Column(nullable = false, precision = 19, scale = 0) public BigDecimal lineTotal;
}
