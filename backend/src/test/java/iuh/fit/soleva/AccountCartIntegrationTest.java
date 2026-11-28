package iuh.fit.soleva;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.CheckoutRequest;
import iuh.fit.soleva.core.entity.PaymentMethod;
import iuh.fit.soleva.core.service.AdminProvisioningService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.Map;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real commits and independent sessions, confined to an explicitly named disposable schema. */
@SpringBootTest(properties = {"soleva.orders.scheduling=false", "spring.flyway.enabled=false", "app.ai.rag.enabled=false",
        "spring.ai.model.chat=none", "spring.ai.model.embedding=none", "spring.ai.model.image=none",
        "spring.ai.model.moderation=none", "spring.ai.model.audio.speech=none", "spring.ai.model.audio.transcription=none"})
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named="soleva.test.url", matches="jdbc:mariadb://127\\.0\\.0\\.1:3306/soleva_account_cart_test_[a-f0-9]{10}")
class AccountCartIntegrationTest {
    @MockitoBean org.springframework.ai.chat.model.ChatModel chatModel;
    @MockitoBean(name="aiHttpClientCustomizer") org.springframework.boot.web.client.RestClientCustomizer aiHttpClientCustomizer;
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) { OrderWorkflowIntegrationTest.database(registry); }
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired AdminProvisioningService admins;
    @Autowired iuh.fit.soleva.core.service.AccountCartService carts;
    long first, second;
    String email, otherEmail;

    @BeforeEach void fixtures() {
        String key = UUID.randomUUID().toString().replace("-", "");
        email = key + "@cart.example.invalid";
        otherEmail = key + "@other.example.invalid";
        admins.create(email, "Account cart test", "CartTest@2026");
        admins.create(otherEmail, "Other account", "CartTest@2026");
        long category = jdbc.queryForObject("SELECT MIN(id) FROM categories", Long.class);
        long color = jdbc.queryForObject("SELECT MIN(id) FROM colors", Long.class);
        long size = jdbc.queryForObject("SELECT MIN(id) FROM sizes", Long.class);
        jdbc.update("INSERT INTO products(category_id,code,name,slug,gender,price,lifecycle_status) VALUES(?,?,?,?,?,?,?)",
                category,key,"Test cart shoe",key,"UNISEX",500000,"ACTIVE");
        long product = jdbc.queryForObject("SELECT id FROM products WHERE code=?", Long.class,key);
        jdbc.update("INSERT INTO product_variants(product_id,color_id,size_id,sku,stock_quantity,stock_initialized,active) VALUES(?,?,?,?,?,?,?)",
                product,color,size,key+"-A",10,true,true);
        first = jdbc.queryForObject("SELECT id FROM product_variants WHERE sku=?", Long.class,key+"-A");
        // A second product permits the same color-size without violating variant uniqueness.
        jdbc.update("INSERT INTO products(category_id,code,name,slug,gender,price,lifecycle_status) VALUES(?,?,?,?,?,?,?)",
                category,key+"b","Other cart shoe",key+"b","UNISEX",600000,"ACTIVE");
        product = jdbc.queryForObject("SELECT id FROM products WHERE code=?", Long.class,key+"b");
        jdbc.update("INSERT INTO product_variants(product_id,color_id,size_id,sku,stock_quantity,stock_initialized,active) VALUES(?,?,?,?,?,?,?)",
                product,color,size,key+"-B",10,true,true);
        second = jdbc.queryForObject("SELECT id FROM product_variants WHERE sku=?", Long.class,key+"-B");
    }

    void login(MockHttpSession session, String account) throws Exception {
        mvc.perform(post("/api/v1/auth/login").session(session).with(csrf()).contentType("application/json")
                .content(json.writeValueAsString(Map.of("email",account,"password","CartTest@2026"))))
                .andExpect(status().isOk());
    }
    void add(MockHttpSession session, long variant, int quantity, long version) throws Exception {
        mvc.perform(put("/api/v1/cart/items/"+variant).session(session).with(csrf()).contentType("application/json")
                .content(json.writeValueAsString(Map.of("quantity",quantity,"expectedCartVersion",version))))
                .andExpect(status().isOk());
    }
    void expectCart(MockHttpSession session, long variant, int quantity) throws Exception {
        mvc.perform(get("/api/v1/cart").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lines.length()").value(1))
                .andExpect(jsonPath("$.lines[0].variantId").value(Long.toString(variant)))
                .andExpect(jsonPath("$.lines[0].quantity").value(quantity));
    }

    @Test void existingAccountCartWinsOverGuestAndSurvivesLogout() throws Exception {
        var original = new MockHttpSession(); login(original,email); add(original,first,2,0);
        mvc.perform(post("/api/v1/auth/logout").session(original).with(csrf())).andExpect(status().isNoContent());
        var guest = new MockHttpSession(); add(guest,second,3,0); login(guest,email);
        expectCart(guest,first,2);
        var anotherBrowser = new MockHttpSession(); login(anotherBrowser,email); expectCart(anotherBrowser,first,2);
    }

    @Test void emptyAccountAdoptsGuestExactlyOnce() throws Exception {
        var guest = new MockHttpSession(); add(guest,second,3,0); login(guest,email);
        expectCart(guest,second,3); login(guest,email); expectCart(guest,second,3);
    }

    @Test void explicitlyEmptiedAccountAdoptsNewGuestSelections() throws Exception {
        var original = new MockHttpSession(); login(original,email); add(original,first,2,0);
        mvc.perform(delete("/api/v1/cart?expectedCartVersion=1").session(original).with(csrf())).andExpect(status().isOk());
        var guest = new MockHttpSession(); add(guest,second,1,0); login(guest,email); expectCart(guest,second,1);
        mvc.perform(get("/api/v1/cart").session(guest)).andExpect(jsonPath("$.version").value(3));
    }

    @Test void switchingAccountsNeverTransfersAnotherAccountsCart() throws Exception {
        var session = new MockHttpSession(); login(session,email); add(session,first,2,0); login(session,otherEmail);
        mvc.perform(get("/api/v1/cart").session(session)).andExpect(jsonPath("$.lines").isEmpty());
        var firstAgain = new MockHttpSession(); login(firstAgain,email); expectCart(firstAgain,first,2);
    }

    @Test void independentSessionsRejectStaleCartWrites() throws Exception {
        var a = new MockHttpSession(); login(a,email); add(a,first,1,0);
        var b = new MockHttpSession(); login(b,email);
        add(a,first,2,1);
        mvc.perform(put("/api/v1/cart/items/"+second).session(b).with(csrf()).contentType("application/json")
                .content("{\"quantity\":1,\"expectedCartVersion\":1}"))
                .andExpect(status().isConflict());
        expectCart(b,first,2);
    }

    @Test void stockFailureDoesNotOverwriteSavedCart() throws Exception {
        var session = new MockHttpSession(); login(session,email); add(session,first,2,0);
        mvc.perform(put("/api/v1/cart/items/"+first).session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":11,\"expectedCartVersion\":1}"))
                .andExpect(status().is4xxClientError());
        var restored = new MockHttpSession(); login(restored,email); expectCart(restored,first,2);
    }

    @Test void simultaneousSessionsOnlyCommitOneChangeForTheSameCartVersion() throws Exception {
        var a = new MockHttpSession(); login(a,email); add(a,first,1,0);
        var b = new MockHttpSession(); login(b,email);
        var start = new java.util.concurrent.CountDownLatch(1);
        try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            java.util.concurrent.Callable<Integer> left = () -> {
                start.await();
                return mvc.perform(put("/api/v1/cart/items/"+first).session(a).with(csrf()).contentType("application/json")
                        .content("{\"quantity\":2,\"expectedCartVersion\":1}")).andReturn().getResponse().getStatus();
            };
            java.util.concurrent.Callable<Integer> right = () -> {
                start.await();
                return mvc.perform(put("/api/v1/cart/items/"+first).session(b).with(csrf()).contentType("application/json")
                        .content("{\"quantity\":3,\"expectedCartVersion\":1}")).andReturn().getResponse().getStatus();
            };
            var firstResult = pool.submit(left); var secondResult = pool.submit(right); start.countDown();
            assertThat(java.util.List.of(firstResult.get(),secondResult.get())).containsExactlyInAnyOrder(200,409);
        }
        mvc.perform(get("/api/v1/cart").session(a)).andExpect(jsonPath("$.version").value(2));
    }

    @Test void transactionFailureRollsBackDatabaseAndRetainsSavedSelections() throws Exception {
        var session = new MockHttpSession(); login(session,email); add(session,first,2,0);
        long userId = jdbc.queryForObject("SELECT id FROM users WHERE normalized_email=?",Long.class,email);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> carts.access(session,userId,cart -> {
            jdbc.update("UPDATE product_variants SET stock_quantity=0 WHERE id=?",first);
            cart.lines = java.util.List.of(); cart.version++;
            throw new IllegalStateException("Simulated checkout failure");
        })).hasMessageContaining("Simulated");
        assertThat(jdbc.queryForObject("SELECT stock_quantity FROM product_variants WHERE id=?",Integer.class,first)).isEqualTo(10);
        var restored = new MockHttpSession(); login(restored,email); expectCart(restored,first,2);
    }

    @Test void checkoutClearsSavedCartAtomicallyAndRetryDoesNotResurrectIt() throws Exception {
        var session = new MockHttpSession(); login(session,email); add(session,first,2,0);
        var quote = mvc.perform(get("/api/v1/checkout/quote").session(session)).andExpect(status().isOk()).andReturn();
        var value = json.readTree(quote.getResponse().getContentAsString());
        var request = new CheckoutRequest(value.path("token").asText(),value.path("cartVersion").asLong(),
                "Cart customer",email,"0901234567","12 Test Street", "Account cart test",PaymentMethod.COD);
        String key = UUID.randomUUID().toString();
        String body = json.writeValueAsString(request);
        var result = mvc.perform(post("/api/v1/orders").session(session).with(csrf()).contentType("application/json")
                .header("Idempotency-Key",key).content(body)).andExpect(status().isOk()).andReturn();
        String id = json.readTree(result.getResponse().getContentAsString()).path("order").path("id").asText();
        mvc.perform(post("/api/v1/orders").session(session).with(csrf()).contentType("application/json")
                .header("Idempotency-Key",key).content(body)).andExpect(status().isOk()).andExpect(jsonPath("$.order.id").value(id));
        var restored = new MockHttpSession(); login(restored,email);
        mvc.perform(get("/api/v1/cart").session(restored)).andExpect(jsonPath("$.lines").isEmpty());
        assertThat(jdbc.queryForObject("SELECT stock_quantity FROM product_variants WHERE id=?",Integer.class,first)).isEqualTo(8);
    }
}
