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
                .productId(variant.getProductId())
                .sku(variant.getSku())
                .colorName(variant.getColorName())
                .colorHex(variant.getColorHex())
                .size(variant.getSize())
                .stockQuantity(variant.getStockQuantity())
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
                .orderCode(movement.getOrderCode())
                .quantityDelta(movement.getQuantityDelta())
                .movementType(movement.getMovementType())
                .previousStock(movement.getPreviousStock())
                .newStock(movement.getNewStock())
                .operationKey(movement.getOperationKey())
                .reason(movement.getReason())
                .operatedBy(movement.getOperatedBy())
                .createdAt(movement.getCreatedAt())
                .build();
    }
}
