package iuh.fit.soleva.core.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VariantStockResponse {

    private Long id;
    private Long productId;
    private String sku;
    private String colorName;
    private String colorHex;
    private Integer size;
    private Integer stockQuantity;
    private Long version;
    private LocalDateTime updatedAt;
}
