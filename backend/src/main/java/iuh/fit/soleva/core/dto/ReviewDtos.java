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
    public record AdminReviewView(Long id,Long productId,String productName,Long customerId,int rating,String content,String status,Instant createdAt) {}
    public record ReviewStatusInput(@NotBlank @Pattern(regexp="APPROVED|PENDING|REJECTED") String status,
                                    @NotBlank @Pattern(regexp="APPROVED|PENDING|REJECTED") String expectedStatus) {}
}
