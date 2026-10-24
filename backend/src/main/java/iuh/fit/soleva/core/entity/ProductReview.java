package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name = "product_reviews") @Getter @Setter @NoArgsConstructor
public class ProductReview {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false) private Product product;
    @Column(nullable = false, unique = true) private Long orderItemId;
    @Column(nullable = false) private Long customerId;
    @Column(nullable = false) private int rating;
    @Column(nullable = false, length = 2000) private String content;
    @Column(nullable = false) private Instant createdAt;
}
