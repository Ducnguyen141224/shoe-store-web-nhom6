package iuh.fit.soleva.core.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockDeductRequest {

    @NotNull(message = "orderId không được để trống")
    private Long orderId;

    private String orderCode;

    @NotBlank(message = "operationKey không được để trống")
    private String operationKey;

    /** actorId = userId của người thực hiện; null nếu do hệ thống */
    private Long actorId;

    @NotEmpty(message = "Danh sách sản phẩm cần trừ kho không được rỗng")
    @Valid
    private List<VariantQuantityItem> items;
}
