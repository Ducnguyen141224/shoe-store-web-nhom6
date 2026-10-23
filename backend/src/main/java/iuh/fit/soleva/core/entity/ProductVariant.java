package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Nationalized;

@Entity
@Table(name = "product_variants", uniqueConstraints = @UniqueConstraint(columnNames = {"product_id", "color", "size_label"}))
public class ProductVariant {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id") public Product product;
    @Column(nullable = false, unique = true, length = 80) public String sku;
    @Nationalized @Column(nullable = false, length = 80) public String color;
    @Column(name = "size_label", nullable = false, length = 20) public String size;
    @Column(nullable = false) public int stockQuantity;
    @Column(nullable = false) public boolean active = true;
    @Version public long version;
    public Long getId() { return id; }
}
