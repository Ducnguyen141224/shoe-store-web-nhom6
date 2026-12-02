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
              i.product_name_snapshot product_name,oc.name original_color,os.label original_size,
              c.name replacement_color,s.label replacement_size
            FROM exchange_requests e JOIN orders o ON o.id=e.order_id JOIN users u ON u.id=e.user_id
            JOIN order_items i ON i.id=e.order_item_id JOIN product_variants v ON v.id=e.replacement_variant_id
            JOIN product_variants ov ON ov.id=e.source_variant_id JOIN colors oc ON oc.id=ov.color_id JOIN sizes os ON os.id=ov.size_id
            JOIN colors c ON c.id=v.color_id JOIN sizes s ON s.id=v.size_id WHERE e.id=?
            """,id);
    }
    public int claimed(long itemId) {
        return claimed(itemId,null,false);
    }
    public int claimedForUpdate(long itemId) {
        return claimed(itemId,null,true);
    }
    public int claimed(long itemId,Long sourceExchangeId,boolean lock) {
        // Completed exchanges consume their source lot, but create a separate received lot.
        return query("SELECT quantity FROM exchange_requests WHERE order_item_id=? AND source_exchange_id <=> ? AND status IN ('REQUESTED','APPROVED','SHIPPING','DELIVERY_FAILED','COMPLETED')"+(lock?" FOR UPDATE":""),itemId,sourceExchangeId)
                .stream().mapToInt(row->((Number)row.get("quantity")).intValue()).sum()
                +query("SELECT quantity FROM after_sales_requests WHERE order_item_id=? AND source_exchange_id <=> ? AND request_type='RETURN' AND status IN ('REQUESTED','APPROVED','COMPLETED')"+(lock?" FOR UPDATE":""),itemId,sourceExchangeId)
                .stream().mapToInt(row->((Number)row.get("quantity")).intValue()).sum();
    }
    public int reserved(long replacementVariantId,long excludeExchangeId,boolean lock) {
        String sql="SELECT COALESCE(SUM(quantity),0) n FROM exchange_requests WHERE replacement_variant_id=? AND status='APPROVED' AND (return_delivery_status='DELIVERED_TO_SHOP' OR reserve_expires_at>UTC_TIMESTAMP(6)) AND id<>?"+(lock?" FOR UPDATE":"");
        return ((Number)one(sql,replacementVariantId,excludeExchangeId).get("n")).intValue();
    }
}
