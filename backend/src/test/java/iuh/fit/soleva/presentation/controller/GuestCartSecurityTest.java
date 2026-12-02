package iuh.fit.soleva.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.core.service.*;
import iuh.fit.soleva.infrastructure.security.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Map;

import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({CartController.class, OrderSessionController.class, PromotionController.class})
@Import({SecurityConfig.class, AccountSessionFilter.class, SecurityErrorWriter.class, AccountCartService.class})
class GuestCartSecurityTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoBean CheckoutPricingService pricing;
    @MockitoBean CheckoutDataRepository data;
    @MockitoBean CartReadService cartRead;
    @MockitoBean PromotionService promotions;
    @MockitoBean AccountCartRepository accountCarts;
    @MockitoBean UserRepository users;
    @MockitoBean UserDetailsService userDetails;

    @Test void guestCanReadAddChangeRemoveAndClearCart() throws Exception {
        var session = new MockHttpSession();
        mvc.perform(get("/api/v1/cart").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.lines").isEmpty());
        mvc.perform(put("/api/v1/cart/items/17").session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":2,\"expectedCartVersion\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lines[0].quantity").value(2));
        mvc.perform(put("/api/v1/cart/items/17").session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":1,\"expectedCartVersion\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lines[0].quantity").value(1));
        mvc.perform(delete("/api/v1/cart/items/17?expectedCartVersion=2").session(session).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lines").isEmpty());
        mvc.perform(delete("/api/v1/cart?expectedCartVersion=3").session(session).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(4));
    }

    @Test void guestCanPreviewCouponButCannotCheckoutOrManagePromotions() throws Exception {
        mvc.perform(put("/api/v1/cart/coupon").with(csrf()).contentType("application/json")
                .content("{\"code\":\"WELCOME\",\"expectedCartVersion\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.couponCode").value("WELCOME"));
        verify(pricing).calculate(any(), isNull(), eq(false));
        mvc.perform(get("/api/v1/checkout/quote")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/orders").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/promotions")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/admin/promotions/1?expectedVersion=0").with(csrf()).with(user("customer").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(promotions);
    }

    @Test void rejectedCouponReplacementClearsDiscountAndRecalculatesTotal() throws Exception {
        var realPricing = new CheckoutPricingService(data, json, promotions);
        ReflectionTestUtils.setField(realPricing, "threshold", new BigDecimal("1500000"));
        ReflectionTestUtils.setField(realPricing, "fee", new BigDecimal("30000"));
        var realCartRead = new CartReadService(data, realPricing);
        var price = new BigDecimal("800000");
        when(data.variant(17, false)).thenReturn(Map.of(
                "id", 17L, "product_id", 7L, "price", price, "name", "Giày",
                "active", true, "color_active", true, "size_active", true,
                "lifecycle_status", "ACTIVE", "stock_quantity", 10));
        when(promotions.price(7, price)).thenReturn(price);
        when(data.one("SELECT * FROM coupons WHERE code=?", "SALE")).thenReturn(Map.of(
                "id", 1L, "code", "SALE", "active", true, "minimum_subtotal", BigDecimal.ZERO,
                "discount_type", "FIXED", "discount_value", new BigDecimal("80000")));
        when(pricing.calculate(any(), isNull(), eq(false)))
                .thenAnswer(call -> realPricing.calculate(call.getArgument(0), null, false));
        when(cartRead.view(any(), isNull())).thenAnswer(call -> realCartRead.view(call.getArgument(0), null));

        var session = new MockHttpSession();
        mvc.perform(put("/api/v1/cart/items/17").session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":1,\"expectedCartVersion\":0}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/v1/cart/coupon").session(session).param("variantIds", "17").with(csrf())
                .contentType("application/json").content("{\"code\":\"SALE\",\"expectedCartVersion\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.couponCode").value("SALE"));
        mvc.perform(get("/api/v1/cart/detail").session(session).param("variantIds", "17"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discountAmount").value(80000))
                .andExpect(jsonPath("$.totalAmount").value(750000));

        mvc.perform(put("/api/v1/cart/coupon").session(session).param("variantIds", "17").with(csrf())
                .contentType("application/json").content("{\"code\":\"SALES\",\"expectedCartVersion\":2}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COUPON_UNAVAILABLE"));
        mvc.perform(get("/api/v1/cart/detail").session(session).param("variantIds", "17"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(3))
                .andExpect(jsonPath("$.couponCode").doesNotExist())
                .andExpect(jsonPath("$.discountAmount").value(0))
                .andExpect(jsonPath("$.totalAmount").value(830000))
                .andExpect(jsonPath("$.checkoutAllowed").value(true));
    }

    @Test void updatingQuantityPreservesCartLineOrder() throws Exception {
        var session = new MockHttpSession();
        mvc.perform(put("/api/v1/cart/items/17").session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":2,\"expectedCartVersion\":0}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/v1/cart/items/9").session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":3,\"expectedCartVersion\":1}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/v1/cart/items/25").session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":4,\"expectedCartVersion\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lines[*].variantId", contains("17", "9", "25")));

        mvc.perform(put("/api/v1/cart/items/17").session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":5,\"expectedCartVersion\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[*].variantId", contains("17", "9", "25")))
                .andExpect(jsonPath("$.lines[*].quantity", contains(5, 3, 4)));
        mvc.perform(put("/api/v1/cart/items/9").session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":1,\"expectedCartVersion\":4}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/cart").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[*].variantId", contains("17", "9", "25")))
                .andExpect(jsonPath("$.lines[*].quantity", contains(5, 1, 4)));
    }

    @Test void cartMutationStillRequiresCsrfAndAdminCanDeletePromotions() throws Exception {
        mvc.perform(delete("/api/v1/cart?expectedCartVersion=0")).andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/admin/promotions/1?expectedVersion=0").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/admin/promotions/1?expectedVersion=0").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
        verify(promotions).delete(1, 0);
    }
}
