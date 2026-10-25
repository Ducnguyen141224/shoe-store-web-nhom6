package iuh.fit.soleva.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "order_items")
@Getter
@Setter
@NoArgsConstructor
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private Order order;

    @Column(name = "variant_id")
    private Long variantId;

    @Column(name = "product_code_snapshot")
    private String productCodeSnapshot;

    @Column(name = "sku_snapshot")
    private String skuSnapshot;

    @Column(name = "product_name_snapshot")
    private String productNameSnapshot;

    @Column(name = "color_name_snapshot")
    private String colorNameSnapshot;

    @Column(name = "size_label_snapshot")
    private String sizeLabelSnapshot;

    @Column(name = "image_storage_key_snapshot")
    private String imageStorageKeySnapshot;

    @Column(name = "image_media_kind_snapshot")
    private String imageMediaKindSnapshot;

    @Column(name = "image_sprite_index_snapshot")
    private Byte imageSpriteIndexSnapshot;

    @Column(name = "quantity")
    private Integer quantity;

    @Column(name = "unit_price", precision = 19, scale = 0)
    private BigDecimal unitPrice;

    @Column(name = "line_total", precision = 19, scale = 0)
    private BigDecimal lineTotal;
}