package iuh.fit.soleva.core.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class DashboardAfterSalesRepository {
    private final CheckoutDataRepository data;

    public Map<String,Object> totals(String start, String end) {
        return data.one("""
            SELECT
              (SELECT COUNT(DISTINCT order_id) FROM order_status_history
                WHERE to_status='CANCELLED' AND occurred_at>=? AND occurred_at<?) cancelled,
              (SELECT COALESCE(SUM(amount),0) FROM refunds
                WHERE status='COMPLETED' AND confirmed_at>=? AND confirmed_at<?) refunded
            """, start,end,start,end);
    }
    public List<Map<String,Object>> requests(String start, String end) {
        return data.query("""
            SELECT 'EXCHANGE' kind,status,COUNT(*) total FROM exchange_requests
              WHERE created_at>=? AND created_at<? GROUP BY status
            UNION ALL
            SELECT 'RETURN' kind,status,COUNT(*) total FROM after_sales_requests
              WHERE request_type='RETURN' AND created_at>=? AND created_at<? GROUP BY status
            """,start,end,start,end);
    }
    public Map<String,Object> pending() {
        return data.one("""
            SELECT
              (SELECT COUNT(*) FROM after_sales_requests WHERE request_type='CANCEL' AND status='REQUESTED') cancellations,
              (SELECT COUNT(*) FROM exchange_requests WHERE status IN ('REQUESTED','APPROVED','SHIPPING','DELIVERY_FAILED')) exchanges,
              (SELECT COUNT(*) FROM after_sales_requests WHERE request_type='RETURN' AND status IN ('REQUESTED','APPROVED')) returns,
              (SELECT COUNT(*) FROM refunds WHERE status='PENDING') refunds,
              (SELECT COALESCE(SUM(amount),0) FROM refunds WHERE status='PENDING') refundAmount
            """);
    }
    public List<Map<String,Object>> recent(String start, String end) {
        return data.query("""
            SELECT * FROM (
              SELECT a.id requestId,a.request_type kind,a.order_id orderId,o.order_code orderCode,
                a.reason,a.status,a.refund_amount amount,a.created_at createdAt
              FROM after_sales_requests a JOIN orders o ON o.id=a.order_id
              WHERE a.created_at>=? AND a.created_at<?
              UNION ALL
              SELECT e.id,'EXCHANGE',e.order_id,o.order_code,e.reason,e.status,NULL,e.created_at
              FROM exchange_requests e JOIN orders o ON o.id=e.order_id
              WHERE e.created_at>=? AND e.created_at<?
              UNION ALL
              SELECT r.id,'REFUND',p.order_id,o.order_code,r.reason,r.status,r.amount,r.created_at
              FROM refunds r JOIN payments p ON p.id=r.payment_id JOIN orders o ON o.id=p.order_id
              WHERE r.created_at>=? AND r.created_at<?
            ) recent ORDER BY createdAt DESC,kind,requestId DESC LIMIT 5
            """,start,end,start,end,start,end);
    }
}
