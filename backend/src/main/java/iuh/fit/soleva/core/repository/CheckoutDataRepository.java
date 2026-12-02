package iuh.fit.soleva.core.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class CheckoutDataRepository {
    private final JdbcTemplate jdbc;

    public List<Map<String,Object>> query(String sql, Object... args) {
        return jdbc.query(sql, (rs,index) -> {
            var row=new java.util.LinkedHashMap<String,Object>();
            var metadata=rs.getMetaData();
            for(int column=1;column<=metadata.getColumnCount();column++) {
                int type=metadata.getColumnType(column);
                Object value=type==java.sql.Types.TIMESTAMP || type==java.sql.Types.TIMESTAMP_WITH_TIMEZONE
                    ? rs.getObject(column,java.time.LocalDateTime.class) : rs.getObject(column);
                row.put(metadata.getColumnLabel(column),value);
            }
            return row;
        },args);
    }
    public Map<String,Object> one(String sql, Object... args) {
        var rows = query(sql, args);
        return rows.isEmpty() ? null : rows.getFirst();
    }
    public int update(String sql, Object... args) {
        return jdbc.update(sql, args);
    }

    public Map<String,Object> variant(long id, boolean lock) {
        return one("""
            SELECT v.id, v.product_id, v.sku, v.stock_quantity, v.active, p.code, p.name, p.slug,
                   p.price, p.lifecycle_status, c.name color_name, c.active color_active,
                   s.label size_label, s.active size_active,
                   i.storage_key, i.media_kind, i.sprite_index
            FROM product_variants v JOIN products p ON p.id=v.product_id
            JOIN categories cat ON cat.id=p.category_id
            JOIN colors c ON c.id=v.color_id JOIN sizes s ON s.id=v.size_id
            LEFT JOIN product_images i ON i.product_id=p.id AND i.is_primary=1
            WHERE v.id=? AND cat.active=1
            """ + (lock ? " FOR UPDATE" : ""), id);
    }

    public int exchangeReservedStock(long variantId, boolean lock) {
        return query("""
            SELECT quantity FROM exchange_requests
            WHERE replacement_variant_id=? AND status='APPROVED'
              AND (return_delivery_status='DELIVERED_TO_SHOP' OR reserve_expires_at>UTC_TIMESTAMP(6))
            """ + (lock ? " FOR UPDATE" : ""), variantId).stream()
                .mapToInt(row -> ((Number) row.get("quantity")).intValue()).sum();
    }

    public List<Map<String,Object>> variants(long productId) {
        return query("""
            SELECT v.id, v.product_id, v.sku, v.stock_quantity, c.name color_name, c.hex_value,
                   s.label size_label, p.price
            FROM product_variants v JOIN products p ON p.id=v.product_id
            JOIN categories cat ON cat.id=p.category_id
            JOIN colors c ON c.id=v.color_id JOIN sizes s ON s.id=v.size_id
            WHERE v.product_id=? AND v.active=1 AND c.active=1 AND s.active=1
              AND p.lifecycle_status='ACTIVE' AND cat.active=1 ORDER BY c.id, s.sort_order
            """, productId);
    }
}
