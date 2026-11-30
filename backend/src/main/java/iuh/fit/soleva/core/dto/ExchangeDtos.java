package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class ExchangeDtos {
    private ExchangeDtos() {}
    public record Create(@NotNull UUID requestKey,@NotNull @Positive Long orderItemId,
                         @NotNull @Positive Long replacementVariantId,@Min(1) @Max(999) int quantity,
                         @NotBlank @Size(max=1000) String reason) {}
    public record Decision(@NotNull @Pattern(regexp="APPROVED|REJECTED|COMPLETED") String status,
                          @Size(max=1000) String note,boolean restockReturned,boolean receivedReturned,
                          @NotNull @PositiveOrZero Long version) {}
    public record QuickComplete(@Size(max=1000) String note,boolean restockReturned,boolean receivedReturned,
                                @NotNull @PositiveOrZero Long version) {}
    public record Cancel(@NotNull @PositiveOrZero Long version) {}
    public record Variant(String id,String color,String size,int stock) {}
    public record Options(boolean eligible,int remainingQuantity,String message,List<Variant> variants) {}
    public record Event(String status,String note,String actorName,LocalDateTime occurredAt) {}
    public record View(String id,String orderId,String orderItemId,String userId,String orderCode,
                       String customerName,String customerEmail,String productName,String originalColor,String originalSize,
                       String replacementColor,String replacementSize,int quantity,String reason,String status,String staffNote,
                       boolean restockReturned,long version,LocalDateTime createdAt,LocalDateTime updatedAt,
                       LocalDateTime reserveExpiresAt,List<Event> history) {}
}
