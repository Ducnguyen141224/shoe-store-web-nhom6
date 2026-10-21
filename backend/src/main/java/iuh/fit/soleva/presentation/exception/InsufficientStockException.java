package iuh.fit.soleva.presentation.exception;

import lombok.Getter;

@Getter
public class InsufficientStockException extends RuntimeException {

    private final Long variantId;
    private final String sku;
    private final Integer requestedQuantity;
    private final Integer availableStock;

    public InsufficientStockException(Long variantId, String sku, Integer requestedQuantity, Integer availableStock) {
        super(String.format("Biến thể [%s] (ID: %d) không đủ tồn kho. Yêu cầu: %d, Hiện có: %d",
                sku, variantId, requestedQuantity, availableStock));
        this.variantId = variantId;
        this.sku = sku;
        this.requestedQuantity = requestedQuantity;
        this.availableStock = availableStock;
    }
}
