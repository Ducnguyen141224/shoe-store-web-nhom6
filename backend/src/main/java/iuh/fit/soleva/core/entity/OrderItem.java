package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Chi tiết đơn hàng theo thiết kế ERD dbdiagram.io:
 * order_items (id, order_id, variant_id, product_code_snapshot, sku_snapshot, product_name_snapshot,
 *              color_name_snapshot, size_label_snapshot, image_storage_key_snapshot, image_media_level_snapshot,
 *              image_sprite_index_snapshot, quantity, unit_price, line_total)
 */
@Entity
@Table(
        name = "order_items",
        indexes = {
                @Index(name = "idx_order_items_order", columnList = "order_id"),
                @Index(name = "idx_order_items_variant", columnList = "variant_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "variant_id")
    private Long variantId;

    @Column(name = "product_code_snapshot", nullable = false, length = 40)
    private String productCodeSnapshot;

    @Column(name = "sku_snapshot", nullable = false, length = 64)
    private String skuSnapshot;

    @Column(name = "product_name_snapshot", nullable = false, length = 160)
    private String productNameSnapshot;

    @Column(name = "color_name_snapshot", nullable = false, length = 80)
    private String colorNameSnapshot;

    @Column(name = "size_label_snapshot", nullable = false, length = 20)
    private String sizeLabelSnapshot;

    @Column(name = "image_storage_key_snapshot", length = 255)
    private String imageStorageKeySnapshot;

    @Column(name = "image_media_level_snapshot", length = 30)
    private String imageMediaLevelSnapshot;

    @Column(name = "image_sprite_index_snapshot")
    private Byte imageSpriteIndexSnapshot;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "unit_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal unitPrice;

    @Column(name = "line_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal lineTotal;
}
