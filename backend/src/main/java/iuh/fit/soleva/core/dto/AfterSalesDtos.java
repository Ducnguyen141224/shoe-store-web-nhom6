package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

public final class AfterSalesDtos {
    private AfterSalesDtos() {}
    public record Create(@NotNull UUID requestKey,@NotNull @Pattern(regexp="CANCEL|RETURN") String type,
                         @NotNull @Positive Long orderId,@Positive Long orderItemId,
                         @Min(1) @Max(999) Integer quantity,@NotBlank @Size(max=1000) String reason) {}
    public record Decision(@NotNull @Pattern(regexp="APPROVED|REJECTED|COMPLETED") String status,
                           @Size(max=1000) String note,boolean receivedReturned,boolean restockReturned,
                           @NotNull @PositiveOrZero Long version) {}
    public record QuickComplete(@Size(max=1000) String note,boolean receivedReturned,boolean restockReturned,
                                @NotNull @PositiveOrZero Long version) {}
    public record Withdraw(@NotNull @PositiveOrZero Long version) {}
    public record Line(String id,String productName,String color,String size,int remainingQuantity) {}
    public record Options(boolean cancellationEligible,boolean cancellationRequiresApproval,String cancellationMessage,boolean returnEligible,
                          String returnMessage,List<Line> lines) {}
    public record Event(String status,String note,String actorName,LocalDateTime occurredAt) {}
    public record View(String id,String type,String orderId,String orderCode,String customerName,String customerEmail,
                       String orderItemId,String productName,String color,String size,Integer quantity,String reason,
                       String status,BigDecimal refundAmount,String refundId,String refundStatus,String staffNote,
                       boolean restockReturned,long version,LocalDateTime createdAt,List<Event> history) {}
    public record RefundView(String id,String orderId,String orderCode,String customerName,String customerEmail,
                             String paymentId,BigDecimal amount,String status,String reason,String reference,
                             LocalDateTime createdAt,RefundBankAccountDtos.View bankAccount,boolean bankAccountProvided,long version) {}
    public record PendingCounts(long orders,long cancel,long exchange,long returns,long refunds,
                                Map<String,Map<String,Long>> statusCounts) {}
}
