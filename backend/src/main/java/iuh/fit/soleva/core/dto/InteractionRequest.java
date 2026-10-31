package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record InteractionRequest(@NotNull UUID id, @NotNull EventType type,
                                 @NotNull @Positive Long productId) {
    public enum EventType { PRODUCT_VIEW, CART_ADD, AI_RECOMMENDATION_CLICK }
}
