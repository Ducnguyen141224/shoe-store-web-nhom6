package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.ExchangeDtos;
import iuh.fit.soleva.core.repository.ExchangeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExchangeServiceTest {
    @Mock ExchangeRepository data;
    @Mock CheckoutPricingService pricing;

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
        service = new ExchangeService(data, pricing, tx);
        lenient().when(data.one(contains("FROM order_status_history"), anyLong())).thenReturn(null);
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
        when(data.view(id)).thenReturn(row);
        when(data.query(startsWith("SELECT e.status"), eq(id))).thenReturn(List.of());
    }

    private void stubLockedExchange(long id, String status) {
        when(data.one("SELECT order_id FROM exchange_requests WHERE id=?", id)).thenReturn(Map.of("order_id", 10L));
        when(data.one("SELECT * FROM orders WHERE id=? FOR UPDATE", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 10L, "status", "COMPLETED", "updated_at", LocalDateTime.now(ZoneOffset.UTC))));
        lenient().when(data.one("SELECT * FROM orders WHERE id=?", 10L))
                .thenReturn(new HashMap<>(Map.of("id", 10L, "status", "COMPLETED", "updated_at", LocalDateTime.now(ZoneOffset.UTC))));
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

        assertThatThrownBy(() -> service.create(7L, new ExchangeDtos.Create(UUID.randomUUID(), 20L, 202L, 1, "Chật")))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("14 ngày");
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
    void shippingApprovedExchangeWaitsForCustomerReceipt() {
        stubLockedExchange(7L, "APPROVED");
        when(data.one("SELECT * FROM order_items WHERE id=?", 20L)).thenReturn(Map.of("id", 20L, "variant_id", 101L));
        when(data.one("SELECT product_id FROM product_variants WHERE id=?", 101L)).thenReturn(Map.of("product_id", 99L));
        when(data.one(eq("SELECT id FROM product_variants WHERE id=? FOR UPDATE"), anyLong())).thenReturn(Map.of("id", 101L));
        when(data.variant(202L)).thenReturn(Map.of("id", 202L, "product_id", 99L, "stock_quantity", 5));
        when(data.reserved(202L, 7L, true)).thenReturn(0);
        when(data.update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), anyInt(), anyLong(), anyInt())).thenReturn(1);
        stubView(7L, "SHIPPING", null);

        var view = service.process(7L, 1L, new ExchangeDtos.Decision("SHIPPING", "", true, true, 0L, "GHN", "TEST-EXCHANGE-7"));

        assertThat(view.status()).isEqualTo("SHIPPING");
        verify(data).update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), eq(-1), eq(202L), eq(-1));
        verify(data).update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), eq(1), eq(101L), eq(1));
        verify(data).update(contains("INSERT IGNORE INTO email_outbox"), any(), eq(7L), eq("EXCHANGE_UPDATED"), eq("duc@example.com"), any());
    }
}
