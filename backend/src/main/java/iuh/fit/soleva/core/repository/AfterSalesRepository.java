package iuh.fit.soleva.core.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository @RequiredArgsConstructor
public class AfterSalesRepository {
    private final CheckoutDataRepository data;
    public Map<String,Object> one(String sql,Object... args){return data.one(sql,args);}
    public List<Map<String,Object>> query(String sql,Object... args){return data.query(sql,args);}
    public int update(String sql,Object... args){return data.update(sql,args);}
    public Map<String,Object> view(long id){return one("""
        SELECT a.*,o.order_code,u.full_name customer_name,u.email customer_email,
          i.product_name_snapshot product_name,COALESCE(c.name,i.color_name_snapshot) color_name,COALESCE(s.label,i.size_label_snapshot) size_label,
          r.status refund_status
        FROM after_sales_requests a JOIN orders o ON o.id=a.order_id JOIN users u ON u.id=a.user_id
        LEFT JOIN order_items i ON i.id=a.order_item_id LEFT JOIN refunds r ON r.id=a.refund_id
        LEFT JOIN product_variants v ON v.id=a.return_variant_id
        LEFT JOIN colors c ON c.id=v.color_id LEFT JOIN sizes s ON s.id=v.size_id WHERE a.id=?
        """,id);}
    public List<Map<String,Object>> returns(long item,boolean lock){return query("""
        SELECT quantity,refund_amount FROM after_sales_requests WHERE order_item_id=? AND request_type='RETURN'
        AND status IN ('REQUESTED','APPROVED','COMPLETED')
        """+(lock?" FOR UPDATE":""),item);}
    public int claimed(long item,boolean lock){
        return claimed(item,null,lock);
    }
    public int claimed(long item,Long sourceExchangeId,boolean lock){
        int returned=query("SELECT quantity FROM after_sales_requests WHERE order_item_id=? AND source_exchange_id <=> ? AND request_type='RETURN' AND status IN ('REQUESTED','APPROVED','COMPLETED')"+(lock?" FOR UPDATE":""),item,sourceExchangeId)
                .stream().mapToInt(r->((Number)r.get("quantity")).intValue()).sum();
        return returned+query("SELECT quantity FROM exchange_requests WHERE order_item_id=? AND source_exchange_id <=> ? AND status IN ('REQUESTED','APPROVED','SHIPPING','DELIVERY_FAILED','COMPLETED')"+(lock?" FOR UPDATE":""),item,sourceExchangeId)
                .stream().mapToInt(r->((Number)r.get("quantity")).intValue()).sum();
    }
}
