package iuh.fit.soleva.infrastructure.mapper;

import iuh.fit.soleva.core.dto.InventoryMovementResponse;
import iuh.fit.soleva.core.dto.VariantStockResponse;
import iuh.fit.soleva.core.entity.InventoryMovement;
import iuh.fit.soleva.core.entity.ProductVariant;
import org.springframework.stereotype.Component;

@Component
public class InventoryMapper {

    public VariantStockResponse toVariantStockResponse(ProductVariant variant) {
        if (variant == null) {
            return null;
        }
        return VariantStockResponse.builder()
                .id(variant.getId())
                .productId(variant.getProduct()==null?null:variant.getProduct().getId())
                .colorId(variant.getColor()==null?null:variant.getColor().getId())
                .sizeId(variant.getSize()==null?null:variant.getSize().getId())
                .sku(variant.getSku())
                .stockQuantity(variant.getStockQuantity())
                .active(variant.isActive())
                .version(variant.getVersion())
                .updatedAt(variant.getUpdatedAt())
                .build();
    }

    public InventoryMovementResponse toMovementResponse(InventoryMovement movement) {
        if (movement == null) {
            return null;
        }
        return InventoryMovementResponse.builder()
                .id(movement.getId())
                .variantId(movement.getVariantId())
                .orderId(movement.getOrderId())
                .deltaQuantity(movement.getDeltaQuantity())
                .reason(movement.getReason())
                .operationKey(movement.getOperationKey())
                .actorId(movement.getActorId())
                .occurredAt(movement.getOccurredAt())
                .build();
    }
}
