package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "product_images")
@Getter @Setter @NoArgsConstructor
public class ProductImage {
    @Column(name="media_kind",nullable=false) private String mediaKind="FILE";
    @Column(name="sprite_index") @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.TINYINT) private Byte spriteIndex;
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Version private long version;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "color_id")
    private Color color;
    @Column(nullable = false, unique = true, length = 64)
    private String storageKey;
    @Column(nullable = false, length = 32)
    private String contentType;
    @Column(nullable = false) private long byteSize;
    @Column(nullable = false) private int width;
    @Column(nullable = false) private int height;
    @Column(nullable = false, length = 200) private String altText = "";
    @Column(nullable = false) private int position;
    @Column(name="is_primary",nullable = false) private boolean primaryImage;
}
