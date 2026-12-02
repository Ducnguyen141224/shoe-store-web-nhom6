package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.ShippingWebhookDtos.Result;
import iuh.fit.soleva.core.dto.ShippingWebhookDtos.Signal;
import iuh.fit.soleva.core.entity.Order;
import iuh.fit.soleva.core.entity.OrderStatus;
import iuh.fit.soleva.core.entity.PaymentMethod;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionStatus;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShippingWebhookServiceTest {
    @Mock OrderWorkflowService orders;
    @Mock CheckoutDataRepository data;
    @Mock ExchangeService exchanges;

    ShippingWebhookService service;

    @BeforeEach
    void setUp() {
        service = new ShippingWebhookService(orders, data, exchanges);
    }

    private Order sampleOrder(long id, OrderStatus status, PaymentMethod method, String carrier, String tracking) {
        Order order = new Order();
        order.setId(id);
        order.setOrderCode("SLVSHIP0001");
        order.setUserId(10L);
        order.setStatus(status);
        order.setPaymentMethod(method);
        order.setShippingCarrier(carrier);
        order.setTrackingCode(tracking);
        order.setTotalAmount(new BigDecimal("1065000"));
        order.setVersion(2L);
        return order;
    }

    private void stubOrderTx(Order order, Map<String, Object> payment) {
        when(data.one("SELECT id FROM orders WHERE tracking_code IS NOT NULL AND UPPER(TRIM(tracking_code))=?",
                order.getTrackingCode().toUpperCase()))
                .thenReturn(Map.of("id", order.getId()));
        lenient().when(orders.runOrderTransaction(eq(order.getId()), isNull(), any())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            java.util.function.Function<TransactionStatus, Result> fn = inv.getArgument(2);
            return fn.apply(mock(TransactionStatus.class));
        });
        when(orders.lockedOrder(order.getId())).thenReturn(order);
        when(orders.lockedPayment(order)).thenReturn(payment);
    }

    @Test
    void unknownTrackingCodeRejectsWithNotFound() {
        when(data.one("SELECT id FROM orders WHERE tracking_code IS NOT NULL AND UPPER(TRIM(tracking_code))=?", "GHN99999999"))
                .thenReturn(null);

        assertThatThrownBy(() -> service.process(new Signal("ghn99999999", "PICKED_UP", "GHN", null, null, null)))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("tạo vận đơn");
    }

    @Test
    void pickedUpTransitionsConfirmedOrderToShippingAndIsIdempotent() {
        Order order = sampleOrder(80L, OrderStatus.CONFIRMED, PaymentMethod.COD, "GHN", "GHN00008001");
        Map<String, Object> payment = new HashMap<>(Map.of("id", 900L, "status", "UNPAID", "amount", new BigDecimal("1065000"), "reference", "SLVSHIP0001R0"));
        stubOrderTx(order, payment);
        when(data.one("SELECT id FROM after_sales_requests WHERE order_id=? AND request_type='CANCEL' AND status='REQUESTED' FOR UPDATE", 80L))
                .thenReturn(null);

        Result first = service.process(new Signal("GHN00008001", "PICKED_UP", "GHN", null, null, "Lấy tại kho"));
        assertThat(first.orderStatus()).isEqualTo("SHIPPING");
        assertThat(first.idempotent()).isFalse();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPING);
        verify(orders).history(eq(order), eq(OrderStatus.CONFIRMED), eq(OrderStatus.SHIPPING), isNull(), eq("ĐVVC (GHN)"), contains("GHN00008001"));

        Result retry = service.process(new Signal("GHN00008001", "PICKED_UP", "GHN", null, null, null));
        assertThat(retry.idempotent()).isTrue();
    }

    @Test
    void deliveredRequiresPickedUpFirstAndExactCodAmountThenCompletesCodOrder() {
        Order confirmed = sampleOrder(81L, OrderStatus.CONFIRMED, PaymentMethod.COD, "GHN", "GHN00008101");
        Map<String, Object> payment = new HashMap<>(Map.of("id", 901L, "status", "UNPAID", "amount", new BigDecimal("1065000"), "reference", "SLVSHIP0001R0"));
        stubOrderTx(confirmed, payment);

        assertThatThrownBy(() -> service.process(new Signal("GHN00008101", "DELIVERED", "GHN", null, new BigDecimal("1065000"), null)))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("PICKED_UP");

        confirmed.setStatus(OrderStatus.SHIPPING);
        assertThatThrownBy(() -> service.process(new Signal("GHN00008101", "DELIVERED", "GHN", null, null, null)))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("codCollectedAmount");

        assertThatThrownBy(() -> service.process(new Signal("GHN00008101", "DELIVERED", "GHN", null, new BigDecimal("1000000"), null)))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("không khớp");

        when(data.one("SELECT payment_id, event_type, amount FROM payment_events WHERE source='SHIPPING_WEBHOOK' AND external_event_key=?", "ship-cod-81-GHN00008101"))
                .thenReturn(null);

        Result ok = service.process(new Signal("GHN00008101", "DELIVERED", "GHN", null, new BigDecimal("1065000"), "Khách nhận đủ"));
        assertThat(ok.orderStatus()).isEqualTo("COMPLETED");
        assertThat(ok.paymentStatus()).isEqualTo("PAID");
        assertThat(confirmed.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        verify(data).update("UPDATE payments SET status='PAID', confirmed_at=UTC_TIMESTAMP(6), confirmed_by=NULL, version=version+1 WHERE id=?", 901L);
    }

    @Test
    void deliveredOnPaidQrCompletesAndRejectsCodAmount() {
        Order qrOrder = sampleOrder(82L, OrderStatus.SHIPPING, PaymentMethod.BANK_QR, "GHTK", "GHTK00008201");
        Map<String, Object> payment = new HashMap<>(Map.of("id", 902L, "status", "PAID", "amount", new BigDecimal("1065000"), "reference", "SLVSHIP0001R0"));
        stubOrderTx(qrOrder, payment);

        assertThatThrownBy(() -> service.process(new Signal("GHTK00008201", "DELIVERED", "GHTK", null, new BigDecimal("1065000"), null)))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("không thu tiền COD");

        Result ok = service.process(new Signal("GHTK00008201", "DELIVERED", "GHTK", null, null, null));
        assertThat(ok.orderStatus()).isEqualTo("COMPLETED");
        assertThat(ok.paymentStatus()).isEqualTo("PAID");
        assertThat(qrOrder.getStatus()).isEqualTo(OrderStatus.COMPLETED);
    }

    @Test
    void returnedToShopRequiresNoteAndDelegatesCancellation() {
        Order shipping = sampleOrder(83L, OrderStatus.SHIPPING, PaymentMethod.BANK_QR, "GHN", "GHN00008301");
        Map<String, Object> payment = new HashMap<>(Map.of("id", 903L, "status", "PAID", "amount", new BigDecimal("1065000"), "reference", "SLVSHIP0001R0"));
        stubOrderTx(shipping, payment);

        assertThatThrownBy(() -> service.process(new Signal("GHN00008301", "RETURNED_TO_SHOP", "GHN", null, null, "  ")))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("lý do giao thất bại");

        var cancelledView = new OrderWorkflowService.OrderView(
                null, Map.of("status", "REFUND_PENDING"), List.of(), List.of());
        when(orders.cancelFromWebhook(eq(shipping), eq(payment), eq("ĐVVC (GHN)"), contains("Khách bom hàng")))
                .thenReturn(cancelledView);

        Result ok = service.process(new Signal("GHN00008301", "RETURNED_TO_SHOP", "GHN", null, null, "Khách bom hàng"));
        assertThat(ok.orderStatus()).isEqualTo("CANCELLED");
        assertThat(ok.paymentStatus()).isEqualTo("REFUND_PENDING");
    }

    @Test
    void outboundExchangeTrackingRoutesToExchangeService() {
        when(data.one("SELECT id FROM orders WHERE tracking_code IS NOT NULL AND UPPER(TRIM(tracking_code))=?", "GHN55556666"))
                .thenReturn(null);
        when(data.one("SELECT order_id FROM exchange_requests WHERE outbound_tracking_code IS NOT NULL AND UPPER(TRIM(outbound_tracking_code))=? LIMIT 1", "GHN55556666"))
                .thenReturn(Map.of("order_id", 44L));
        var expected = new Result(true, false, "DELIVERED", "SLV44", "GHN55556666", "COMPLETED", null, "OK");
        when(exchanges.processOutboundWebhook(eq(44L), eq("GHN55556666"), any())).thenReturn(expected);

        Result actual = service.process(new Signal("ghn55556666", "DELIVERED", "GHN", null, null, null));
        assertThat(actual.orderStatus()).isEqualTo("COMPLETED");
        verify(exchanges).processOutboundWebhook(eq(44L), eq("GHN55556666"), any());
    }

    @Test
    void returnTrackingSentToWebhookRejectsWithReturnWebhookDisabled() {
        when(data.one("SELECT id FROM orders WHERE tracking_code IS NOT NULL AND UPPER(TRIM(tracking_code))=?", "GHTK77778888"))
                .thenReturn(null);
        when(data.one("SELECT order_id FROM exchange_requests WHERE outbound_tracking_code IS NOT NULL AND UPPER(TRIM(outbound_tracking_code))=? LIMIT 1", "GHTK77778888"))
                .thenReturn(null);
        when(data.one("SELECT order_id FROM exchange_requests WHERE return_tracking_code IS NOT NULL AND UPPER(TRIM(return_tracking_code))=? LIMIT 1", "GHTK77778888"))
                .thenReturn(Map.of("order_id", 90L));

        assertThatThrownBy(() -> service.process(new Signal("GHTK77778888", "PICKED_UP", "GHTK", null, null, null)))
                .isInstanceOf(CatalogException.class)
                .extracting(ex -> ((CatalogException) ex).getCode())
                .isEqualTo("RETURN_WEBHOOK_DISABLED");

        when(data.one("SELECT order_id FROM exchange_requests WHERE return_tracking_code IS NOT NULL AND UPPER(TRIM(return_tracking_code))=? LIMIT 1", "GHTK77778888"))
                .thenReturn(null);
        when(data.one("SELECT order_id FROM after_sales_requests WHERE request_type='RETURN' AND return_tracking_code IS NOT NULL AND UPPER(TRIM(return_tracking_code))=? LIMIT 1", "GHTK77778888"))
                .thenReturn(Map.of("order_id", 91L));

        assertThatThrownBy(() -> service.process(new Signal("GHTK77778888", "DELIVERED", "GHTK", null, null, null)))
                .isInstanceOf(CatalogException.class)
                .extracting(ex -> ((CatalogException) ex).getCode())
                .isEqualTo("RETURN_WEBHOOK_DISABLED");
    }
}
