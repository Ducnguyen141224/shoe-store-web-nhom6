package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

public final class AfterSalesDtos {
    private AfterSalesDtos() {}
    public record UploadedEvidence(String key,String url,int width,int height,long byteSize) {}
    public record Create(@NotNull UUID requestKey,@NotNull @Pattern(regexp="CANCEL|RETURN") String type,
                         @NotNull @Positive Long orderId,@Positive Long orderItemId,
                         @Min(1) @Max(999) Integer quantity,@NotBlank @Size(max=1000) String reason,
                         @Size(max=160) String bankName,@Size(max=40) String accountNumber,
                         @Size(max=160) String accountHolder,@Positive Long sourceExchangeId,
                         @Size(max=5) List<@NotBlank @Size(max=80) String> evidenceImages) {
        public Create {
            bankName=bankName==null||bankName.isBlank()?null:bankName.trim();
            accountNumber=accountNumber==null||accountNumber.isBlank()?null:accountNumber.replaceAll("\\s+","");
            accountHolder=accountHolder==null||accountHolder.isBlank()?null:accountHolder.trim();
        }
        public Create(UUID requestKey,String type,Long orderId,Long orderItemId,Integer quantity,String reason){
            this(requestKey,type,orderId,orderItemId,quantity,reason,null,null,null,null,null);
        }
        public Create(UUID requestKey,String type,Long orderId,Long orderItemId,Integer quantity,String reason,String bankName,String accountNumber,String accountHolder){
            this(requestKey,type,orderId,orderItemId,quantity,reason,bankName,accountNumber,accountHolder,null,null);
        }
        public Create(UUID requestKey,String type,Long orderId,Long orderItemId,Integer quantity,String reason,String bankName,String accountNumber,String accountHolder,Long sourceExchangeId){
            this(requestKey,type,orderId,orderItemId,quantity,reason,bankName,accountNumber,accountHolder,sourceExchangeId,null);
        }
    }
    public record Decision(@NotNull @Pattern(regexp="APPROVED|REJECTED|COMPLETED") String status,
                           @Size(max=1000) String note,boolean receivedReturned,boolean restockReturned,
                           @NotNull @PositiveOrZero Long version) {}
    public record QuickComplete(@Size(max=1000) String note,boolean receivedReturned,boolean restockReturned,
                                @NotNull @PositiveOrZero Long version) {}
    public record Withdraw(@NotNull @PositiveOrZero Long version) {}
    public record Shipment(@NotBlank @Size(max=80) String carrier,
                           @NotBlank @Size(max=80) String trackingCode,
                           @NotNull @PositiveOrZero Long version) {}
    public record Line(String id,String productName,String color,String size,int remainingQuantity,String sourceExchangeId) {
        public Line(String id,String productName,String color,String size,int remainingQuantity){this(id,productName,color,size,remainingQuantity,null);}
    }
    public record Options(boolean cancellationEligible,boolean cancellationRequiresApproval,boolean cancellationRequiresRefundBankAccount,
                          String cancellationMessage,boolean returnEligible,String returnMessage,List<Line> lines,
                          String returnWarehouseName,String returnWarehousePhone,String returnWarehouseAddress) {
        public Options(boolean cancellationEligible,boolean cancellationRequiresApproval,boolean cancellationRequiresRefundBankAccount,
                       String cancellationMessage,boolean returnEligible,String returnMessage,List<Line> lines) {
            this(cancellationEligible,cancellationRequiresApproval,cancellationRequiresRefundBankAccount,cancellationMessage,returnEligible,returnMessage,lines,null,null,null);
        }
    }
    public record Event(String status,String note,String actorName,LocalDateTime occurredAt) {}
    public record View(String id,String type,String orderId,String orderCode,String customerName,String customerEmail,
                       String orderItemId,String productName,String color,String size,Integer quantity,String reason,
                       String status,BigDecimal refundAmount,String refundId,String refundStatus,String staffNote,
                       boolean restockReturned,long version,LocalDateTime createdAt,List<Event> history,
                       String returnCarrier,String returnTrackingCode,LocalDateTime returnShippedAt,
                       List<String> evidenceImages,String returnDeliveryStatus,LocalDateTime returnDeliveredAt) {
        public View(String id,String type,String orderId,String orderCode,String customerName,String customerEmail,
                    String orderItemId,String productName,String color,String size,Integer quantity,String reason,
                    String status,BigDecimal refundAmount,String refundId,String refundStatus,String staffNote,
                    boolean restockReturned,long version,LocalDateTime createdAt,List<Event> history) {
            this(id,type,orderId,orderCode,customerName,customerEmail,orderItemId,productName,color,size,quantity,reason,
                    status,refundAmount,refundId,refundStatus,staffNote,restockReturned,version,createdAt,history,null,null,null,List.of(),null,null);
        }
        public View(String id,String type,String orderId,String orderCode,String customerName,String customerEmail,
                    String orderItemId,String productName,String color,String size,Integer quantity,String reason,
                    String status,BigDecimal refundAmount,String refundId,String refundStatus,String staffNote,
                    boolean restockReturned,long version,LocalDateTime createdAt,List<Event> history,
                    String returnCarrier,String returnTrackingCode,LocalDateTime returnShippedAt) {
            this(id,type,orderId,orderCode,customerName,customerEmail,orderItemId,productName,color,size,quantity,reason,
                    status,refundAmount,refundId,refundStatus,staffNote,restockReturned,version,createdAt,history,
                    returnCarrier,returnTrackingCode,returnShippedAt,List.of(),null,null);
        }
    }
    public record RefundView(String id,String orderId,String orderCode,String customerName,String customerEmail,
                             String paymentId,BigDecimal amount,String status,String reason,String reference,
                             LocalDateTime createdAt,RefundBankAccountDtos.View bankAccount,boolean bankAccountProvided,long version) {}
    public record PendingCounts(long orders,long paymentClaims,long cancel,long exchange,long returns,long refunds,
                                Map<String,Map<String,Long>> statusCounts) {}
}
