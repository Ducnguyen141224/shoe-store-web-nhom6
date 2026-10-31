package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;

public record AssistantOrderRequest(
        @NotNull java.util.UUID selectionId,
        @NotBlank @Size(min=2, max=160) String recipientName,
        @NotBlank @Email @Size(max=254) String recipientEmail,
        @NotBlank @Pattern(regexp="^(0|\\+84)[0-9]{9}$") String recipientPhone,
        @NotBlank @Size(min=6, max=500) String shippingAddress,
        @Size(max=1000) String customerNote,
        @Size(max=50) String couponCode) {
    public record Confirm(@AssertTrue(message="Cần xác nhận đặt đơn.") boolean confirmed) { }
}
