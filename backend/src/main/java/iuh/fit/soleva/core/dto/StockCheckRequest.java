package iuh.fit.soleva.core.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockCheckRequest {

    @NotEmpty(message = "Danh sách mặt hàng kiểm tra không được để trống")
    @Valid
    private List<VariantQuantityItem> items;
}
