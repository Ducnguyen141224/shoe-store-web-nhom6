package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.ExchangeDtos;
import iuh.fit.soleva.core.dto.ShippingWebhookDtos;
import iuh.fit.soleva.core.repository.ExchangeRepository;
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
class ExchangeServiceTest {
    private static final String EVIDENCE_KEY = "11111111-1111-1111-1111-111111111111.png";

    @Mock ExchangeRepository data;
    @Mock CheckoutPricingService pricing;
    @Mock CatalogImageStorage storage;

    TransactionTemplate tx;
    ExchangeService service;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(mock(TransactionStatus.class));
            }
        };
        service = new ExchangeService(data, pricing, tx, storage);
        lenient().when(data.one(contains("FROM order_status_history"), anyLong())).thenReturn(null);
        lenient().when(data.one(eq("SELECT source_exchange_id FROM exchange_requests WHERE id=?"), anyLong())).thenReturn(null);
        lenient().when(storage.existsUploaded(EVIDENCE_KEY)).thenReturn(true);
    }

    private void stubView(long id, String status, LocalDateTime reserveExpiresAt) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", id);
        row.put("order_id", 10L);
        row.put("order_item_id", 20L);
        row.put("user_id", 7L);
        row.put("order_code", "SLVEXCH12345");
        row.put("customer_name", "Nguyen Van Duc");
        row.put("customer_email", "duc@example.com");
        row.put("product_name", "Hunter Core");
        row.put("original_color", "Đen");
        row.put("original_size", "40");
        row.put("replacement_color", "Đen");
        row.put("replacement_size", "41");
        row.put("quantity", 1);
        row.put("reason", "Chật mũi");
        row.put("status", status);
        row.put("staff_note", "OK");
        row.put("restock_returned", true);
        row.put("version", 1L);
        row.put("created_at", LocalDateTime.now(ZoneOffset.UTC));
        row.put("updated_at", LocalDateTime.now(ZoneOffset.UTC));
        row.put("reserve_expires_at", reserveExpiresAt);
        row.put("evidence_images_json", "[\"" + EVIDENCE_KEY + "\"]");
        when(data.view(id)).thenReturn(row);
        when(data.query(startsWith("SELECT e.status"), eq(id))).thenReturn(List.of());
    }

    private void stubLockedExchange(long id, String status) {
        when(data.one("SELECT order_id FROM exchange_requests WHERE id=?", id)).thenReturn(Map.of("order_id", 10L));
        when(data.one("SELECT * FROM orders WHERE id=? FOR UPDATE", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 10L, "order_code", "SLVEXCH12345", "status", "COMPLETED", "updated_at", LocalDateTime.now(ZoneOffset.UTC))));
        lenient().when(data.one("SELECT * FROM orders WHERE id=?", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 10L, "order_code", "SLVEXCH12345", "status", "COMPLETED", "updated_at", LocalDateTime.now(ZoneOffset.UTC))));
        Map<String, Object> req = new HashMap<>();
        req.put("id", id);
        req.put("order_id", 10L);
        req.put("order_item_id", 20L);
        req.put("user_id", 7L);
        req.put("replacement_variant_id", 202L);
        req.put("quantity", 1);
        req.put("status", status);
        req.put("version", 0L);
        when(data.one("SELECT * FROM exchange_requests WHERE id=? FOR UPDATE", id)).thenReturn(req);
        lenient().when(data.one("SELECT status FROM payments WHERE order_id=? FOR UPDATE", 10L)).thenReturn(Map.of("status", "PAID"));
        lenient().when(data.one("SELECT order_code,recipient_name,recipient_email,user_id FROM orders WHERE id=?", 10L))
                .thenReturn(Map.of("order_code", "SLVEXCH12345", "recipient_name", "Duc", "recipient_email", "duc@example.com", "user_id", 7L));
        lenient().when(pricing.encode(any())).thenReturn("{}");
    }

    @Test
    void expiredFourteenDayOrderCannotCreateExchange() {
        when(data.one("SELECT * FROM order_items WHERE id=?", 20L)).thenReturn(Map.of("id", 20L, "order_id", 10L, "variant_id", 101L));
        when(data.one("SELECT * FROM orders WHERE id=? FOR UPDATE", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 10L, "user_id", 7L, "status", "COMPLETED", "updated_at", LocalDateTime.now(ZoneOffset.UTC).minusDays(15))));
        when(data.one("SELECT * FROM order_items WHERE id=? FOR UPDATE", 20L)).thenReturn(Map.of("id", 20L, "quantity", 1, "variant_id", 101L));
        when(data.one(contains("WHERE user_id=? AND request_key=?"), eq(7L), anyString())).thenReturn(null);

        assertThatThrownBy(() -> service.create(7L, new ExchangeDtos.Create(
                UUID.randomUUID(), 20L, 202L, 1, "Chật", null, List.of(EVIDENCE_KEY))))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("14 ngày");
    }

    @Test
    void createExchangeRequiresAtLeastOneValidEvidenceImage() {
        when(data.one("SELECT * FROM order_items WHERE id=?", 20L)).thenReturn(Map.of("id", 20L, "order_id", 10L, "variant_id", 101L));
        when(data.one("SELECT * FROM orders WHERE id=? FOR UPDATE", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 10L, "user_id", 7L, "status", "COMPLETED", "updated_at", LocalDateTime.now(ZoneOffset.UTC))));
        when(data.one("SELECT * FROM order_items WHERE id=? FOR UPDATE", 20L)).thenReturn(Map.of("id", 20L, "quantity", 1, "variant_id", 101L));
        when(data.one(contains("WHERE user_id=? AND request_key=?"), eq(7L), anyString())).thenReturn(null);

        assertThatThrownBy(() -> service.create(7L, new ExchangeDtos.Create(
                UUID.randomUUID(), 20L, 202L, 1, "Bung keo")))
                .isInstanceOf(CatalogException.class)
                .extracting(ex -> ((CatalogException) ex).getCode())
                .isEqualTo("EVIDENCE_IMAGES_REQUIRED");
    }

    @Test
    void approveAllowsEmptyNoteAndReservesReplacementForSevenDays() {
        stubLockedExchange(5L, "REQUESTED");
        when(data.one("SELECT id FROM product_variants WHERE id=? FOR UPDATE", 202L)).thenReturn(Map.of("id", 202L));
        when(data.variant(202L)).thenReturn(Map.of("id", 202L, "stock_quantity", 3));
        when(data.reserved(202L, 5L, true)).thenReturn(1);
        stubView(5L, "APPROVED", LocalDateTime.now(ZoneOffset.UTC).plusDays(7));

        var view = service.process(5L, 1L, new ExchangeDtos.Decision("APPROVED", "", false, false, 0L));

        assertThat(view.status()).isEqualTo("APPROVED");
        assertThat(view.reserveExpiresAt()).isNotNull();
        verify(data).update(contains("UPDATE exchange_requests SET status=?,staff_note=?"),
                eq("APPROVED"), contains("7 ngày"), eq(1L), eq(false), isNotNull(), eq(5L));
        verify(data).update(contains("INSERT IGNORE INTO email_outbox"), any(), eq(7L), eq("EXCHANGE_UPDATED"), eq("duc@example.com"), any());
    }

    @Test
    void rejectRequiresExplicitReason() {
        stubLockedExchange(6L, "REQUESTED");

        assertThatThrownBy(() -> service.process(6L, 1L, new ExchangeDtos.Decision("REJECTED", "   ", false, false, 0L)))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("từ chối");
    }

    @Test
    void shippingApprovedExchangeAutoGeneratesTrackingAndWaitsForWebhookOrCustomerReceipt() {
        stubLockedExchange(7L, "APPROVED");
        lenient().when(data.one(contains("tracking_code"), anyString())).thenReturn(null);
        when(data.one("SELECT * FROM order_items WHERE id=?", 20L)).thenReturn(Map.of("id", 20L, "variant_id", 101L));
        when(data.one("SELECT product_id FROM product_variants WHERE id=?", 101L)).thenReturn(Map.of("product_id", 99L));
        when(data.one(eq("SELECT id FROM product_variants WHERE id=? FOR UPDATE"), anyLong())).thenReturn(Map.of("id", 101L));
        when(data.variant(202L)).thenReturn(Map.of("id", 202L, "product_id", 99L, "stock_quantity", 5));
        when(data.reserved(202L, 7L, true)).thenReturn(0);
        when(data.update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), anyInt(), anyLong(), anyInt())).thenReturn(1);
        stubView(7L, "SHIPPING", null);

        var view = service.process(7L, 1L, new ExchangeDtos.Decision("SHIPPING", "", true, true, 0L, "GHN", ""));

        assertThat(view.status()).isEqualTo("SHIPPING");
        verify(data).update(contains("outbound_delivery_status='AWAITING_PICKUP'"),
                anyString(), eq(1L), eq(true), eq("GHN"), argThat(code -> String.valueOf(code).matches("^GHN\\d{8}$")), eq(7L));
        verify(data).update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), eq(-1), eq(202L), eq(-1));
        verify(data).update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), eq(1), eq(101L), eq(1));
    }

    @Test
    void confirmReturnThenShipReplacementSeparatesStockOperationsAndBlocksReject() {
        stubLockedExchange(8L, "APPROVED");
        Map<String, Object> lockedReq = data.one("SELECT * FROM exchange_requests WHERE id=? FOR UPDATE", 8L);
        lenient().when(data.one(contains("tracking_code"), anyString())).thenReturn(null);
        when(data.one("SELECT * FROM order_items WHERE id=?", 20L)).thenReturn(Map.of("id", 20L, "variant_id", 101L));
        when(data.one(eq("SELECT id FROM product_variants WHERE id=? FOR UPDATE"), anyLong())).thenReturn(Map.of("id", 101L));
        when(data.update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), anyInt(), anyLong(), anyInt())).thenReturn(1);
        stubView(8L, "APPROVED", LocalDateTime.now(ZoneOffset.UTC).plusDays(30));

        var received = service.confirmReturnReceived(8L, 1L, new ExchangeDtos.ConfirmReturn(true, true, "", 0L));
        assertThat(received.status()).isEqualTo("APPROVED");
        verify(data).update(contains("return_delivery_status='DELIVERED_TO_SHOP'"), eq(true), anyString(), eq(1L), eq(8L));
        verify(data, times(1)).update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), eq(1), eq(101L), eq(1));

        lockedReq.put("return_delivery_status", "DELIVERED_TO_SHOP");
        lockedReq.put("restock_returned", true);
        assertThatThrownBy(() -> service.process(8L, 1L, new ExchangeDtos.Decision("REJECTED", "Đổi ý không nhận", false, false, 0L)))
                .isInstanceOf(CatalogException.class)
                .extracting(ex -> ((CatalogException) ex).getCode())
                .isEqualTo("EXCHANGE_RETURN_ALREADY_ACCEPTED");

        when(data.one("SELECT product_id FROM product_variants WHERE id=?", 101L)).thenReturn(Map.of("product_id", 99L));
        when(data.variant(202L)).thenReturn(Map.of("id", 202L, "product_id", 99L, "stock_quantity", 5));
        when(data.reserved(202L, 8L, true)).thenReturn(0);
        stubView(8L, "SHIPPING", null);

        var shipped = service.process(8L, 1L, new ExchangeDtos.Decision("SHIPPING", "", false, false, 0L, "GHN", ""));
        assertThat(shipped.status()).isEqualTo("SHIPPING");
        verify(data).update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), eq(-1), eq(202L), eq(-1));
        verify(data, times(1)).update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), eq(1), eq(101L), eq(1));
    }

    @Test
    void outboundWebhookLifecycleCompletesExchangeAndHandlesFailure() {
        when(data.one("SELECT * FROM orders WHERE id=? FOR UPDATE", 10L))
                .thenReturn(Map.of("id", 10L, "order_code", "SLVEXCH12345"));
        Map<String, Object> exRow = new HashMap<>();
        exRow.put("id", 9L);
        exRow.put("order_id", 10L);
        exRow.put("status", "SHIPPING");
        exRow.put("outbound_carrier", "GHN");
        exRow.put("outbound_tracking_code", "GHN88889999");
        exRow.put("outbound_delivery_status", "AWAITING_PICKUP");
        exRow.put("version", 2L);
        when(data.one(contains("outbound_tracking_code IS NOT NULL"), eq(10L), eq("GHN88889999"))).thenReturn(exRow);
        when(data.one("SELECT order_code,recipient_name,recipient_email,user_id FROM orders WHERE id=?", 10L))
                .thenReturn(Map.of("order_code", "SLVEXCH12345", "recipient_name", "Duc", "recipient_email", "duc@example.com", "user_id", 7L));
        when(pricing.encode(any())).thenReturn("{}");

        assertThatThrownBy(() -> service.processOutboundWebhook(10L, "GHN88889999",
                new ShippingWebhookDtos.Signal("GHN88889999", "DELIVERED", "GHN", null, null, null)))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("PICKED_UP");

        var picked = service.processOutboundWebhook(10L, "GHN88889999",
                new ShippingWebhookDtos.Signal("GHN88889999", "PICKED_UP", "GHN", null, null, "Lấy thành công"));
        assertThat(picked.orderStatus()).isEqualTo("SHIPPING");

        exRow.put("outbound_delivery_status", "IN_TRANSIT");
        assertThatThrownBy(() -> service.processOutboundWebhook(10L, "GHN88889999",
                new ShippingWebhookDtos.Signal("GHN88889999", "DELIVERED", "GHN", null, new BigDecimal("50000"), null)))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("COD");

        var delivered = service.processOutboundWebhook(10L, "GHN88889999",
                new ShippingWebhookDtos.Signal("GHN88889999", "DELIVERED", "GHN", null, null, "Khách đã nhận"));
        assertThat(delivered.orderStatus()).isEqualTo("COMPLETED");
        verify(data).update(contains("status='COMPLETED',outbound_delivery_status='DELIVERED'"), contains("GHN88889999"), eq(9L));
    }

    @Test
    void manualOutboundPickupAndDeliveredCompleteExchangeStepByStep() {
        stubLockedExchange(10L, "SHIPPING");
        Map<String, Object> lockedReq = data.one("SELECT * FROM exchange_requests WHERE id=? FOR UPDATE", 10L);
        lockedReq.put("outbound_carrier", "GHN");
        lockedReq.put("outbound_tracking_code", "GHN11223344");
        lockedReq.put("outbound_delivery_status", "AWAITING_PICKUP");

        assertThatThrownBy(() -> service.confirmOutboundDelivered(10L, 1L, new ExchangeDtos.OutboundManualAction("", 0L)))
                .isInstanceOf(CatalogException.class)
                .extracting(ex -> ((CatalogException) ex).getCode())
                .isEqualTo("INVALID_DELIVERY_STATE");

        stubView(10L, "SHIPPING", null);
        var picked = service.confirmOutboundPickup(10L, 1L, new ExchangeDtos.OutboundManualAction("", 0L));
        assertThat(picked.status()).isEqualTo("SHIPPING");
        verify(data).update(contains("outbound_delivery_status='IN_TRANSIT'"), contains("GHN11223344"), eq(1L), eq(10L));
        verify(data).update(contains("INSERT INTO exchange_events"), eq(10L), eq(1L), isNull(), eq("SHIPPING"), contains("GHN11223344"));

        lockedReq.put("outbound_delivery_status", "IN_TRANSIT");
        lockedReq.put("version", 1L);
        stubView(10L, "COMPLETED", null);
        var completed = service.confirmOutboundDelivered(10L, 1L, new ExchangeDtos.OutboundManualAction("", 1L));
        assertThat(completed.status()).isEqualTo("COMPLETED");
        verify(data).update(contains("status='COMPLETED',outbound_delivery_status='DELIVERED',received_at=UTC_TIMESTAMP(6)"),
                contains("GHN11223344"), eq(1L), eq(10L));
        verify(data).update(contains("INSERT INTO exchange_events"), eq(10L), eq(1L), isNull(), eq("COMPLETED"), contains("GHN11223344"));
        verify(data, never()).update(contains("UPDATE product_variants"), any(), any(), any());
    }

    @Test
    void exchangeLimitAllowsSecondTurnAndBlocksThirdTurn() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        when(data.one("SELECT * FROM order_items WHERE id=?", 20L))
                .thenReturn(Map.of("id", 20L, "order_id", 10L, "variant_id", 101L, "quantity", 1));
        when(data.one("SELECT * FROM orders WHERE id=?", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 10L, "user_id", 7L, "status", "COMPLETED", "updated_at", now)));
        when(data.one("SELECT * FROM orders WHERE id=? FOR UPDATE", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 10L, "user_id", 7L, "status", "COMPLETED", "updated_at", now)));
        when(data.one("SELECT * FROM order_items WHERE id=? FOR UPDATE", 20L))
                .thenReturn(Map.of("id", 20L, "quantity", 1, "variant_id", 101L));
        when(data.one(contains("WHERE user_id=? AND request_key=?"), eq(7L), anyString())).thenReturn(null);
        when(data.one("SELECT status FROM payments WHERE order_id=?", 10L)).thenReturn(Map.of("status", "PAID"));
        when(data.one("SELECT status FROM payments WHERE order_id=? FOR UPDATE", 10L)).thenReturn(Map.of("status", "PAID"));

        Map<String, Object> secondExchangeRow = new HashMap<>();
        secondExchangeRow.put("id", 51L);
        secondExchangeRow.put("order_item_id", 20L);
        secondExchangeRow.put("status", "COMPLETED");
        secondExchangeRow.put("received_at", now);
        secondExchangeRow.put("replacement_variant_id", 202L);
        secondExchangeRow.put("quantity", 1);
        when(data.one("SELECT * FROM exchange_requests WHERE id=?", 51L)).thenReturn(secondExchangeRow);
        when(data.one("SELECT * FROM exchange_requests WHERE id=? FOR UPDATE", 51L)).thenReturn(secondExchangeRow);

        Map<String, Object> firstParent = new HashMap<>();
        firstParent.put("source_exchange_id", null);
        when(data.one("SELECT source_exchange_id FROM exchange_requests WHERE id=?", 50L)).thenReturn(firstParent);
        when(data.one("SELECT source_exchange_id FROM exchange_requests WHERE id=?", 51L))
                .thenReturn(Map.of("source_exchange_id", 50L));

        var opts = service.options(20L, 7L, 51L);
        assertThat(opts.eligible()).isFalse();
        assertThat(opts.message()).contains("2 lần đổi");

        assertThatThrownBy(() -> service.create(7L, new ExchangeDtos.Create(
                UUID.randomUUID(), 20L, 203L, 1, "Đổi lần 3", 51L, List.of(EVIDENCE_KEY))))
                .isInstanceOf(CatalogException.class)
                .extracting(ex -> ((CatalogException) ex).getCode())
                .isEqualTo("EXCHANGE_LIMIT_REACHED");
    }
}
