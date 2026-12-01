package iuh.fit.soleva.infrastructure.mapper;

import iuh.fit.soleva.core.dto.OrderDetailResponse;
import iuh.fit.soleva.core.dto.OrderItemResponse;
import iuh.fit.soleva.core.entity.Order;
import iuh.fit.soleva.core.entity.OrderItem;
import org.springframework.stereotype.Component;

import java.time.ZoneOffset;
import java.util.List;

@Component
public class OrderMapper {

    public OrderDetailResponse toDetailResponse(
            Order order,
            List<OrderItem> items
    ) {
        List<OrderItemResponse> itemResponses = items.stream()
                .map(this::toItemResponse)
                .toList();

        return new OrderDetailResponse(
                order.getId().toString(),
                order.getOrderCode(),
                order.getStatus(),
                order.getPaymentMethod(),
                order.getRecipientName(),
                order.getRecipientEmail(),
                order.getRecipientPhone(),
                order.getShippingAddress(),
                order.getCustomerNote(),
                order.getCouponCodeSnapshot(),
                order.getCurrency(),
                order.getSubtotal().toPlainString(),
                order.getDiscountAmount().toPlainString(),
                order.getShippingFee().toPlainString(),
                order.getTotalAmount().toPlainString(),
                order.getOrderedAt().toInstant(ZoneOffset.UTC),
                order.getUpdatedAt().toInstant(ZoneOffset.UTC),
                order.getVersion(),
                itemResponses,
                order.getShippingCarrier(),
                order.getTrackingCode()
        );
    }

    private OrderItemResponse toItemResponse(OrderItem item) {
        return new OrderItemResponse(
                item.getId().toString(),
                item.getVariantId().toString(),
                item.getProductNameSnapshot(),
                item.getSkuSnapshot(),
                item.getColorNameSnapshot(),
                item.getSizeLabelSnapshot(),
                item.getImageStorageKeySnapshot(),
                item.getImageMediaKindSnapshot(),
                item.getImageSpriteIndexSnapshot(),
                item.getQuantity(),
                item.getUnitPrice().toPlainString(),
                item.getLineTotal().toPlainString()
        );
    }
}