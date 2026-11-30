package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfirmPaymentRequest {
    /** Optional legacy field; if provided, must match the stored payment amount. */
    @jakarta.validation.constraints.DecimalMin("1")
    @jakarta.validation.constraints.Digits(integer=19,fraction=0)
    private java.math.BigDecimal amount;
    @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.PositiveOrZero
    private Long version;
    @NotBlank private String expectedReference;

    /** Optional external receipt. A missing receipt uses a stable internal confirmation key. */
    @jakarta.validation.constraints.Size(max = 140)
    private String reference;

    /** Admin thực hiện, được controller lấy từ phiên đăng nhập. */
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
