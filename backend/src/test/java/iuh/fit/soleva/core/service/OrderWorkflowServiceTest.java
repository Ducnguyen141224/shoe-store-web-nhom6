package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.model.*;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import iuh.fit.soleva.core.repository.OrderItemRepository;
import iuh.fit.soleva.core.repository.OrderRepository;
import iuh.fit.soleva.infrastructure.mapper.OrderMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderWorkflowServiceTest {
    @Mock OrderRepository orders;
    @Mock OrderItemRepository items;
    @Mock CheckoutDataRepository data;
    @Mock CheckoutPricingService pricing;
    @Mock OrderMapper mapper;

    TransactionTemplate tx;
    OrderWorkflowService service;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(mock(TransactionStatus.class));
            }
        };
        service = new OrderWorkflowService(orders, items, data, pricing, mapper, tx, new ObjectMapper());
    }

    private Order sampleOrder(long id, OrderStatus status, PaymentMethod method) {
        Order order = new Order();
        order.setId(id);
        order.setOrderCode("SLVTEST12345");
        order.setUserId(10L);
        order.setRecipientName("Nguyen Van Duc");
        order.setRecipientEmail("duc@example.com");
        order.setPaymentMethod(method);
        order.setStatus(status);
        order.setTotalAmount(new BigDecimal("698500"));
        order.setVersion(1L);
        return order;
    }

    private OrderItem sampleItem(long variantId, int qty) {
        OrderItem item = new OrderItem();
        item.setVariantId(variantId);
        item.setQuantity(qty);
        return item;
    }

    private void stubOrderTx(Order order, Map<String, Object> lockedPayment) {
        when(data.one("SELECT user_id FROM orders WHERE id=?", order.getId())).thenReturn(Map.of("user_id", order.getUserId()));
        lenient().when(data.one(eq("SELECT id FROM users WHERE id=? FOR UPDATE"), anyLong())).thenReturn(Map.of("id", 1L));
        lenient().when(data.one(eq("SELECT id FROM product_variants WHERE id=? FOR UPDATE"), anyLong())).thenReturn(Map.of("id", 1L));
        lenient().when(data.one(eq("SELECT full_name FROM users WHERE id=?"), anyLong())).thenReturn(Map.of("full_name", "Admin Test"));
        when(orders.findLockedById(order.getId())).thenReturn(Optional.of(order));
        when(data.one("SELECT * FROM payments WHERE order_id=? FOR UPDATE", order.getId())).thenReturn(lockedPayment);
        lenient().when(data.one(contains("FROM after_sales_requests WHERE order_id=?"), anyLong())).thenReturn(null);
        lenient().when(data.one(contains("SELECT refund_bank_name, refund_account_number, refund_account_holder FROM users WHERE id=?"), anyLong())).thenReturn(null);
        lenient().when(data.one(contains("FROM refunds r JOIN payments p"), anyLong())).thenReturn(null);
        lenient().when(pricing.encode(any())).thenReturn("{}");
    }

    @Test
    void adminCannotCancelShippingWithoutReturnedStockConfirmation() {
        Order order = sampleOrder(65L, OrderStatus.SHIPPING, PaymentMethod.COD);
        Map<String, Object> payment = new HashMap<>(Map.of("id", 500L, "status", "UNPAID", "amount", new BigDecimal("698500")));
        stubOrderTx(order, payment);

        assertThatThrownBy(() -> service.cancel(65L, 1L, true, "Khách không nhận hàng", 1L, false))
                .isInstanceOf(OrderConflictException.class)
                .hasMessageContaining("nhận lại hàng hoàn về kho");
    }

    @Test
    void customerCannotCancelShippingOrder() {
        Order order = sampleOrder(65L, OrderStatus.SHIPPING, PaymentMethod.COD);
        Map<String, Object> payment = new HashMap<>(Map.of("id", 500L, "status", "UNPAID", "amount", new BigDecimal("698500")));
        stubOrderTx(order, payment);

        assertThatThrownBy(() -> service.cancel(65L, 10L, false, "Đổi ý", 1L, true))
                .isInstanceOf(OrderConflictException.class)
                .hasMessageContaining("không còn được phép hủy");
    }

    @Test
    void adminDeliveryFailureOnCodShippingCancelsOrderRestoresStockAndCancelsPayment() {
        Order order = sampleOrder(65L, OrderStatus.SHIPPING, PaymentMethod.COD);
        Map<String, Object> payment = new HashMap<>(Map.of("id", 500L, "status", "UNPAID", "amount", new BigDecimal("698500")));
        stubOrderTx(order, payment);
        when(items.findAllByOrder_IdOrderByIdAsc(65L)).thenReturn(List.of(sampleItem(33L, 2)));
        when(data.update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), anyInt(), eq(33L), anyInt())).thenReturn(1);
        when(data.one("SELECT status,method,amount,reference,due_at,cancel_after_at,claim_status,claim_reference,claim_note,claim_staff_note,claimed_at FROM payments WHERE order_id=?", 65L))
                .thenReturn(new HashMap<>(Map.of("status", "CANCELLED", "method", "COD", "amount", new BigDecimal("698500"), "reference", "SLVTEST12345R0")));

        OrderWorkflowService.OrderView result = service.cancel(65L, 1L, true, "Khách từ chối nhận COD", 1L, true);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getStockRestoredAt()).isNotNull();
        verify(data).update("UPDATE payments SET status='CANCELLED', claim_status=CASE WHEN claim_status='REPORTED' THEN 'RESOLVED' ELSE claim_status END, version=version+1 WHERE id=?", 500L);
        verify(data, never()).update(contains("INSERT INTO refunds"), any(), any(), any(), any());
        assertThat(result.allowedActions()).doesNotContain("CANCEL");
    }

    @Test
    void adminDeliveryFailureOnPaidBankQrShippingCreatesRefundAndRestoresStock() {
        Order order = sampleOrder(66L, OrderStatus.SHIPPING, PaymentMethod.BANK_QR);
        Map<String, Object> payment = new HashMap<>(Map.of("id", 501L, "status", "PAID", "amount", new BigDecimal("698500")));
        stubOrderTx(order, payment);
        when(items.findAllByOrder_IdOrderByIdAsc(66L)).thenReturn(List.of(sampleItem(34L, 1)));
        when(data.update(contains("UPDATE product_variants SET stock_quantity=stock_quantity+?"), anyInt(), eq(34L), anyInt())).thenReturn(1);
        when(data.one("SELECT status,method,amount,reference,due_at,cancel_after_at,claim_status,claim_reference,claim_note,claim_staff_note,claimed_at FROM payments WHERE order_id=?", 66L))
                .thenReturn(new HashMap<>(Map.of("status", "REFUND_PENDING", "method", "BANK_QR", "amount", new BigDecimal("698500"), "reference", "SLVTEST12345R0")));

        service.cancel(66L, 1L, true, "Khách không nghe máy khi giao", 1L, true);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getStockRestoredAt()).isNotNull();
        verify(data).update("INSERT INTO refunds(payment_id,operation_key,amount,reason) VALUES(?,?,?,?)",
                501L, "cancel-66", new BigDecimal("698500"), "Khách không nghe máy khi giao");
        verify(data).update("UPDATE payments SET status='REFUND_PENDING',version=version+1 WHERE id=?", 501L);
    }

    @Test
    void customerSwitchesUnpaidQrToCodAndIsBlockedWhenClaimReported() {
        Order order = sampleOrder(67L, OrderStatus.PENDING_CONFIRMATION, PaymentMethod.BANK_QR);
        Map<String, Object> reportedPayment = new HashMap<>(Map.of("id", 502L, "status", "UNPAID", "payment_revision", 0, "claim_status", "REPORTED"));
        stubOrderTx(order, reportedPayment);

        assertThatThrownBy(() -> service.switchQrOrderToCod(67L, 10L, 1L))
                .isInstanceOf(OrderConflictException.class)
                .hasMessageContaining("chờ cửa hàng kiểm tra");

        reportedPayment.put("claim_status", "REJECTED");
        when(data.one("SELECT status,method,amount,reference,due_at,cancel_after_at,claim_status,claim_reference,claim_note,claim_staff_note,claimed_at FROM payments WHERE order_id=?", 67L))
                .thenReturn(new HashMap<>(Map.of("status", "UNPAID", "method", "COD", "amount", new BigDecimal("698500"), "reference", "SLVTEST12345R1")));

        service.switchQrOrderToCod(67L, 10L, 1L);

        assertThat(order.getPaymentMethod()).isEqualTo(PaymentMethod.COD);
        verify(data).update(contains("SET method='COD'"), eq(1), eq("SLVTEST12345R1"), eq(502L));
    }

    @Test
    void expireQrOrdersSkipsReportedClaimEvenPastCancelAfterAt() {
        Order reportedOrder = sampleOrder(68L, OrderStatus.PENDING_CONFIRMATION, PaymentMethod.BANK_QR);
        Map<String, Object> claimedPay = new HashMap<>();
        claimedPay.put("id", 503L);
        claimedPay.put("status", "UNPAID");
        claimedPay.put("claim_status", "REPORTED");
        claimedPay.put("cancel_after_at", java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(5));
        when(data.query(contains("COALESCE(p.claim_status, '') <> 'REPORTED'"))).thenReturn(List.of(Map.of("id", 68L)));
        stubOrderTx(reportedOrder, claimedPay);

        service.expireQrOrders();

        assertThat(reportedOrder.getStatus()).isEqualTo(OrderStatus.PENDING_CONFIRMATION);
        verify(data, never()).update(contains("SET status='CANCELLED'"), any());
    }

    @Test
    void customerCanUpdateShippingInfoOnlyWhilePendingConfirmation() {
        Order pending = sampleOrder(69L, OrderStatus.PENDING_CONFIRMATION, PaymentMethod.COD);
        when(data.one("SELECT user_id FROM orders WHERE id=?", 69L)).thenReturn(Map.of("user_id", 10L));
        when(data.one(eq("SELECT id FROM users WHERE id=? FOR UPDATE"), anyLong())).thenReturn(Map.of("id", 10L));
        when(data.one(eq("SELECT full_name FROM users WHERE id=?"), anyLong())).thenReturn(Map.of("full_name", "Nguyen Van Duc"));
        when(orders.findLockedById(69L)).thenReturn(Optional.of(pending));
        when(pricing.encode(any())).thenReturn("{}");
        when(data.one(contains("FROM payments WHERE order_id=?"), eq(69L)))
                .thenReturn(new HashMap<>(Map.of("status", "UNPAID", "method", "COD", "amount", new BigDecimal("698500"), "reference", "SLVTEST12345R0")));

        service.updateCustomerShippingInfo(69L, 10L, new iuh.fit.soleva.core.dto.OrderMutationRequest.ShippingInfo(
                "Tran Minh", "0912345678", "45 Le Loi, Quan 1, TP HCM", "Giao gio hanh chinh", 1L));

        assertThat(pending.getRecipientName()).isEqualTo("Tran Minh");
        assertThat(pending.getRecipientPhone()).isEqualTo("0912345678");
        assertThat(pending.getShippingAddress()).isEqualTo("45 Le Loi, Quan 1, TP HCM");

        pending.setStatus(OrderStatus.SHIPPING);
        assertThatThrownBy(() -> service.updateCustomerShippingInfo(69L, 10L, new iuh.fit.soleva.core.dto.OrderMutationRequest.ShippingInfo(
                "Tran Minh", "0912345678", "45 Le Loi, Quan 1, TP HCM", "", 1L)))
                .isInstanceOf(OrderConflictException.class)
                .hasMessageContaining("chờ xác nhận");
    }

    @Test
    void createBlocksFourthConcurrentUnpaidBankQrOrderForSameUser() {
        var cart = new CheckoutCart("cart-1");
        cart.version = 1L;
        var line = new CheckoutQuote.Line(10L, 1, "P1", "SKU1", "Shoe", "Black", "40", new BigDecimal("500000"), null, null, null);
        cart.quote = new CheckoutQuote("tok-1", "fp-1", 1L, java.time.Instant.now().plusSeconds(300), 10L,
                List.of(line), new BigDecimal("500000"), BigDecimal.ZERO, new BigDecimal("30000"),
                new BigDecimal("530000"), new BigDecimal("1500000"), new BigDecimal("30000"), null);
        when(pricing.encode(any())).thenReturn("{}");
        when(data.one("SELECT status FROM users WHERE id=? FOR UPDATE", 10L)).thenReturn(Map.of("status", "ACTIVE"));
        when(data.one(eq("SELECT * FROM order_requests WHERE user_id=? AND idempotency_key=?"), eq(10L), anyString())).thenReturn(null);
        when(data.one(eq("SELECT id FROM order_requests WHERE user_id=? AND idempotency_key=?"), eq(10L), anyString())).thenReturn(null);
        when(data.one(contains("p.method='BANK_QR' AND p.status='UNPAID'"), eq(10L))).thenReturn(Map.of("n", 3L));

        var req = new iuh.fit.soleva.core.dto.CheckoutRequest("tok-1", 1L, "Duc", "duc@example.com", "0983823558",
                "12 Nguyen Van Bao", "", PaymentMethod.BANK_QR);
        assertThatThrownBy(() -> service.create(10L, cart, req, "idem-qr-limit-01"))
                .isInstanceOf(OrderConflictException.class)
                .hasMessageContaining("quá nhiều đơn chuyển khoản QR");
    }

    @Test
    void createShipmentAutoGeneratesUniqueTrackingCodeAndKeepsOrderConfirmed() {
        Order order = sampleOrder(70L, OrderStatus.CONFIRMED, PaymentMethod.COD);
        Map<String, Object> payment = new HashMap<>(Map.of("id", 504L, "status", "UNPAID", "method", "COD", "amount", new BigDecimal("698500"), "reference", "SLVTEST12345R0"));
        stubOrderTx(order, payment);
        lenient().when(data.one(contains("tracking_code"), anyString())).thenReturn(null);
        when(data.one("SELECT status,method,amount,reference,due_at,cancel_after_at,claim_status,claim_reference,claim_note,claim_staff_note,claimed_at FROM payments WHERE order_id=?", 70L))
                .thenReturn(payment);

        OrderWorkflowService.OrderView view = service.createShipment(70L, "GHN", "", 1L, 1L);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getShippingCarrier()).isEqualTo("GHN");
        assertThat(order.getTrackingCode()).matches("^GHN\\d{8}$");
        assertThat(view.allowedActions()).contains("SHIPPING").doesNotContain("CREATE_SHIPMENT");
    }

    @Test
    void createShipmentRejectsDuplicateTrackingCodeAndNonConfirmedStatus() {
        Order confirmed = sampleOrder(71L, OrderStatus.CONFIRMED, PaymentMethod.COD);
        Map<String, Object> payment = new HashMap<>(Map.of("id", 505L, "status", "UNPAID", "amount", new BigDecimal("698500")));
        stubOrderTx(confirmed, payment);
        when(data.one("SELECT id FROM orders WHERE tracking_code IS NOT NULL AND UPPER(TRIM(tracking_code))=? AND id<>?", "GHN889900", 71L))
                .thenReturn(Map.of("id", 99L));

        assertThatThrownBy(() -> service.createShipment(71L, "GHN", "ghn889900", 1L, 1L))
                .isInstanceOf(OrderConflictException.class)
                .hasMessageContaining("Mã vận đơn đã được gắn");

        Order pending = sampleOrder(72L, OrderStatus.PENDING_CONFIRMATION, PaymentMethod.COD);
        stubOrderTx(pending, payment);
        assertThatThrownBy(() -> service.createShipment(72L, "GHN", "", 1L, 1L))
                .isInstanceOf(OrderConflictException.class)
                .hasMessageContaining("Đã xác nhận");
    }

    @Test
    void adminListFiltersByExactCustomerIdAndSupportsEmailPhoneSearch() {
        when(data.one(contains("AND user_id=?"), eq(42L), eq("%nam@example.com%"), eq("%nam@example.com%"),
                eq("%nam@example.com%"), eq("%nam@example.com%"), eq("%nam@example.com%")))
                .thenReturn(Map.of("n", 0L));
        when(data.query(contains("AND user_id=?"), eq(42L), eq("%nam@example.com%"), eq("%nam@example.com%"),
                eq("%nam@example.com%"), eq("%nam@example.com%"), eq("%nam@example.com%"), eq(10), eq(0L)))
                .thenReturn(List.of());

        OrderWorkflowService.OrderPage result = service.list(1L, true, "nam@example.com", "", "", "", 42L, 0, 10);

        assertThat(result.totalElements()).isZero();
        verify(data).one(
                argThat(sql -> sql.contains("AND user_id=?") && sql.contains("recipient_email LIKE ?")
                        && sql.contains("recipient_phone LIKE ?") && sql.contains("u.email LIKE ?")),
                eq(42L), eq("%nam@example.com%"), eq("%nam@example.com%"),
                eq("%nam@example.com%"), eq("%nam@example.com%"), eq("%nam@example.com%"));
    }

    @Test
    void adminListRejectsNonPositiveCustomerIdAndCustomerListIgnoresCustomerIdFilter() {
        assertThatThrownBy(() -> service.list(1L, true, "", "", "", "", 0L, 0, 10))
                .isInstanceOf(OrderConflictException.class)
                .hasMessageContaining("Mã khách hàng không hợp lệ");

        when(data.one("SELECT COUNT(*) n FROM orders WHERE 1=1 AND user_id=?", 10L)).thenReturn(Map.of("n", 0L));
        when(data.query("SELECT id FROM orders WHERE 1=1 AND user_id=? ORDER BY ordered_at DESC,id DESC LIMIT ? OFFSET ?", 10L, 10, 0L))
                .thenReturn(List.of());

        service.list(10L, false, "", "", "", "", 99L, 0, 10);

        verify(data).one("SELECT COUNT(*) n FROM orders WHERE 1=1 AND user_id=?", 10L);
    }
}
