package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.Product.LifecycleStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ProductStatusRequest(
        @NotNull LifecycleStatus lifecycleStatus,
        @NotNull @PositiveOrZero Long version
) {
}
