package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.service.ProductException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import static iuh.fit.soleva.core.service.ProductException.Reason.RELATED_SCHEMA_NOT_READY;

/**
 * Kiểm tra tham chiếu catalog và điểm ghép với đơn hàng của Đức.
 * Catalog dùng entity thật; không tạo schema đơn hàng giả trong ứng dụng.
 * SQL dùng đúng tên bảng/cột đã thống nhất; mọi tham số dữ liệu được bind bằng dấu ?.
 */
@Repository
@RequiredArgsConstructor
public class ProductRelationRepository {

    private final JdbcTemplate jdbc;
    private final VariantRepository variants;
    private final ProductImageRepository images;
    private final ProductReviewRepository reviews;

    public boolean hasActiveVariant(Long productId) {
        return variants.countUsableVariants(productId) > 0;
    }

    public boolean hasPrimaryImage(Long productId) {
        return images.existsByProductIdAndPrimaryImageTrue(productId);
    }

    public boolean hasOrderItems(Long productId) {
        // Review cũng là bằng chứng mua hàng, tiếp tục bảo vệ ngay cả khi module đơn lưu trữ dữ liệu cũ.
        if (reviews.existsByProductId(productId)) return true;
        if (!tableExists("order_items")) {
            return false;
        }
        if (!tableExists("product_variants")) {
            throw new ProductException(RELATED_SCHEMA_NOT_READY,
                    "Schema đơn hàng chưa nối đầy đủ với biến thể; chưa thể xóa sản phẩm.");
        }
        // Không lọc trạng thái đơn: đơn hủy hoặc dòng ẩn vẫn phải bảo vệ lịch sử.
        return exists("""
            select count(*) from order_items oi
            join product_variants v on v.id = oi.variant_id
            where v.product_id = ?
            """, productId);
    }

    public void deleteUnorderedCatalogRows(Long productId) {
        // Chỉ xóa metadata bằng JPA; file ảnh giữ lại cho snapshot đơn.
        images.deleteAll(images.findByProductIdOrderByPositionAscIdAsc(productId));
        images.flush();
        // JPA đánh dấu các entity đã xóa để tránh giữ con trỏ tới Product sắp bị xóa.
        variants.deleteAll(variants.findByProductIdOrderById(productId));
        variants.flush();
    }

    public boolean hasVariantOrderItems(Long variantId) {
        // Callers lock the variant first. Use a current read so a just-committed order is visible.
        return tableExists("order_items") && !jdbc.queryForList(
                "select id from order_items where variant_id = ? limit 1 for update", Long.class, variantId).isEmpty();
    }

    private boolean tableExists(String table) {
        Long count = jdbc.queryForObject("""
            select count(*) from information_schema.tables
            where table_schema = database() and table_name = ?
            """, Long.class, table);
        return count != null && count > 0;
    }

    private boolean exists(String sql, Long productId) {
        Long count = jdbc.queryForObject(sql, Long.class, productId);
        return count != null && count > 0;
    }
}
