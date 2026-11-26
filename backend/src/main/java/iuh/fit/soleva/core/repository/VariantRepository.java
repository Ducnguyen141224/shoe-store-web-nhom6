package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.ProductVariant;
import iuh.fit.soleva.core.entity.Product.LifecycleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import java.util.List;
import java.util.Optional;

public interface VariantRepository extends JpaRepository<ProductVariant, Long> {
    @EntityGraph(attributePaths = {"product", "product.category", "color", "size"})
    @Query("select v from ProductVariant v where v.product.id in :productIds")
    List<ProductVariant> findForAssistant(java.util.Collection<Long> productIds);
    @EntityGraph(attributePaths = {"product", "product.category", "color", "size"})
    List<ProductVariant> findByProductIdOrderById(Long productId);

    Optional<ProductVariant> findBySkuIgnoreCase(String sku);
    boolean existsByProductIdAndColorIdAndSizeId(Long productId, Long colorId, Long sizeId);
    boolean existsByColorId(Long colorId);
    boolean existsBySizeId(Long sizeId);

    @Query("select v.product.id from ProductVariant v where v.id = :id")
    Optional<Long> findProductId(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from ProductVariant v where v.id = :id")
    Optional<ProductVariant> findByIdForUpdate(Long id);

    @Query("""
        select count(v) from ProductVariant v
        where v.product.id = :productId and v.active = true
          and v.color.active = true and v.size.active = true and v.stockInitialized = true
        """)
    long countUsableVariants(Long productId);

    @Query("select distinct v.product.id from ProductVariant v where v.color.id = :colorId")
    List<Long> findProductIdsByColorId(Long colorId);

    long countByColorIdAndActiveTrueAndProductLifecycleStatus(Long id, LifecycleStatus status);
    long countBySizeIdAndActiveTrueAndProductLifecycleStatus(Long id, LifecycleStatus status);
}
