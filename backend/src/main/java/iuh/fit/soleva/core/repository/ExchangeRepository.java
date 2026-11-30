package iuh.fit.soleva.core.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Map;

@Repository @RequiredArgsConstructor
public class ExchangeRepository {
    private final CheckoutDataRepository data;
    public Map<String,Object> one(String sql,Object... args) { return data.one(sql,args); }
    public List<Map<String,Object>> query(String sql,Object... args) { return data.query(sql,args); }
    public int update(String sql,Object... args) { return data.update(sql,args); }
    public Map<String,Object> variant(long id) { return data.variant(id,true); }
    public Map<String,Object> view(long id) {
        return one("""
            SELECT e.*,o.order_code,u.full_name customer_name,u.email customer_email,
              i.product_name_snapshot product_name,i.color_name_snapshot original_color,i.size_label_snapshot original_size,
              c.name replacement_color,s.label replacement_size
            FROM exchange_requests e JOIN orders o ON o.id=e.order_id JOIN users u ON u.id=e.user_id
            JOIN order_items i ON i.id=e.order_item_id JOIN product_variants v ON v.id=e.replacement_variant_id
            JOIN colors c ON c.id=v.color_id JOIN sizes s ON s.id=v.size_id WHERE e.id=?
            """,id);
    }
    public int claimed(long itemId) {
        return ((Number)one("SELECT COALESCE(SUM(quantity),0) n FROM exchange_requests WHERE order_item_id=? AND status IN ('REQUESTED','APPROVED','COMPLETED')",itemId).get("n")).intValue()
                +((Number)one("SELECT COALESCE(SUM(quantity),0) n FROM after_sales_requests WHERE order_item_id=? AND request_type='RETURN' AND status IN ('REQUESTED','APPROVED','COMPLETED')",itemId).get("n")).intValue();
    }
    public int claimedForUpdate(long itemId) {
        // A locking/current read is required after waiting for the parent order lock.
        return query("SELECT quantity FROM exchange_requests WHERE order_item_id=? AND status IN ('REQUESTED','APPROVED','COMPLETED') FOR UPDATE",itemId)
                .stream().mapToInt(row->((Number)row.get("quantity")).intValue()).sum()
                +query("SELECT quantity FROM after_sales_requests WHERE order_item_id=? AND request_type='RETURN' AND status IN ('REQUESTED','APPROVED','COMPLETED') FOR UPDATE",itemId)
                .stream().mapToInt(row->((Number)row.get("quantity")).intValue()).sum();
    }
    public int reserved(long replacementVariantId,long excludeExchangeId,boolean lock) {
        String sql="SELECT COALESCE(SUM(quantity),0) n FROM exchange_requests WHERE replacement_variant_id=? AND status='APPROVED' AND reserve_expires_at>UTC_TIMESTAMP(6) AND id<>?"+(lock?" FOR UPDATE":"");
        return ((Number)one(sql,replacementVariantId,excludeExchangeId).get("n")).intValue();
    }
}
