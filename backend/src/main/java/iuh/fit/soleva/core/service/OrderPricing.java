package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.model.CheckoutQuote.CouponPolicy;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class OrderPricing {
    private OrderPricing() {}
    public static BigDecimal discount(BigDecimal subtotal, CouponPolicy policy) {
        if (policy == null || subtotal.compareTo(policy.minimum()) < 0) return BigDecimal.ZERO;
        BigDecimal value = "PERCENT".equals(policy.type())
                ? subtotal.multiply(policy.value()).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                : policy.value();
        if (policy.maximum() != null) value = value.min(policy.maximum());
        return value.min(subtotal).max(BigDecimal.ZERO);
    }
    public static BigDecimal shipping(BigDecimal subtotal, BigDecimal threshold, BigDecimal fee) {
        return subtotal.signum() == 0 || subtotal.compareTo(threshold) >= 0 ? BigDecimal.ZERO : fee;
    }
}
