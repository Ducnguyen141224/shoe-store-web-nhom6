package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfirmPaymentRequest {

    /** Mã tham chiếu giao dịch đối soát (mã chuyển khoản ngân hàng hoặc biên lai COD) */
    @NotBlank(message = "Mã tham chiếu giao dịch không được để trống")
    private String reference;

    /** FK → users.id của Admin/Shipper đã xác nhận */
    private Long confirmedBy;

    private String note;

    // Helper alias
    public String getTransactionReference() {
        return reference;
    }

    public void setTransactionReference(String transactionReference) {
        this.reference = transactionReference;
    }
}
