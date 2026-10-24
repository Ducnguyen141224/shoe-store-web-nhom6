package iuh.fit.soleva.core.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class OrderItemResponse {

    private final String id;

    private final String variantId;

    private final String productName;

    private final String sku;

    private final String colorName;

    private final String sizeLabel;

    private final String imageStorageKey;

    private final String imageMediaKind;

    private final Byte imageSpriteIndex;

    private final Integer quantity;

    private final String unitPrice;

    private final String lineTotal;
}