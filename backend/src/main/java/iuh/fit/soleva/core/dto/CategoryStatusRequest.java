package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.NotNull;

public record CategoryStatusRequest(@NotNull Boolean active) {
}
