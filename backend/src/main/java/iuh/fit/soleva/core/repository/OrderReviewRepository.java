package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.service.CatalogException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Adapter với đơn của Đức: orders(id,user_id,status), order_items(id,order_id,variant_id).
 * Không tạo schema/đơn hàng giả. Khi ghép tên cột khác, chỉ thay adapter này. */
@Repository @RequiredArgsConstructor
public class OrderReviewRepository {
    private final JdbcTemplate jdbc;

    public void requireCompletedPurchase(Long orderItemId, Long customerId, Long productId) {
        try {
            var rows = jdbc.query("""
                select o.user_id, o.status, v.product_id
                from order_items oi join orders o on o.id = oi.order_id
                join product_variants v on v.id = oi.variant_id
                where oi.id = ? for update
                """, (rs, row) -> new Purchase(rs.getLong("user_id"), rs.getString("status"), rs.getLong("product_id")), orderItemId);
            if (rows.isEmpty() || !rows.getFirst().customerId().equals(customerId) || !rows.getFirst().productId().equals(productId)) {
                throw new CatalogException(404, "PURCHASE_NOT_FOUND", "Không tìm thấy dòng hàng của bạn cho sản phẩm này.");
            }
            if (!"COMPLETED".equals(rows.getFirst().status())) {
                throw new CatalogException(409, "ORDER_NOT_COMPLETED", "Chỉ đánh giá sau khi đơn hàng hoàn thành.");
            }
        } catch (DataAccessException ex) {
            throw new CatalogException(503, "PURCHASE_HISTORY_UNAVAILABLE", "Chưa kết nối được lịch sử đơn hàng. Cần ghép schema đơn của nhóm.");
        }
    }
    private record Purchase(Long customerId, String status, Long productId) {}
}
