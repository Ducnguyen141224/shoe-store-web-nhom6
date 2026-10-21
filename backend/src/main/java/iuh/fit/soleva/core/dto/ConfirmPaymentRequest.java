package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfirmPaymentRequest {

    @NotBlank(message = "Mã đối soát / tham chiếu giao dịch không được để trống")
    private String transactionReference;

    private String note;

    private String confirmedBy;
}
