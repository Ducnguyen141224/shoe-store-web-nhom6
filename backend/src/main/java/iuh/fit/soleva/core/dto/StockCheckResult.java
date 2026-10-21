package iuh.fit.soleva.core.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockCheckResult {

    private boolean available;
    private List<VariantAvailabilityDetail> details;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class VariantAvailabilityDetail {
        private Long variantId;
        private String sku;
        private Integer requestedQuantity;
        private Integer availableStock;
        private boolean inStock;
    }
}
