package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class ExchangeDtos {
    private ExchangeDtos() {}
    public record Create(@NotNull UUID requestKey,@NotNull @Positive Long orderItemId,
                         @NotNull @Positive Long replacementVariantId,@Min(1) @Max(999) int quantity,
                         @NotBlank @Size(max=1000) String reason,@Positive Long sourceExchangeId,
                         @Size(max=5) List<@NotBlank @Size(max=80) String> evidenceImages) {
        public Create(UUID requestKey,Long orderItemId,Long replacementVariantId,int quantity,String reason) {
            this(requestKey,orderItemId,replacementVariantId,quantity,reason,null,null);
        }
        public Create(UUID requestKey,Long orderItemId,Long replacementVariantId,int quantity,String reason,Long sourceExchangeId) {
            this(requestKey,orderItemId,replacementVariantId,quantity,reason,sourceExchangeId,null);
        }
    }
    public record Decision(@NotNull @Pattern(regexp="APPROVED|REJECTED|SHIPPING|DELIVERY_FAILED") String status,
                          @Size(max=1000) String note,boolean restockReturned,boolean receivedReturned,
                          @NotNull @PositiveOrZero Long version,
                          @Size(max=80) String outboundCarrier,@Size(max=80) String outboundTrackingCode) {
        public Decision(String status,String note,boolean restockReturned,boolean receivedReturned,Long version) {
            this(status,note,restockReturned,receivedReturned,version,null,null);
        }
    }
    public record Cancel(@NotNull @PositiveOrZero Long version) {}
    public record Receipt(@NotNull @PositiveOrZero Long version) {}
    public record Shipment(@NotBlank @Size(max=80) String carrier,
                           @NotBlank @Size(max=80) String trackingCode,
                           @NotNull @PositiveOrZero Long version) {}
    public record ConfirmReturn(boolean receivedReturned,boolean restockReturned,
                                @Size(max=1000) String note,
                                @NotNull @PositiveOrZero Long version) {}
    public record OutboundManualAction(@Size(max=1000) String note,
                                       @NotNull @PositiveOrZero Long version) {}
    public record Variant(String id,String color,String size,int stock) {}
    public record Holding(String orderItemId,String sourceExchangeId,String color,String size,int remainingQuantity,LocalDateTime receivedAt) {}
    public record Options(boolean eligible,int remainingQuantity,String message,List<Variant> variants,
                          String returnWarehouseName,String returnWarehousePhone,String returnWarehouseAddress) {
        public Options(boolean eligible,int remainingQuantity,String message,List<Variant> variants) {
            this(eligible,remainingQuantity,message,variants,null,null,null);
        }
    }
    public record Event(String status,String note,String actorName,LocalDateTime occurredAt) {}
    public record View(String id,String orderId,String orderItemId,String userId,String orderCode,
                       String customerName,String customerEmail,String productName,String originalColor,String originalSize,
                       String replacementColor,String replacementSize,int quantity,String reason,String status,String staffNote,
                       boolean restockReturned,long version,LocalDateTime createdAt,LocalDateTime updatedAt,
                       LocalDateTime reserveExpiresAt,List<Event> history,
                       String returnCarrier,String returnTrackingCode,LocalDateTime returnShippedAt,
                       String outboundCarrier,String outboundTrackingCode,
                       String sourceExchangeId,LocalDateTime outboundShippedAt,LocalDateTime receivedAt,int remainingQuantity,boolean receiptAutomatic,
                       List<String> evidenceImages,String returnDeliveryStatus,LocalDateTime returnDeliveredAt,String outboundDeliveryStatus) {
        public View(String id,String orderId,String orderItemId,String userId,String orderCode,
                    String customerName,String customerEmail,String productName,String originalColor,String originalSize,
                    String replacementColor,String replacementSize,int quantity,String reason,String status,String staffNote,
                    boolean restockReturned,long version,LocalDateTime createdAt,LocalDateTime updatedAt,
                    LocalDateTime reserveExpiresAt,List<Event> history) {
            this(id,orderId,orderItemId,userId,orderCode,customerName,customerEmail,productName,originalColor,originalSize,
                    replacementColor,replacementSize,quantity,reason,status,staffNote,restockReturned,version,
                    createdAt,updatedAt,reserveExpiresAt,history,null,null,null,null,null,null,null,null,0,false,List.of(),null,null,null);
        }
        public View(String id,String orderId,String orderItemId,String userId,String orderCode,
                    String customerName,String customerEmail,String productName,String originalColor,String originalSize,
                    String replacementColor,String replacementSize,int quantity,String reason,String status,String staffNote,
                    boolean restockReturned,long version,LocalDateTime createdAt,LocalDateTime updatedAt,
                    LocalDateTime reserveExpiresAt,List<Event> history,
                    String returnCarrier,String returnTrackingCode,LocalDateTime returnShippedAt,
                    String outboundCarrier,String outboundTrackingCode,
                    String sourceExchangeId,LocalDateTime outboundShippedAt,LocalDateTime receivedAt,int remainingQuantity,boolean receiptAutomatic) {
            this(id,orderId,orderItemId,userId,orderCode,customerName,customerEmail,productName,originalColor,originalSize,
                    replacementColor,replacementSize,quantity,reason,status,staffNote,restockReturned,version,
                    createdAt,updatedAt,reserveExpiresAt,history,returnCarrier,returnTrackingCode,returnShippedAt,
                    outboundCarrier,outboundTrackingCode,sourceExchangeId,outboundShippedAt,receivedAt,remainingQuantity,receiptAutomatic,
                    List.of(),null,null,null);
        }
    }
}
