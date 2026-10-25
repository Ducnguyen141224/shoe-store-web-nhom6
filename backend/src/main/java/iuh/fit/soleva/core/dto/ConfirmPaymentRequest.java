package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfirmPaymentRequest {
    @jakarta.validation.constraints.NotNull
    @jakarta.validation.constraints.DecimalMin("1")
    @jakarta.validation.constraints.Digits(integer=19,fraction=0)
    private java.math.BigDecimal amount;
    @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.PositiveOrZero
    private Long version;
    @NotBlank private String expectedReference;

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
