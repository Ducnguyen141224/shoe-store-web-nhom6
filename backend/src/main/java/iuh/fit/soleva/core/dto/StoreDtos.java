package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;

/** HTTP contracts: IDs and VND amounts are strings in JSON responses. */
public final class StoreDtos {
    private StoreDtos() { }
    public record RegisterRequest(@NotBlank @Size(max=120) String fullName,
            @NotBlank @Email @Size(max=254) String email,
            @NotBlank @Size(min=10, max=72) String password) { }
    public record UserResponse(String id, String fullName, String email, String role) { }
    public record QuantityRequest(@NotNull @Min(1) @Max(999) Integer quantity,
            @NotNull @Min(0) Long expectedCartVersion) { }
    public record CouponSelection(@NotBlank @Size(max=40) String code,
            @NotNull @Min(0) Long expectedCartVersion) { }
    public record CartLine(String variantId, String productId, String name, String sku, String color,
            String size, String imageUrl, int quantity, int availableQuantity, String unitPrice,
            String lineTotal, String availability) { }
    public record MoneyTotals(String subtotal, String discountAmount, String shippingFee,
            String totalAmount, String currency) { }
    public record CartResponse(long cartVersion, List<CartLine> items, int count, String couponCode,
            String couponError, MoneyTotals totals, boolean checkoutAllowed) { }
    public record QuoteResponse(CartResponse cart, String quoteToken, Instant expiresAt) { }
    public record OrderRequest(@NotBlank @Size(max=400) String quoteToken,
            @NotBlank @Size(max=120) String recipient,
            @NotBlank @Pattern(regexp="[+0-9 ()-]{8,25}") String phone,
            @NotBlank @Size(max=500) String address,
            @NotBlank @Pattern(regexp="COD") String paymentMethod) { }
    public record OrderLine(String variantId, String name, String sku, String color, String size,
            int quantity, String unitPrice, String lineTotal) { }
    public record OrderResponse(String id, String orderCode, String recipient, String phone, String address,
            String status, String paymentMethod, String paymentStatus, MoneyTotals totals,
            String couponCode, Instant orderedAt, List<OrderLine> items) { }
    public record VariantResponse(String id, String sku, String color, String size, int stock, boolean active, long version) { }
    public record ProductResponse(String id, String slug, String name, String price, String imageUrl,
            boolean active, long version, List<VariantResponse> variants) { }
    public record ProductRequest(@NotBlank @Pattern(regexp="[a-z0-9]+(?:-[a-z0-9]+)*") @Size(max=160) String slug,
            @NotBlank @Size(max=160) String name,
            @NotNull @DecimalMin("1") @DecimalMax("999999999999") @Digits(integer=12,fraction=0) BigDecimal price,
            @Size(max=1000) String imageUrl, boolean active, @NotNull @Min(0) Long expectedVersion) { }
    public record VariantRequest(@NotNull @Positive Long productId,
            @NotBlank @Size(max=80) String sku, @NotBlank @Size(max=80) String color,
            @NotBlank @Size(max=20) String size, @Min(0) @Max(1000000) int stock,
            boolean active, @NotNull @Min(0) Long expectedVersion) { }
    public record CouponRequest(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{1,40}") String code,
            @NotBlank @Pattern(regexp="PERCENT|FIXED") String discountType,
            @NotNull @DecimalMin("1") @DecimalMax("999999999999") @Digits(integer=12,fraction=0) BigDecimal discountValue,
            @DecimalMin("1") @DecimalMax("999999999999") @Digits(integer=12,fraction=0) BigDecimal maximumDiscount,
            @NotNull @DecimalMin("0") @DecimalMax("999999999999") @Digits(integer=12,fraction=0) BigDecimal minimumSubtotal,
            @NotNull Instant startsAt, @NotNull Instant expiresAt,
            @Min(1) int usageLimit, @Min(1) int perUserLimit, boolean active,
            @NotNull @Min(0) Long expectedVersion) { }
    public record CouponResponse(String id, String code, String discountType, String discountValue,
            String maximumDiscount, String minimumSubtotal, Instant startsAt, Instant expiresAt,
            int usageLimit, int perUserLimit, int usedCount, boolean active, long version) { }
    public record EmailRequest(@NotBlank @Email @Size(max=254) String email,
            @AssertTrue(message="Cần đồng ý nhận bản tin") boolean consent) { }
    public record TokenRequest(@NotBlank @Size(min=43,max=43) String token) { }
    public record ContactRequest(@NotBlank @Size(max=120) String fullName,
            @NotBlank @Email @Size(max=254) String email,
            @NotBlank @Size(max=160) String subject,
            @NotBlank @Size(max=4000) String message) { }
    public record ContactResponse(String id, String fullName, String email, String subject, String message,
            String status, Instant createdAt) { }
    public record ContactStatus(@NotBlank @Pattern(regexp="NEW|IN_PROGRESS|RESOLVED") String status) { }
    public record MessageResponse(String message) { }
}
