package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.PaymentMethod;
import jakarta.validation.constraints.*;

public record CheckoutRequest(
        @NotBlank String quoteToken,
        @PositiveOrZero long cartVersion,
        @NotBlank @Size(max = 160) String recipientName,
        @NotBlank @Email @Size(max = 254) String recipientEmail,
        @NotBlank @Pattern(regexp = "^(0|\\+84)[0-9]{9}$") String recipientPhone,
        @NotBlank @Size(max = 500) String shippingAddress,
        @Size(max = 1000) String customerNote,
        @NotNull PaymentMethod paymentMethod) {}
