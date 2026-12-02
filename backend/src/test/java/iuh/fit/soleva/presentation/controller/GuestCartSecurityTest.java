package iuh.fit.soleva.presentation.controller;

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
import org.springframework.test.web.servlet.MockMvc;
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
