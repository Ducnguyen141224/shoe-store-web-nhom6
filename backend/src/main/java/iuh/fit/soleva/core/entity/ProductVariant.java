package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Biến thể sản phẩm: mỗi bản ghi đại diện cho một tổ hợp (sản phẩm, màu, size) duy nhất.
 * colorId và sizeId là FK tham chiếu vào bảng colors và sizes được quản lý bởi Nguyên.
 */
@Entity
@Table(
        name = "product_variants",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_variant_sku", columnNames = {"sku"}),
                @UniqueConstraint(name = "uk_product_color_size", columnNames = {"product_id", "color_id", "size_id"})
        },
        indexes = {
                @Index(name = "idx_variant_product", columnList = "product_id"),
                @Index(name = "idx_variant_color", columnList = "color_id"),
                @Index(name = "idx_variant_size", columnList = "size_id"),
                @Index(name = "idx_variant_sku", columnList = "sku")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductVariant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** FK → products.id. Không dùng @ManyToOne để tránh phụ thuộc class chưa có. */
    @Column(name = "product_id", nullable = false)
    private Long productId;

    /** FK → colors.id (quản lý bởi Nguyên) */
    @Column(name = "color_id", nullable = false)
    private Long colorId;

    /** FK → sizes.id (quản lý bởi Nguyên) */
    @Column(name = "size_id", nullable = false)
    private Long sizeId;

    /** Mã SKU duy nhất toàn hệ thống, không thay đổi sau khi có đơn hàng tham chiếu */
    @Column(name = "sku", nullable = false, length = 64)
    private String sku;

    /** Số lượng tồn thực tế; không âm; thay đổi chỉ qua InventoryService */
    @Column(name = "stock_quantity", nullable = false)
    private Integer stockQuantity;

    /** Biến thể có đang được bán hay không (ẩn/hiện, không xóa nếu đã có đơn) */
    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Version
    @Column(name = "version")
    private Long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
