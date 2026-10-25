package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
public class Product {

    public enum Gender { MALE, FEMALE, UNISEX }

    public enum LifecycleStatus { DRAFT, ACTIVE, INACTIVE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Giúp phát hiện khi hai người cùng sửa một sản phẩm.
    @Version
    @Column(nullable = false)
    private long version;

    // Thay đổi biến thể/ảnh cũng tăng version sản phẩm để form cha tải lại dữ liệu.
    @Column(nullable = false)
    private long catalogRevision;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, unique = true, length = 180)
    private String slug;

    @Column(columnDefinition="text")
    private String description;

    @Column(length = 1000)
    private String material;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private Gender gender;

    @Column(precision = 19, scale = 0)
    private BigDecimal price;

    @Column(precision = 19, scale = 0)
    private BigDecimal compareAtPrice;

    // Trạng thái kinh doanh; badge NEW/SALE được tính riêng trong mapper.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LifecycleStatus lifecycleStatus = LifecycleStatus.DRAFT;

    private Instant publishedAt;
}
