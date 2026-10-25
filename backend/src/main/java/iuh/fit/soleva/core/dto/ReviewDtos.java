package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;

public final class ReviewDtos {
    private ReviewDtos() {}
    public record ReviewInput(@NotNull @Positive Long orderItemId,
                              @NotNull @Min(1) @Max(5) Integer rating,
                              @NotBlank @Size(max = 2000) String content) {}
    public record ReviewView(Long id, int rating, String content, Instant createdAt, boolean verifiedPurchase) {}
    public record ReviewSummary(long count, double averageRating) {}
}
