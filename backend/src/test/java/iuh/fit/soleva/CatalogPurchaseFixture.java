package iuh.fit.soleva;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
/** Snapshot đầy đủ theo schema chung, chỉ dùng trong database _test. */
final class CatalogPurchaseFixture {
    static void account(JdbcTemplate jdbc,long user,String role) {
        jdbc.update("""
            INSERT IGNORE INTO users(id,role_id,full_name,email,normalized_email,password_hash)
            SELECT ?,id,'Khách kiểm thử',?,?,? FROM roles WHERE code=?
            """,user,"catalog-"+user+"@example.invalid","catalog-"+user+"@example.invalid",
            new BCryptPasswordEncoder().encode("catalog-test-password"),role);
    }
    static long purchaseVariant(JdbcTemplate jdbc,long variant,long user,String status) {
        account(jdbc,user,"CUSTOMER");
        jdbc.update("""
            INSERT INTO orders(order_code,user_id,recipient_name,recipient_email,recipient_phone,shipping_address,payment_method,
                subtotal,discount_amount,shipping_fee,total_amount,free_shipping_threshold_snapshot,base_shipping_fee_snapshot,status)
            SELECT ?,?,'Khách kiểm thử','test@example.invalid','0900000000','Địa chỉ kiểm thử','COD',
                p.price,0,0,p.price,1500000,30000,? FROM product_variants v JOIN products p ON p.id=v.product_id WHERE v.id=?
            ""","TEST-"+java.util.UUID.randomUUID(),user,status,variant);
        long order=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        jdbc.update("""
            INSERT INTO order_items(order_id,variant_id,product_code_snapshot,sku_snapshot,product_name_snapshot,color_name_snapshot,size_label_snapshot,quantity,unit_price,line_total)
            SELECT ?,v.id,p.code,v.sku,p.name,c.name,s.label,1,p.price,p.price
            FROM product_variants v JOIN products p ON p.id=v.product_id JOIN colors c ON c.id=v.color_id JOIN sizes s ON s.id=v.size_id WHERE v.id=?
            """,order,variant);
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
    }
}
