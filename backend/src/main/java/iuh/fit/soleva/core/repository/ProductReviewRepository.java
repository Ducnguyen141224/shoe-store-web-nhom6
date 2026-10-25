package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.ProductReview;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;

public interface ProductReviewRepository extends JpaRepository<ProductReview, Long> {
    @Query("select r from ProductReview r where (:status is null or r.status=:status)")
    Page<ProductReview> searchAdmin(String status, Pageable pageable);
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ProductReview r where r.id=:id")
    java.util.Optional<ProductReview> findLocked(Long id);
    boolean existsByOrderItemId(Long orderItemId);
    boolean existsByProductId(Long productId);
    @Query("select r from ProductReview r where r.product.id=:productId and r.status='APPROVED'")
    Page<ProductReview> findByProductId(Long productId, Pageable pageable);
    @Query("select count(r) as total, coalesce(avg(r.rating), 0) as average from ProductReview r where r.product.id = :productId and r.status='APPROVED'")
    RatingAggregate summarize(Long productId);
    interface RatingAggregate { long getTotal(); double getAverage(); }
}
