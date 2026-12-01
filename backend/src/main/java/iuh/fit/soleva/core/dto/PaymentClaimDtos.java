package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;

public final class PaymentClaimDtos {
    private PaymentClaimDtos() {}

    public record Submit(
            @Size(max = 140, message = "Mã giao dịch tối đa 140 ký tự.") String reference,
            @NotBlank(message = "Vui lòng nhập nội dung hoặc thời điểm đã chuyển khoản.")
            @Size(min = 4, max = 500, message = "Nội dung khiếu nại từ 4 đến 500 ký tự.") String note) {}

    public record Reject(
            @NotBlank(message = "Vui lòng nhập lý do từ chối khiếu nại.")
            @Size(min = 3, max = 500, message = "Lý do từ chối từ 3 đến 500 ký tự.") String note,
            @NotNull @PositiveOrZero Long version) {}

    public record SwitchCod(@NotNull @PositiveOrZero Long version) {}
}
