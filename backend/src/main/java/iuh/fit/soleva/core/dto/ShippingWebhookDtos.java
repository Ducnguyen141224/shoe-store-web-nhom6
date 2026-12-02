package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public final class ShippingWebhookDtos {
    private ShippingWebhookDtos() {}

    public record Signal(
            @NotBlank @Size(max = 80) String trackingCode,
            @NotBlank @Size(max = 40) String event,
            @Size(max = 80) String carrier,
            @Size(max = 140) String eventKey,
            BigDecimal codCollectedAmount,
            @Size(max = 1000) String note
    ) {}

    public record Result(
            boolean success,
            boolean idempotent,
            String event,
            String orderCode,
            String trackingCode,
            String orderStatus,
            String paymentStatus,
            String message
    ) {}
}
