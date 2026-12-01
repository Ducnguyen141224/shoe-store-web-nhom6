package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.model.CheckoutCart;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GuestCheckoutPricingTest {
    @Test void guestGetsPromotionAndCouponPreviewButUserLimitIsCheckedAfterLogin() {
        var data = mock(CheckoutDataRepository.class);
        var promotions = mock(PromotionService.class);
        var pricing = new CheckoutPricingService(data, new ObjectMapper().findAndRegisterModules(), promotions);
        ReflectionTestUtils.setField(pricing, "threshold", new BigDecimal("1500000"));
        ReflectionTestUtils.setField(pricing, "fee", new BigDecimal("30000"));
        Map<String, Object> row = new HashMap<>();
        row.put("id", 17L);
        row.put("product_id", 7L); row.put("price", new BigDecimal("1000000")); row.put("active", true);
        row.put("color_active", true); row.put("size_active", true); row.put("lifecycle_status", "ACTIVE");
        row.put("stock_quantity", 10); row.put("name", "Giày");
        when(data.variant(17, false)).thenReturn(row);
        when(promotions.price(7, new BigDecimal("1000000"))).thenReturn(new BigDecimal("800000"));
        Map<String, Object> coupon = new HashMap<>();
        coupon.put("id", 1L); coupon.put("code", "DEMO"); coupon.put("active", true);
        coupon.put("minimum_subtotal", BigDecimal.ZERO); coupon.put("max_per_customer", 1);
        coupon.put("discount_type", "PERCENT"); coupon.put("discount_value", new BigDecimal("10"));
        when(data.one(startsWith("SELECT * FROM coupons"), any())).thenReturn(coupon);
        var cart = new CheckoutCart(); cart.lines = List.of(new CheckoutCart.Line(17, 1)); cart.couponCode = "DEMO";
        var quote = pricing.calculate(cart, null, false);
        assertThat(quote.subtotal()).isEqualByComparingTo("800000");
        assertThat(quote.discountAmount()).isEqualByComparingTo("80000");
        assertThat(quote.totalAmount()).isEqualByComparingTo("750000");
        when(data.one(startsWith("SELECT COUNT(*) used"), any(), any())).thenReturn(Map.of("used", 1));
        assertThatThrownBy(() -> pricing.calculate(cart, 9L, false)).hasMessageContaining("hết lượt");
    }
}
