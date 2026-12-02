package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.OrderStatus;
import jakarta.validation.constraints.*;

public final class OrderMutationRequest {
    private OrderMutationRequest() {}
    public record Quantity(@NotNull @Positive Integer quantity,
                           @NotNull @PositiveOrZero Long version) {}
    public record Transition(@NotNull OrderStatus status, @Size(max=1000) String reason,
                             @NotNull @PositiveOrZero Long version,
                             @Size(max=80) String shippingCarrier,
                             @Size(max=80) String trackingCode) {
        public Transition(OrderStatus status, String reason, Long version) {
            this(status, reason, version, null, null);
        }
    }
    public record Tracking(@Size(max=80) String shippingCarrier,
                           @Size(max=80) String trackingCode,
                           @NotNull @PositiveOrZero Long version) {}
    public record CreateShipment(@NotBlank @Size(max=80) String shippingCarrier,
                                 @Size(max=80) String trackingCode,
                                 @NotNull @PositiveOrZero Long version) {}
    public record ShippingInfo(@NotBlank @Size(min=2, max=160) String recipientName,
                               @NotBlank @Pattern(regexp="^(0|\\+84)[0-9]{9}$") String recipientPhone,
                               @NotBlank @Size(min=6, max=500) String shippingAddress,
                               @Size(max=1000) String customerNote,
                               @NotNull @PositiveOrZero Long version) {}
    public record Cancel(@NotBlank @Size(max=1000) String reason,
                         @NotNull @PositiveOrZero Long version,
                         Boolean returnedStockReceived) {}
    public record Reorder(@NotBlank String previewToken, @PositiveOrZero long cartVersion) {}
}
