package iuh.fit.soleva;

import iuh.fit.soleva.core.service.OrderPricing;
import iuh.fit.soleva.core.model.CheckoutQuote.CouponPolicy;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class OrderPricingTest {
    private BigDecimal n(String s) { return new BigDecimal(s); }
    @Test void shippingThresholdIsInclusiveAndUsesSubtotal() {
        assertThat(OrderPricing.shipping(n("1499999"),n("1500000"),n("30000"))).isEqualByComparingTo("30000");
        assertThat(OrderPricing.shipping(n("1500000"),n("1500000"),n("30000"))).isEqualByComparingTo("0");
    }
    @Test void percentageRoundsVndAndRespectsCap() {
        var coupon=new CouponPolicy(1L,"TEST","PERCENT",n("15"),n("100"),n("0"));
        assertThat(OrderPricing.discount(n("101"),coupon)).isEqualByComparingTo("15");
        assertThat(OrderPricing.discount(n("10000"),coupon)).isEqualByComparingTo("100");
    }
    @Test void fixedDiscountNeverExceedsSubtotalAndMinimumIsRespected() {
        var coupon=new CouponPolicy(1L,"TEST","FIXED",n("100000"),null,n("50000"));
        assertThat(OrderPricing.discount(n("60000"),coupon)).isEqualByComparingTo("60000");
        assertThat(OrderPricing.discount(n("49999"),coupon)).isEqualByComparingTo("0");
    }
}
