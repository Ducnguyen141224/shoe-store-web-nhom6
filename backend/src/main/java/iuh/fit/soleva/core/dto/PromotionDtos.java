package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

public final class PromotionDtos {
    private PromotionDtos() {}
    public record Request(
            @NotBlank @Size(max = 160) String name,
            @NotNull @Pattern(regexp = "PERCENT|FIXED") String discountType,
            @NotNull @DecimalMin("1") @DecimalMax("999999999999") @Digits(integer = 12, fraction = 0) BigDecimal discountValue,
            @NotNull Instant startsAt, @NotNull Instant endsAt, boolean active,
            @NotEmpty @Size(max = 500) Set<@NotNull @Positive Long> productIds,
            @NotNull @PositiveOrZero Long expectedVersion) {}
    public record Response(Long id, String name, String discountType, BigDecimal discountValue,
                           Instant startsAt, Instant endsAt, boolean active, long version,
                           Set<Long> productIds, String status) {}
}
