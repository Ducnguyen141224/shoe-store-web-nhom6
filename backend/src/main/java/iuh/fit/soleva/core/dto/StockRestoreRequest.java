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
public class StockRestoreRequest {

    @NotNull(message = "orderId không được để trống")
    private Long orderId;

    @NotBlank(message = "orderCode không được để trống")
    private String orderCode;

    @NotBlank(message = "operationKey không được để trống")
    private String operationKey;

    private String reason;

    @NotEmpty(message = "Danh sách sản phẩm cần hoàn kho không được rỗng")
    @Valid
    private List<VariantQuantityItem> items;
}
