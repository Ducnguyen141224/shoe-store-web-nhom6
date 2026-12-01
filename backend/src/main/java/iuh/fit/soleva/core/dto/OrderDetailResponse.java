package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.OrderStatus;
import iuh.fit.soleva.core.entity.PaymentMethod;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.Instant;
import java.util.List;

@Getter
@AllArgsConstructor
public class OrderDetailResponse {

    private final String id;

    private final String orderCode;

    private final OrderStatus status;

    private final PaymentMethod paymentMethod;

    private final String recipientName;

    private final String recipientEmail;

    private final String recipientPhone;

    private final String shippingAddress;

    private final String customerNote;

    private final String couponCode;

    private final String currency;

    private final String subtotal;

    private final String discountAmount;

    private final String shippingFee;

    private final String totalAmount;

    private final Instant orderedAt;

    private final Instant updatedAt;

    private final Long version;

    private final List<OrderItemResponse> items;

    private final String shippingCarrier;

    private final String trackingCode;

    public OrderDetailResponse(String id, String orderCode, OrderStatus status, PaymentMethod paymentMethod,
                               String recipientName, String recipientEmail, String recipientPhone,
                               String shippingAddress, String customerNote, String couponCode, String currency,
                               String subtotal, String discountAmount, String shippingFee, String totalAmount,
                               Instant orderedAt, Instant updatedAt, Long version, List<OrderItemResponse> items) {
        this(id, orderCode, status, paymentMethod, recipientName, recipientEmail, recipientPhone,
                shippingAddress, customerNote, couponCode, currency, subtotal, discountAmount,
                shippingFee, totalAmount, orderedAt, updatedAt, version, items, null, null);
    }
}