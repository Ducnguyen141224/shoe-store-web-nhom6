package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.Min;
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

    @NotNull
    @jakarta.validation.constraints.PositiveOrZero
    private Long expectedVersion;

    @NotNull(message = "Số lượng tồn mới không được để trống")
    @Min(value = 0, message = "Số lượng tồn mới không được âm")
    private Integer newQuantity;

    private String reason;

    private String operationKey;

    /** actorId = userId của admin thực hiện điều chỉnh */
    private Long actorId;
}
