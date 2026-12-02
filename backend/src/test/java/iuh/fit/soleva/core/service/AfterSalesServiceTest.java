package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AfterSalesDtos;
import iuh.fit.soleva.core.entity.Payment;
import iuh.fit.soleva.core.entity.PaymentStatus;
import iuh.fit.soleva.core.repository.AfterSalesRepository;
import iuh.fit.soleva.core.repository.PaymentRepository;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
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
    private static final String EVIDENCE_KEY = "22222222-2222-2222-2222-222222222222.png";
    private static final String EVENTS_SQL = "SELECT e.*,COALESCE(e.actor_name_override,u.full_name,'Hệ thống') actor_name FROM after_sales_events e LEFT JOIN users u ON u.id=e.actor_id WHERE request_id=? ORDER BY e.id";

    @Mock AfterSalesRepository data;
    @Mock OrderWorkflowService orders;
    @Mock CheckoutPricingService pricing;
    @Mock PaymentRepository payments;
    @Mock CatalogImageStorage storage;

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
        service = new AfterSalesService(data, orders, pricing, tx, payments, storage);
        lenient().when(data.one(contains("FROM order_status_history"), anyLong())).thenReturn(null);
        lenient().when(storage.existsUploaded(EVIDENCE_KEY)).thenReturn(true);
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
        when(data.query(EVENTS_SQL, 8L)).thenReturn(List.of());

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
        when(data.one("SELECT COUNT(*) n FROM orders o LEFT JOIN payments p ON p.order_id=o.id WHERE o.status='PENDING_CONFIRMATION' AND (o.payment_method='COD' OR p.status='PAID')"))
                .thenReturn(Map.of("n", 2L));
        when(data.one("SELECT COUNT(*) n FROM orders o JOIN payments p ON p.order_id=o.id WHERE o.status IN ('PENDING_CONFIRMATION','CONFIRMED') AND p.method='BANK_QR' AND p.status='UNPAID' AND p.claim_status='REPORTED'"))
                .thenReturn(Map.of("n", 1L));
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

        assertThat(counts.orders()).isEqualTo(2L);
        assertThat(counts.paymentClaims()).isEqualTo(1L);
        assertThat(counts.cancel()).isEqualTo(1L);
        assertThat(counts.exchange()).isEqualTo(2L);
        assertThat(counts.returns()).isEqualTo(4L);
        assertThat(counts.refunds()).isEqualTo(5L);
        assertThat(counts.statusCounts().get("orders")).containsEntry("", 7L).containsEntry("PENDING_CONFIRMATION", 3L);
        assertThat(counts.statusCounts().get("exchange")).containsEntry("", 2L).containsEntry("APPROVED", 1L);
        assertThat(counts.statusCounts().get("refunds")).containsEntry("", 8L).containsEntry("PENDING", 5L);
    }

    private void stubWriteContext(long orderId, long userId, Map<String, Object> orderRow) {
        when(data.one("SELECT user_id FROM orders WHERE id=?", orderId)).thenReturn(Map.of("user_id", userId));
        when(data.one(eq("SELECT id FROM users WHERE id=? FOR UPDATE"), anyLong())).thenReturn(Map.of("id", userId));
        when(data.one("SELECT * FROM orders WHERE id=? FOR UPDATE", orderId)).thenReturn(orderRow);
    }

    @Test
    void createReturnRequiresAtLeastOneEvidenceImageAndBankAccount() {
        Map<String, Object> order = new HashMap<>(Map.of("id", 10L, "user_id", 7L, "status", "COMPLETED",
                "subtotal", new BigDecimal("500000"), "discount_amount", BigDecimal.ZERO,
                "updated_at", LocalDateTime.now(ZoneOffset.UTC)));
        stubWriteContext(10L, 7L, order);
        when(data.one(eq("SELECT * FROM after_sales_requests WHERE user_id=? AND request_key=? FOR UPDATE"), eq(7L), anyString())).thenReturn(null);

        var missingPhoto = new AfterSalesDtos.Create(UUID.randomUUID(), "RETURN", 10L, 20L, 1, "Chật mũi giày",
                "MB Bank", "0000123456", "KHACH THU", null, List.of());
        assertThatThrownBy(() -> service.create(7L, missingPhoto))
                .isInstanceOf(CatalogException.class)
                .extracting(ex -> ((CatalogException) ex).getCode())
                .isEqualTo("EVIDENCE_IMAGES_REQUIRED");

        when(data.one("SELECT * FROM payments WHERE order_id=? FOR UPDATE", 10L))
                .thenReturn(Map.of("id", 50L, "status", "PAID", "amount", new BigDecimal("530000")));
        when(data.one("SELECT * FROM order_items WHERE id=? AND order_id=? FOR UPDATE", 20L, 10L))
                .thenReturn(Map.of("id", 20L, "variant_id", 101L, "quantity", 2, "line_total", new BigDecimal("500000")));
        when(data.one("SELECT COALESCE(SUM(line_total),0) amount FROM order_items WHERE order_id=? AND id<?", 10L, 20L))
                .thenReturn(Map.of("amount", BigDecimal.ZERO));

        var missingBank = new AfterSalesDtos.Create(UUID.randomUUID(), "RETURN", 10L, 20L, 1, "Chật mũi giày",
                null, null, null, null, List.of(EVIDENCE_KEY));
        assertThatThrownBy(() -> service.create(7L, missingBank))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("ngân hàng");
    }

    @Test
    void createCancelRequiresBankOnlyWhenPaidAndAllowsZeroPhotos() {
        Map<String, Object> order = new HashMap<>(Map.of("id", 11L, "user_id", 7L, "status", "CONFIRMED"));
        stubWriteContext(11L, 7L, order);
        when(data.one(eq("SELECT * FROM after_sales_requests WHERE user_id=? AND request_key=? FOR UPDATE"), eq(7L), anyString())).thenReturn(null);
        when(data.one("SELECT id FROM after_sales_requests WHERE order_id=? AND request_type='CANCEL' AND status='REQUESTED' FOR UPDATE", 11L))
                .thenReturn(null);
        when(data.one("SELECT * FROM payments WHERE order_id=? FOR UPDATE", 11L))
                .thenReturn(Map.of("id", 51L, "status", "PAID", "amount", new BigDecimal("700000")));

        var paidWithoutBank = new AfterSalesDtos.Create(UUID.randomUUID(), "CANCEL", 11L, null, null, "Đổi ý");
        assertThatThrownBy(() -> service.create(7L, paidWithoutBank))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("ngân hàng");

        when(data.one("SELECT * FROM payments WHERE order_id=? FOR UPDATE", 11L))
                .thenReturn(Map.of("id", 51L, "status", "UNPAID", "amount", new BigDecimal("700000")));
        when(data.one("SELECT LAST_INSERT_ID() id")).thenReturn(Map.of("id", 88L));
        when(pricing.encode(any())).thenReturn("{}");
        Map<String, Object> viewRow = new HashMap<>();
        viewRow.put("id", 88L);
        viewRow.put("request_type", "CANCEL");
        viewRow.put("order_id", 11L);
        viewRow.put("order_code", "SLVCOD123");
        viewRow.put("customer_name", "Duc");
        viewRow.put("customer_email", "duc@example.com");
        viewRow.put("reason", "Đổi ý");
        viewRow.put("status", "REQUESTED");
        viewRow.put("refund_amount", BigDecimal.ZERO);
        viewRow.put("restock_returned", false);
        viewRow.put("version", 0L);
        viewRow.put("created_at", LocalDateTime.now(ZoneOffset.UTC));
        when(data.view(88L)).thenReturn(viewRow);
        when(data.query(EVENTS_SQL, 88L)).thenReturn(List.of());

        var unpaidResult = service.create(7L, paidWithoutBank);
        assertThat(unpaidResult.status()).isEqualTo("REQUESTED");
        verify(data).update(contains("INSERT INTO after_sales_requests"), any(), eq("CANCEL"), eq(7L), eq(11L), isNull(), isNull(), eq("Đổi ý"), isNull(), eq(BigDecimal.ZERO), isNull(), isNull(), isNull(), isNull(), isNull());
    }

    @Test
    void quickCompleteReturnCopiesStoredRefundBankAccountToRefund() {
        when(data.one("SELECT order_id FROM after_sales_requests WHERE id=?", 9L)).thenReturn(Map.of("order_id", 10L));
        Map<String, Object> order = new HashMap<>(Map.of("id", 10L, "user_id", 7L, "status", "COMPLETED",
                "order_code", "SLVRET999", "recipient_name", "Duc", "recipient_email", "duc@example.com",
                "updated_at", LocalDateTime.now(ZoneOffset.UTC)));
        stubWriteContext(10L, 7L, order);
        when(data.one("SELECT order_code,recipient_name,recipient_email,user_id FROM orders WHERE id=?", 10L)).thenReturn(order);

        Map<String, Object> req = new HashMap<>();
        req.put("id", 9L);
        req.put("order_id", 10L);
        req.put("order_item_id", 20L);
        req.put("quantity", 1);
        req.put("request_type", "RETURN");
        req.put("status", "REQUESTED");
        req.put("refund_amount", new BigDecimal("500000"));
        req.put("refund_bank_name", "Techcombank");
        req.put("refund_account_number", "1903999888");
        req.put("refund_account_holder", "NGUYEN MINH ANH");
        req.put("version", 0L);
        when(data.one("SELECT * FROM after_sales_requests WHERE id=? FOR UPDATE", 9L)).thenReturn(req);
        when(data.one("SELECT * FROM payments WHERE order_id=? FOR UPDATE", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 50L, "status", "PAID", "amount", new BigDecimal("500000"))));
        when(data.one("SELECT variant_id FROM order_items WHERE id=?", 20L)).thenReturn(Map.of("variant_id", 101L));
        when(data.one("SELECT id FROM product_variants WHERE id=? FOR UPDATE", 101L)).thenReturn(Map.of("id", 101L));
        when(data.query("SELECT amount FROM refunds WHERE payment_id=? AND status<>'FAILED' FOR UPDATE", 50L)).thenReturn(List.of());
        when(data.one("SELECT LAST_INSERT_ID() id")).thenReturn(Map.of("id", 100L));
        Payment paymentEntity = Payment.builder().id(50L).status(PaymentStatus.PAID).build();
        when(payments.findByIdForUpdate(50L)).thenReturn(Optional.of(paymentEntity));
        when(pricing.encode(any())).thenReturn("{}");

        Map<String, Object> viewRow = new HashMap<>();
        viewRow.put("id", 9L);
        viewRow.put("request_type", "RETURN");
        viewRow.put("order_id", 10L);
        viewRow.put("order_code", "SLVRET999");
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
        viewRow.put("refund_id", 100L);
        viewRow.put("refund_status", "PENDING");
        viewRow.put("staff_note", "Đã nhận, kiểm tra hàng trả và lập khoản chờ hoàn tiền.");
        viewRow.put("restock_returned", true);
        viewRow.put("version", 1L);
        viewRow.put("created_at", LocalDateTime.now(ZoneOffset.UTC));
        when(data.view(9L)).thenReturn(viewRow);
        when(data.query(EVENTS_SQL, 9L)).thenReturn(List.of());

        var result = service.quickComplete(9L, 1L, new AfterSalesDtos.QuickComplete("", true, true, 0L));

        assertThat(result.refundId()).isEqualTo("100");
        verify(data).update(contains("bank_name,account_number,account_holder,bank_account_updated_at"),
                eq(50L), eq("return-refund-9"), eq(new BigDecimal("500000")), anyString(),
                eq("Techcombank"), eq("1903999888"), eq("NGUYEN MINH ANH"));
    }

    @Test
    void quickCompleteReturnOnExchangedItemRestocksReplacementVariantWhenSpecified() {
        when(data.one("SELECT order_id FROM after_sales_requests WHERE id=?", 12L)).thenReturn(Map.of("order_id", 10L));
        Map<String, Object> order = new HashMap<>(Map.of("id", 10L, "user_id", 7L, "status", "COMPLETED",
                "order_code", "SLVEXCHRET", "recipient_name", "Duc", "recipient_email", "duc@example.com",
                "updated_at", LocalDateTime.now(ZoneOffset.UTC).minusDays(16)));
        stubWriteContext(10L, 7L, order);
        when(data.one("SELECT order_code,recipient_name,recipient_email,user_id FROM orders WHERE id=?", 10L)).thenReturn(order);
        when(data.one("SELECT received_at FROM exchange_requests WHERE id=? AND order_item_id=? AND status='COMPLETED'", 11L, 20L))
                .thenReturn(Map.of("received_at", LocalDateTime.now(ZoneOffset.UTC).minusDays(2)));
        Map<String, Object> req = new HashMap<>();
        req.put("id", 12L); req.put("order_id", 10L); req.put("order_item_id", 20L); req.put("quantity", 1);
        req.put("request_type", "RETURN"); req.put("status", "REQUESTED");
        req.put("source_exchange_id", 11L); req.put("return_variant_id", 202L);
        req.put("refund_amount", new BigDecimal("500000")); req.put("version", 0L);
        when(data.one("SELECT * FROM after_sales_requests WHERE id=? FOR UPDATE", 12L)).thenReturn(req);
        when(data.one("SELECT * FROM payments WHERE order_id=? FOR UPDATE", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 50L, "status", "PAID", "amount", new BigDecimal("500000"))));
        when(data.one("SELECT id FROM product_variants WHERE id=? FOR UPDATE", 202L)).thenReturn(Map.of("id", 202L));
        when(data.query("SELECT amount FROM refunds WHERE payment_id=? AND status<>'FAILED' FOR UPDATE", 50L)).thenReturn(List.of());
        when(data.one("SELECT LAST_INSERT_ID() id")).thenReturn(Map.of("id", 105L));
        Payment paymentEntity = Payment.builder().id(50L).status(PaymentStatus.PAID).build();
        when(payments.findByIdForUpdate(50L)).thenReturn(Optional.of(paymentEntity));
        when(pricing.encode(any())).thenReturn("{}");

        Map<String, Object> viewRow = new HashMap<>();
        viewRow.put("id", 12L); viewRow.put("request_type", "RETURN"); viewRow.put("order_id", 10L);
        viewRow.put("order_code", "SLVEXCHRET"); viewRow.put("customer_name", "Duc"); viewRow.put("customer_email", "duc@example.com");
        viewRow.put("order_item_id", 20L); viewRow.put("product_name", "Hunter Core"); viewRow.put("color_name", "Đen");
        viewRow.put("size_label", "40"); viewRow.put("quantity", 1); viewRow.put("reason", "Giày đổi bị bung keo");
        viewRow.put("status", "COMPLETED"); viewRow.put("refund_amount", new BigDecimal("500000"));
        viewRow.put("refund_id", 105L); viewRow.put("refund_status", "PENDING"); viewRow.put("staff_note", "OK");
        viewRow.put("restock_returned", true); viewRow.put("version", 1L); viewRow.put("created_at", LocalDateTime.now(ZoneOffset.UTC));
        when(data.view(12L)).thenReturn(viewRow);
        when(data.query(EVENTS_SQL, 12L)).thenReturn(List.of());

        var res = service.quickComplete(12L, 1L, new AfterSalesDtos.QuickComplete("", true, true, 0L));
        assertThat(res.status()).isEqualTo("COMPLETED");
        verify(data).update("UPDATE product_variants SET stock_quantity=stock_quantity+?,version=version+1 WHERE id=?", 1, 202L);
    }
}
