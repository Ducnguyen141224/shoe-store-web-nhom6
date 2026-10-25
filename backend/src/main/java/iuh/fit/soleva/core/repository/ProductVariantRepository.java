package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.ProductVariant;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

    Optional<ProductVariant> findBySku(String sku);

    List<ProductVariant> findByProductId(Long productId);

    Optional<ProductVariant> findByProductIdAndColorIdAndSizeId(Long productId, Long colorId, Long sizeId);

    /**
     * Khóa dòng ghi PESSIMISTIC_WRITE theo thứ tự id tăng dần (ORDER BY v.id ASC)
     * để chống race-condition và loại trừ hoàn toàn nguy cơ deadlock khi nhiều giao dịch
     * trừ kho chạy song song.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM ProductVariant v WHERE v.id IN :ids ORDER BY v.id ASC")
    List<ProductVariant> findAllByIdInOrderByIdAscForUpdate(@Param("ids") Collection<Long> ids);

    @Query("SELECT COALESCE(SUM(v.stockQuantity), 0) FROM ProductVariant v WHERE v.product.id = :productId")
    Integer sumStockByProductId(@Param("productId") Long productId);

    @Query("SELECT COALESCE(SUM(v.stockQuantity), 0) FROM ProductVariant v WHERE v.active = true")
    Integer sumTotalStock();

    @Query("SELECT v FROM ProductVariant v WHERE v.active = true AND v.stockQuantity < :threshold ORDER BY v.stockQuantity ASC")
    List<ProductVariant> findLowStockVariants(@Param("threshold") int threshold);
}
