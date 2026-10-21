package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockAdjustmentRequest {

    @NotNull(message = "variantId không được để trống")
    private Long variantId;

    @NotNull(message = "Số lượng tồn kho mới không được để trống")
    @Min(value = 0, message = "Số lượng tồn kho không được âm")
    private Integer newQuantity;

    @NotBlank(message = "Lý do điều chỉnh không được để trống")
    private String reason;

    private String operationKey;
}
