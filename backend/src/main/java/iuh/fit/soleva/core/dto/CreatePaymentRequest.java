package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreatePaymentRequest {

    @NotNull(message = "orderId không được để trống")
    private Long orderId;

    private String orderCode;

    @NotNull(message = "Số tiền thanh toán không được để trống")
    @DecimalMin(value = "0.01", message = "Số tiền thanh toán phải lớn hơn 0")
    private BigDecimal amount;

    /** Đơn vị tiền tệ, mặc định VND */
    @Builder.Default
    private String currency = "VND";

    @NotNull(message = "Phương thức thanh toán không được để trống")
    private PaymentMethod method;

    private String reference;

    private LocalDateTime dueAt;

    private String note;

    // Helper alias
    public PaymentMethod getPaymentMethod() {
        return method;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.method = paymentMethod;
    }
}
