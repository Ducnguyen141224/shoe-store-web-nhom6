package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AfterSalesDtos;
import iuh.fit.soleva.core.entity.Payment;
import iuh.fit.soleva.core.entity.PaymentStatus;
import iuh.fit.soleva.core.repository.AfterSalesRepository;
import iuh.fit.soleva.core.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AfterSalesServiceTest {
    @Mock AfterSalesRepository data;
    @Mock OrderWorkflowService orders;
    @Mock CheckoutPricingService pricing;
    @Mock PaymentRepository payments;

    TransactionTemplate tx;
    AfterSalesService service;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(mock(TransactionStatus.class));
            }
        };
        service = new AfterSalesService(data, orders, pricing, tx, payments);
    }

    @Test
    void optionsDisableReturnsAfterFourteenDays() {
        when(data.one("SELECT * FROM orders WHERE id=?", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 10L, "user_id", 7L, "status", "COMPLETED",
                        "updated_at", LocalDateTime.now(ZoneOffset.UTC).minusDays(15))));
        when(data.one("SELECT id FROM after_sales_requests WHERE order_id=? AND request_type='CANCEL' AND status='REQUESTED'", 10L)).thenReturn(null);
        when(data.one("SELECT * FROM payments WHERE order_id=?", 10L)).thenReturn(Map.of("id", 50L, "status", "PAID"));
        when(data.query("SELECT * FROM order_items WHERE order_id=? ORDER BY id", 10L)).thenReturn(List.of());

        var opts = service.options(10L, 7L);

        assertThat(opts.returnEligible()).isFalse();
        assertThat(opts.returnMessage()).contains("14 ngày");
    }

    @Test
    void quickCompleteReturnRestocksCreatesRefundAndNotifiesCustomer() {
        when(data.one("SELECT order_id FROM after_sales_requests WHERE id=?", 8L)).thenReturn(Map.of("order_id", 10L));
        when(data.one("SELECT user_id FROM orders WHERE id=?", 10L)).thenReturn(Map.of("user_id", 7L));
        when(data.one(eq("SELECT id FROM users WHERE id=? FOR UPDATE"), anyLong())).thenReturn(Map.of("id", 1L));
        Map<String, Object> order = new HashMap<>(Map.of("id", 10L, "user_id", 7L, "status", "COMPLETED",
                "order_code", "SLVRET123456", "recipient_name", "Duc", "recipient_email", "duc@example.com",
                "updated_at", LocalDateTime.now(ZoneOffset.UTC)));
        when(data.one("SELECT * FROM orders WHERE id=? FOR UPDATE", 10L)).thenReturn(order);
        when(data.one("SELECT order_code,recipient_name,recipient_email,user_id FROM orders WHERE id=?", 10L)).thenReturn(order);

        Map<String, Object> req = new HashMap<>();
        req.put("id", 8L);
        req.put("order_id", 10L);
        req.put("order_item_id", 20L);
        req.put("quantity", 1);
        req.put("request_type", "RETURN");
        req.put("status", "REQUESTED");
        req.put("refund_amount", new BigDecimal("500000"));
        req.put("version", 0L);
        when(data.one("SELECT * FROM after_sales_requests WHERE id=? FOR UPDATE", 8L)).thenReturn(req);
        when(data.one("SELECT * FROM payments WHERE order_id=? FOR UPDATE", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 50L, "status", "PAID", "amount", new BigDecimal("500000"))));
        when(data.one("SELECT variant_id FROM order_items WHERE id=?", 20L)).thenReturn(Map.of("variant_id", 101L));
        when(data.one("SELECT id FROM product_variants WHERE id=? FOR UPDATE", 101L)).thenReturn(Map.of("id", 101L));
        when(data.query("SELECT amount FROM refunds WHERE payment_id=? AND status<>'FAILED' FOR UPDATE", 50L)).thenReturn(List.of());
        when(data.one("SELECT LAST_INSERT_ID() id")).thenReturn(Map.of("id", 99L));
        Payment paymentEntity = Payment.builder().id(50L).status(PaymentStatus.PAID).build();
        when(payments.findByIdForUpdate(50L)).thenReturn(Optional.of(paymentEntity));
        when(pricing.encode(any())).thenReturn("{}");

        Map<String, Object> viewRow = new HashMap<>();
        viewRow.put("id", 8L);
        viewRow.put("request_type", "RETURN");
        viewRow.put("order_id", 10L);
        viewRow.put("order_code", "SLVRET123456");
        viewRow.put("customer_name", "Duc");
        viewRow.put("customer_email", "duc@example.com");
        viewRow.put("order_item_id", 20L);
        viewRow.put("product_name", "Hunter Core");
        viewRow.put("color_name", "Đen");
        viewRow.put("size_label", "40");
        viewRow.put("quantity", 1);
        viewRow.put("reason", "Không vừa");
        viewRow.put("status", "COMPLETED");
        viewRow.put("refund_amount", new BigDecimal("500000"));
        viewRow.put("refund_id", 99L);
        viewRow.put("refund_status", "PENDING");
        viewRow.put("staff_note", "Đã nhận, kiểm tra hàng trả và lập khoản chờ hoàn tiền.");
        viewRow.put("restock_returned", true);
        viewRow.put("version", 1L);
        viewRow.put("created_at", LocalDateTime.now(ZoneOffset.UTC));
        when(data.view(8L)).thenReturn(viewRow);
        when(data.query("SELECT e.*,u.full_name actor_name FROM after_sales_events e JOIN users u ON u.id=e.actor_id WHERE request_id=? ORDER BY e.id", 8L))
                .thenReturn(List.of());

        var result = service.quickComplete(8L, 1L, new AfterSalesDtos.QuickComplete("", true, true, 0L));

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(paymentEntity.getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
        verify(data).update("UPDATE product_variants SET stock_quantity=stock_quantity+?,version=version+1 WHERE id=?", 1, 101L);
        verify(data).update(contains("INSERT INTO refunds"), eq(50L), eq("return-refund-8"), eq(new BigDecimal("500000")), anyString());
        verify(data).update(contains("INSERT IGNORE INTO email_outbox"), any(), eq(7L), eq("AFTER_SALES_UPDATED"), eq("duc@example.com"), any());
    }

    @Test
    void pendingCountsAggregatesAllOpenQueues() {
        when(data.query("SELECT status,COUNT(*) n FROM orders GROUP BY status"))
                .thenReturn(List.of(Map.of("status", "PENDING_CONFIRMATION", "n", 3L), Map.of("status", "COMPLETED", "n", 4L)));
        when(data.query("SELECT request_type,status,COUNT(*) n FROM after_sales_requests GROUP BY request_type,status"))
                .thenReturn(List.of(
                        Map.of("request_type", "CANCEL", "status", "REQUESTED", "n", 1L),
                        Map.of("request_type", "CANCEL", "status", "COMPLETED", "n", 2L),
                        Map.of("request_type", "RETURN", "status", "REQUESTED", "n", 2L),
                        Map.of("request_type", "RETURN", "status", "APPROVED", "n", 2L)
                ));
        when(data.query("SELECT status,COUNT(*) n FROM exchange_requests GROUP BY status"))
                .thenReturn(List.of(Map.of("status", "REQUESTED", "n", 1L), Map.of("status", "APPROVED", "n", 1L)));
        when(data.query("SELECT status,COUNT(*) n FROM refunds GROUP BY status"))
                .thenReturn(List.of(Map.of("status", "PENDING", "n", 5L), Map.of("status", "COMPLETED", "n", 3L)));

        var counts = service.pendingCounts();

        assertThat(counts.orders()).isEqualTo(3L);
        assertThat(counts.cancel()).isEqualTo(1L);
        assertThat(counts.exchange()).isEqualTo(2L);
        assertThat(counts.returns()).isEqualTo(4L);
        assertThat(counts.refunds()).isEqualTo(5L);
        assertThat(counts.statusCounts().get("orders")).containsEntry("", 7L).containsEntry("PENDING_CONFIRMATION", 3L);
        assertThat(counts.statusCounts().get("exchange")).containsEntry("", 2L).containsEntry("APPROVED", 1L);
        assertThat(counts.statusCounts().get("refunds")).containsEntry("", 8L).containsEntry("PENDING", 5L);
    }
}
