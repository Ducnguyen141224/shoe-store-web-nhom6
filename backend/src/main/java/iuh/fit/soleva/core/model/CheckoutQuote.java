package iuh.fit.soleva.core.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CheckoutQuote(String token, String fingerprint, long cartVersion,
                            Instant expiresAt, Long userId, List<Line> lines,
                            BigDecimal subtotal, BigDecimal discountAmount,
                            BigDecimal shippingFee, BigDecimal totalAmount,
                            BigDecimal shippingThreshold, BigDecimal baseShippingFee,
                            CouponPolicy coupon) implements Serializable {
    public record Line(@com.fasterxml.jackson.annotation.JsonFormat(shape=com.fasterxml.jackson.annotation.JsonFormat.Shape.STRING)
                       long variantId, int quantity, String productCode, String sku,
                       String name, String color, String size, BigDecimal unitPrice,
                       String imageStorageKey, String imageMediaKind, Byte imageSpriteIndex)
            implements Serializable {}
    public record CouponPolicy(Long id, String code, String type, BigDecimal value,
                               BigDecimal maximum, BigDecimal minimum) implements Serializable {}
}
