package iuh.fit.soleva;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.PromotionDtos;
import iuh.fit.soleva.core.model.CheckoutCart;
import iuh.fit.soleva.core.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Run only on an explicitly named, disposable schema; all changes roll back. */
@SpringBootTest(properties = {"soleva.orders.scheduling=false", "spring.flyway.enabled=false", "app.ai.rag.enabled=false",
        "spring.ai.model.chat=none", "spring.ai.model.embedding=none", "spring.ai.model.image=none", "spring.ai.model.moderation=none",
        "spring.ai.model.audio.speech=none", "spring.ai.model.audio.transcription=none"})
@AutoConfigureMockMvc @Transactional
@EnabledIfSystemProperty(named = "soleva.test.url", matches = "jdbc:mariadb:.*soleva_promotions_test_[a-f0-9]{10}")
class PromotionIntegrationTest {
    @MockitoBean org.springframework.ai.chat.model.ChatModel chatModel;
    @MockitoBean(name = "aiHttpClientCustomizer") org.springframework.boot.web.client.RestClientCustomizer aiHttpClientCustomizer;
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) { OrderWorkflowIntegrationTest.database(registry); }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired PromotionService promotions;
    @Autowired CheckoutPricingService pricing;
    @Autowired AdminProvisioningService admins;

    @Test void saleListingFiltersBeforePaginationAndExcludesExpiredFutureAndDisabledCampaigns() throws Exception {
        jdbc.update("UPDATE categories SET active=1");
        jdbc.update("UPDATE products SET price=1000000,compare_at_price=NULL,lifecycle_status='ACTIVE'");
        jdbc.update("UPDATE promotions SET active=0");
        var ids = jdbc.queryForList("SELECT id FROM products ORDER BY id LIMIT 5", Long.class);
        long referenceSale = ids.get(0), campaignSale = ids.get(1);
        jdbc.update("UPDATE products SET price=800000,compare_at_price=1000000 WHERE id=?", referenceSale);
        Instant now = Instant.now();
        promotions.save(null, new PromotionDtos.Request("Đang giảm", "PERCENT", new BigDecimal("30"),
                now.minusSeconds(3600), now.plusSeconds(3600), true, Set.of(campaignSale), 0L));
        promotions.save(null, new PromotionDtos.Request("Đã hết hạn", "PERCENT", new BigDecimal("30"),
                now.minusSeconds(7200), now.minusSeconds(3600), true, Set.of(ids.get(2)), 0L));
        promotions.save(null, new PromotionDtos.Request("Chưa bắt đầu", "PERCENT", new BigDecimal("30"),
                now.plusSeconds(3600), now.plusSeconds(7200), true, Set.of(ids.get(3)), 0L));
        promotions.save(null, new PromotionDtos.Request("Đã tắt", "PERCENT", new BigDecimal("30"),
                now.minusSeconds(3600), now.plusSeconds(3600), false, Set.of(ids.get(4)), 0L));

        mvc.perform(get("/api/v1/products?onSale=true&size=1&sort=price-asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items[0].id").value(campaignSale))
                .andExpect(jsonPath("$.items[0].price").value("700000"));
        mvc.perform(get("/api/v1/products?onSale=true&size=1&page=1&sort=price-asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[0].id").value(referenceSale));
        mvc.perform(get("/api/v1/products?onSale=true&maxPrice=750000"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(campaignSale));
    }

    @Test void guestCartSurvivesRealLoginAndCheckoutUsesTheSameProducts() throws Exception {
        admins.create("cart-login@example.invalid", "Cart test", "TestCart@2026");
        long variant = jdbc.queryForObject("SELECT MIN(id) FROM product_variants", Long.class);
        jdbc.update("UPDATE categories SET active=1");
        jdbc.update("UPDATE products SET lifecycle_status='ACTIVE'");
        jdbc.update("UPDATE product_variants SET stock_quantity=10,active=1 WHERE id=?", variant);
        var session = new org.springframework.mock.web.MockHttpSession();
        mvc.perform(put("/api/v1/cart/items/" + variant).session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":2,\"expectedCartVersion\":0}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/checkout/quote").session(session)).andExpect(status().isUnauthorized());
        String oldSessionId = session.getId();
        mvc.perform(post("/api/v1/auth/login").session(session).with(csrf()).contentType("application/json")
                .content("{\"email\":\"cart-login@example.invalid\",\"password\":\"TestCart@2026\"}"))
                .andExpect(status().isOk());
        assertThat(session.getId()).isNotEqualTo(oldSessionId);
        mvc.perform(get("/api/v1/cart/detail").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].variantId").value(Long.toString(variant)))
                .andExpect(jsonPath("$.lines[0].quantity").value(2)).andExpect(jsonPath("$.version").value(1));
        mvc.perform(get("/api/v1/checkout/quote").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].variantId").value(Long.toString(variant))).andExpect(jsonPath("$.lines[0].quantity").value(2));
    }

    @Test void adminCampaignUpdatesPublicPricesFiltersCartAndQuoteAndRestoresPriceOnDelete() throws Exception {
        long product = jdbc.queryForObject("SELECT MIN(id) FROM products", Long.class);
        jdbc.update("UPDATE categories SET active=1");
        jdbc.update("UPDATE products SET price=1000000,compare_at_price=NULL,lifecycle_status='ACTIVE' WHERE id=?", product);
        var request = new PromotionDtos.Request("Ưu đãi thử nghiệm", "PERCENT", new BigDecimal("20"),
                Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600), true, Set.of(product), 0L);
        String created = mvc.perform(post("/api/v1/admin/promotions").with(user("admin").roles("ADMIN")).with(csrf())
                .contentType("application/json").content(json.writeValueAsString(request)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("RUNNING")).andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).path("id").asLong();
        mvc.perform(get("/api/v1/products/" + product)).andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value("800000")).andExpect(jsonPath("$.compareAtPrice").value("1000000"));
        mvc.perform(get("/api/v1/admin/products/" + product).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.price").value("1000000"));
        mvc.perform(get("/api/v1/products?minPrice=800000&maxPrice=800000&sort=price-asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(product));
        mvc.perform(get("/api/v1/products?minPrice=800000&maxPrice=800000&sort=price-desc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(product));
        long variant = jdbc.queryForObject("SELECT MIN(id) FROM product_variants WHERE product_id=?", Long.class, product);
        jdbc.update("UPDATE product_variants SET stock_quantity=10,active=1 WHERE id=?", variant);
        var session = new org.springframework.mock.web.MockHttpSession();
        mvc.perform(put("/api/v1/cart/items/" + variant).session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":2,\"expectedCartVersion\":0}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/cart/detail").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].unitPrice").value("800000"))
                .andExpect(jsonPath("$.subtotal").value("1600000"));
        var cart = new CheckoutCart(); cart.lines = List.of(new CheckoutCart.Line(variant, 2));
        assertThat(pricing.calculate(cart, null, false).subtotal()).isEqualByComparingTo("1600000");
        // Ensure the versioned update can replace assignments and turn the campaign off.
        var current = promotions.list().stream().filter(p -> p.id() == id).findFirst().orElseThrow();
        var disabled = promotions.save(id, new PromotionDtos.Request(request.name(), "FIXED", new BigDecimal("100000"),
                request.startsAt(), request.endsAt(), false, request.productIds(), current.version()));
        assertThat(disabled.status()).isEqualTo("DISABLED");
        assertThat(promotions.price(product, new BigDecimal("1000000"))).isEqualByComparingTo("1000000");
        mvc.perform(delete("/api/v1/admin/promotions/" + id + "?expectedVersion=" + disabled.version()).with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/products/" + product)).andExpect(status().isOk()).andExpect(jsonPath("$.price").value("1000000"));
    }

    @Test void futureExpiredAndDisabledCampaignsDoNotDiscountAndOverlapsChooseBest() {
        long product = jdbc.queryForObject("SELECT MIN(id) FROM products", Long.class);
        var now = Instant.now();
        promotions.save(null, new PromotionDtos.Request("Tương lai", "PERCENT", new BigDecimal("90"), now.plusSeconds(3600), now.plusSeconds(7200), true, Set.of(product), 0L));
        promotions.save(null, new PromotionDtos.Request("Đã hết hạn", "PERCENT", new BigDecimal("90"), now.minusSeconds(7200), now.minusSeconds(3600), true, Set.of(product), 0L));
        promotions.save(null, new PromotionDtos.Request("Đã tắt", "PERCENT", new BigDecimal("90"), now.minusSeconds(60), now.plusSeconds(3600), false, Set.of(product), 0L));
        assertThat(promotions.price(product, new BigDecimal("1000000"))).isEqualByComparingTo("1000000");
        promotions.save(null, new PromotionDtos.Request("Giảm 10%", "PERCENT", new BigDecimal("10"), now.minusSeconds(60), now.plusSeconds(3600), true, Set.of(product), 0L));
        promotions.save(null, new PromotionDtos.Request("Giảm 20%", "PERCENT", new BigDecimal("20"), now.minusSeconds(60), now.plusSeconds(3600), true, Set.of(product), 0L));
        assertThat(promotions.price(product, new BigDecimal("1000000"))).isEqualByComparingTo("800000");
    }
}
