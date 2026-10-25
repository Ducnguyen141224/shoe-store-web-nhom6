package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.ProductImage;
import org.springframework.data.jpa.repository.*;
import java.util.List;
import java.util.Optional;

public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {
    @EntityGraph(attributePaths = {"color"})
    List<ProductImage> findByProductIdOrderByPositionAscIdAsc(Long productId);
    boolean existsByProductIdAndPrimaryImageTrue(Long productId);
    boolean existsByColorId(Long colorId);
    @Query("select i.product.id from ProductImage i where i.id = :id")
    Optional<Long> findProductId(Long id);
}
