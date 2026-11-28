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
    @EntityGraph(attributePaths = {"product", "product.category", "color"})
    @Query("""
        select i from ProductImage i
        where i.product.lifecycleStatus = iuh.fit.soleva.core.entity.Product.LifecycleStatus.ACTIVE
          and i.product.category.active = true
        order by i.primaryImage desc, i.position asc, i.id asc
        """)
    List<ProductImage> findAllForVisibleProducts();

    @Query("select i.product.id from ProductImage i where i.id = :id")
    Optional<Long> findProductId(Long id);
}
