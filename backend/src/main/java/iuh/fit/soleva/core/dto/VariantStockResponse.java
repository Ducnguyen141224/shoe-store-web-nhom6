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
    private Long colorId;
    private Long sizeId;
    private String sku;
    private Integer stockQuantity;
    private boolean active;
    private Long version;
    private LocalDateTime updatedAt;
}
