package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateRefundRequest {

    @NotNull(message = "paymentId không được để trống")
    private Long paymentId;

    private Long orderId;

    @NotBlank(message = "operationKey không được để trống")
    private String operationKey;

    @NotNull(message = "Số tiền hoàn không được để trống")
    @DecimalMin(value = "1", message = "Số tiền hoàn phải lớn hơn 0")
    @jakarta.validation.constraints.Digits(integer=19,fraction=0)
    private BigDecimal amount;

    @jakarta.validation.constraints.Size(max=500)
    private String reason;

    private String reference;

    private Long confirmedBy;
}
