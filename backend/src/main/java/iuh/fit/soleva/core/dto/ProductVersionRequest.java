package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ProductVersionRequest(@NotNull @PositiveOrZero Long version) {
}
