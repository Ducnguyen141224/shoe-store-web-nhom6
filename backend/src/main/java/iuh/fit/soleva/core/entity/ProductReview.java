package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name = "reviews") @Getter @Setter @NoArgsConstructor
public class ProductReview {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false) private Product product;
    @Column(nullable = false, unique = true) private Long orderItemId;
    @Column(name="user_id",nullable = false) private Long customerId;
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.TINYINT)
    @Column(nullable = false) private int rating;
    @Column(columnDefinition="text") private String content;
    @Column(nullable=false) private String status="APPROVED";
    @Column(nullable = false) private Instant createdAt;
}
