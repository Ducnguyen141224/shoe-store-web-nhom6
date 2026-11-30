package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.OrderStatus;
import jakarta.validation.constraints.*;

public final class OrderMutationRequest {
    private OrderMutationRequest() {}
    public record Quantity(@NotNull @Positive Integer quantity,
                           @NotNull @PositiveOrZero Long version) {}
    public record Transition(@NotNull OrderStatus status, @Size(max=1000) String reason,
                             @NotNull @PositiveOrZero Long version) {}
    public record Cancel(@NotBlank @Size(max=1000) String reason,
                         @NotNull @PositiveOrZero Long version,
                         Boolean returnedStockReceived) {}
    public record Reorder(@NotBlank String previewToken, @PositiveOrZero long cartVersion) {}
}
