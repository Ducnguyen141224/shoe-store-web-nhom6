package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "product_variants", uniqueConstraints = @UniqueConstraint(
        name = "uk_variant_combination", columnNames = {"product_id", "color_id", "size_id"}))
@Getter @Setter @NoArgsConstructor
public class ProductVariant {
    @org.hibernate.annotations.UpdateTimestamp
    @Column(name="updated_at")
    private java.time.LocalDateTime updatedAt;

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Version
    private long version;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "color_id", nullable = false)
    private Color color;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "size_id", nullable = false)
    private ShoeSize size;
    @Column(nullable = false, unique = true, length = 100)
    private String sku;
    @Column(nullable = false)
    private boolean active = true;
    // Chỉ InventoryService thay đổi tồn; form catalog không được sửa tồn sau khởi tạo.
    @Column(nullable = false)
    private int stockQuantity;
    @Column(nullable = false)
    private boolean stockInitialized;
}
