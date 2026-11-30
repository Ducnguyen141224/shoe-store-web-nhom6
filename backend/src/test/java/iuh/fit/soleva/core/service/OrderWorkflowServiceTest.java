package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.entity.*;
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
        when(data.one("SELECT status,method,amount,reference,due_at FROM payments WHERE order_id=?", 65L))
                .thenReturn(new HashMap<>(Map.of("status", "CANCELLED", "method", "COD", "amount", new BigDecimal("698500"), "reference", "SLVTEST12345R0")));

        OrderWorkflowService.OrderView result = service.cancel(65L, 1L, true, "Khách từ chối nhận COD", 1L, true);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getStockRestoredAt()).isNotNull();
        verify(data).update("UPDATE payments SET status='CANCELLED',version=version+1 WHERE id=?", 500L);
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
        when(data.one("SELECT status,method,amount,reference,due_at FROM payments WHERE order_id=?", 66L))
                .thenReturn(new HashMap<>(Map.of("status", "REFUND_PENDING", "method", "BANK_QR", "amount", new BigDecimal("698500"), "reference", "SLVTEST12345R0")));

        service.cancel(66L, 1L, true, "Khách không nghe máy khi giao", 1L, true);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getStockRestoredAt()).isNotNull();
        verify(data).update("INSERT INTO refunds(payment_id,operation_key,amount,reason) VALUES(?,?,?,?)",
                501L, "cancel-66", new BigDecimal("698500"), "Khách không nghe máy khi giao");
        verify(data).update("UPDATE payments SET status='REFUND_PENDING',version=version+1 WHERE id=?", 501L);
    }
}
