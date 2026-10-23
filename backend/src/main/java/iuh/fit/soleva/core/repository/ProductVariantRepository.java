package iuh.fit.soleva.core.repository;
import iuh.fit.soleva.core.entity.ProductVariant;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {
    @EntityGraph(attributePaths = "product") List<ProductVariant> findByProductIdOrderById(long productId);
    @EntityGraph(attributePaths = "product") Optional<ProductVariant> findBySku(String sku);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select v from ProductVariant v where v.id = :id")
    Optional<ProductVariant> lockById(@Param("id") long id);
}
