package iuh.fit.soleva;

import com.fasterxml.jackson.databind.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.core.model.SessionCart;
import iuh.fit.soleva.core.service.CartSessionService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import iuh.fit.soleva.core.service.OutboxService;
import static org.mockito.Mockito.*;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class StoreApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ProductRepository products;
    @Autowired ProductVariantRepository variants;
    @Autowired CouponRepository coupons;
    @Autowired StoreOrderRepository orders;
    @Autowired CouponRedemptionRepository redemptions;
    @Autowired EmailOutboxRepository emails;
    @Autowired NewsletterRepository newsletters;
    @Autowired ContactMessageRepository contacts;
    @MockitoSpyBean OutboxService outbox;
    Product product;
    ProductVariant variant;

    @BeforeEach void fixture() {
        product=new Product(); product.slug="shoe-"+UUID.randomUUID(); product.name="Giày kiểm thử"; product.price=new BigDecimal("1490000"); products.saveAndFlush(product);
        variant=new ProductVariant(); variant.product=product; variant.sku="SKU-"+UUID.randomUUID(); variant.color="Trắng"; variant.size="40"; variant.stockQuantity=10; variants.saveAndFlush(variant);
    }
    private JsonNode body(MvcResult result) throws Exception { return json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)); }
    private MockHttpSession customer() throws Exception {
        String email="test-"+UUID.randomUUID()+"@example.com";
        MockHttpSession session=new MockHttpSession();
        mvc.perform(post("/api/v1/auth/register").session(session).with(csrf()).contentType("application/json")
                .content(json.writeValueAsString(Map.of("fullName","Người kiểm thử","email",email,"password","password12345")))).andExpect(status().isCreated());
        mvc.perform(post("/api/v1/auth/login").session(session).with(csrf()).param("email",email).param("password","password12345")).andExpect(status().isOk());
        return session;
    }
    private JsonNode putItem(MockHttpSession session,int quantity,long version) throws Exception {
        return body(mvc.perform(put("/api/v1/cart/items/"+variant.id).session(session).with(csrf()).contentType("application/json")
                .content("{\"quantity\":"+quantity+",\"expectedCartVersion\":"+version+"}")).andExpect(status().isOk()).andReturn());
    }
    private String quote(MockHttpSession session) throws Exception {
        return body(mvc.perform(post("/api/v1/checkout/quote").session(session).with(csrf())).andExpect(status().isOk()).andReturn()).get("quoteToken").asText();
    }
    private String orderRequest(String token) throws Exception {
        return json.writeValueAsString(Map.of("quoteToken",token,"recipient","Người nhận","phone","0901234567","address","12 Nguyễn Huệ, TP.HCM","paymentMethod","COD"));
    }
    private ResultActions place(MockHttpSession session,String key,String request) throws Exception {
        return mvc.perform(post("/api/v1/orders").session(session).with(csrf()).header("Idempotency-Key",key).contentType("application/json").content(request));
    }
    private Coupon coupon(int limit) {
        Coupon c=new Coupon(); c.code=("C"+UUID.randomUUID().toString().replace("-","")).toUpperCase(Locale.ROOT); c.discountType="PERCENT"; c.discountValue=BigDecimal.TEN;
        c.maximumDiscount=new BigDecimal("200000"); c.minimumSubtotal=new BigDecimal("500000");
        c.startsAt=Instant.now().minusSeconds(60); c.expiresAt=Instant.now().plusSeconds(3600); c.usageLimit=limit; c.perUserLimit=1;
        return coupons.saveAndFlush(c);
    }
    private JsonNode apply(MockHttpSession s,Coupon c,long version) throws Exception {
        return body(mvc.perform(put("/api/v1/cart/coupon").session(s).with(csrf()).contentType("application/json")
                .content(json.writeValueAsString(Map.of("code",c.code,"expectedCartVersion",version)))).andExpect(status().isOk()).andReturn());
    }

    @Test void actualCsrfTokenWorksAndMissingTokenIsRejected() throws Exception {
        MockHttpSession s=new MockHttpSession();
        mvc.perform(put("/api/v1/cart/items/"+variant.id).session(s).contentType("application/json").content("{\"quantity\":1,\"expectedCartVersion\":0}")).andExpect(status().isForbidden());
        JsonNode csrf=body(mvc.perform(get("/api/v1/auth/csrf").session(s)).andExpect(status().isOk()).andReturn());
        mvc.perform(put("/api/v1/cart/items/"+variant.id).session(s).header(csrf.get("headerName").asText(),csrf.get("token").asText())
                .contentType("application/json").content("{\"quantity\":1,\"expectedCartVersion\":0}")).andExpect(status().isOk());
    }
    @Test void sessionsRemainIndependentAndOldVersionsConflict() throws Exception {
        MockHttpSession first=new MockHttpSession(),second=new MockHttpSession();
        putItem(first,2,0); putItem(first,3,1);
        mvc.perform(get("/api/v1/cart").session(first)).andExpect(jsonPath("$.count").value(3)).andExpect(jsonPath("$.items.length()").value(1));
        mvc.perform(get("/api/v1/cart").session(second)).andExpect(jsonPath("$.count").value(0));
        mvc.perform(put("/api/v1/cart/items/"+variant.id).session(first).with(csrf()).contentType("application/json")
                .content("{\"quantity\":9,\"expectedCartVersion\":0}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CART_VERSION_CONFLICT"));
    }
    @Test void rejectsFractionsUnknownFieldsInvalidQuantitiesAndUnavailableStock() throws Exception {
        for(String payload:List.of("{\"quantity\":0,\"expectedCartVersion\":0}","{\"quantity\":1.5,\"expectedCartVersion\":0}","{\"quantity\":1,\"expectedCartVersion\":0,\"price\":1}")) {
            mvc.perform(put("/api/v1/cart/items/"+variant.id).with(csrf()).contentType("application/json").content(payload)).andExpect(status().isBadRequest());
        }
        mvc.perform(put("/api/v1/cart/items/"+variant.id).with(csrf()).contentType("application/json").content("{\"quantity\":11,\"expectedCartVersion\":0}"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
    }
    @Test void cartSurvivesLoginSessionRotationAndGuestWishlistMerges() throws Exception {
        MockHttpSession s=new MockHttpSession(); putItem(s,1,0);
        mvc.perform(put("/api/v1/wishlist/"+product.id).session(s).with(csrf())).andExpect(status().isOk());
        String email="merge-"+UUID.randomUUID()+"@example.com";
        mvc.perform(post("/api/v1/auth/register").session(s).with(csrf()).contentType("application/json").content(json.writeValueAsString(Map.of("fullName","Test","email",email,"password","password12345")))).andExpect(status().isCreated());
        String oldId=s.getId();
        mvc.perform(post("/api/v1/auth/login").session(s).with(csrf()).param("email",email).param("password","password12345")).andExpect(status().isOk());
        assertNotEquals(oldId,s.getId());
        mvc.perform(get("/api/v1/cart").session(s)).andExpect(jsonPath("$.count").value(1));
        mvc.perform(put("/api/v1/me/wishlist/"+product.id).session(s).with(csrf())).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/v1/me/wishlist").session(s)).andExpect(jsonPath("$[0].id").value(product.id.toString()));
        mvc.perform(post("/api/v1/auth/logout").session(s).with(csrf())).andExpect(status().isNoContent());
        assertTrue(s.isInvalid());
    }
    @Test void orderUsesSamePricingAndIdempotentRetryDoesNotClearNewCartItems() throws Exception {
        MockHttpSession s=customer(); putItem(s,1,0); Coupon c=coupon(5);
        JsonNode cart=apply(s,c,1); assertEquals("149000",cart.at("/totals/discountAmount").asText());
        String request=orderRequest(quote(s)), key=UUID.randomUUID().toString();
        JsonNode order=body(place(s,key,request).andExpect(status().isOk()).andReturn());
        assertEquals(cart.get("totals"),order.get("totals"));
        assertEquals(9,variants.findById(variant.id).orElseThrow().stockQuantity);
        assertEquals(1,coupons.findById(c.id).orElseThrow().usedCount);
        mvc.perform(get("/api/v1/cart").session(s)).andExpect(jsonPath("$.count").value(0));
        putItem(s,2,3);
        JsonNode replay=body(place(s,key,request).andExpect(status().isOk()).andReturn());
        assertEquals(order.get("id"),replay.get("id"));
        mvc.perform(get("/api/v1/cart").session(s)).andExpect(jsonPath("$.count").value(2));
        assertEquals(9,variants.findById(variant.id).orElseThrow().stockQuantity);
        place(s,key,request.replace("Người nhận","Khách khác")).andExpect(status().isConflict());
        MockHttpSession other=customer();
        mvc.perform(get("/api/v1/me/orders/"+order.get("id").asText()).session(other)).andExpect(status().isNotFound());
    }
    @Test void priceChangesRequireNewQuoteAndFailurePreservesCartAndStock() throws Exception {
        MockHttpSession s=customer(); putItem(s,1,0); String request=orderRequest(quote(s));
        Product changed=products.findById(product.id).orElseThrow(); changed.price=new BigDecimal("1590000"); products.saveAndFlush(changed);
        place(s,UUID.randomUUID().toString(),request).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("QUOTE_CHANGED"));
        assertEquals(10,variants.findById(variant.id).orElseThrow().stockQuantity);
        mvc.perform(get("/api/v1/cart").session(s)).andExpect(jsonPath("$.count").value(1));
    }
    @Test void stockAndLifecycleAreReadAgainWhenCartIsFetched() throws Exception {
        MockHttpSession s=new MockHttpSession(); putItem(s,2,0);
        ProductVariant changed=variants.findById(variant.id).orElseThrow(); changed.stockQuantity=1; variants.saveAndFlush(changed);
        mvc.perform(get("/api/v1/cart").session(s)).andExpect(jsonPath("$.items[0].availability").value("INSUFFICIENT_STOCK")).andExpect(jsonPath("$.checkoutAllowed").value(false));
        Product p=products.findById(product.id).orElseThrow(); p.active=false; products.saveAndFlush(p);
        mvc.perform(get("/api/v1/cart").session(s)).andExpect(jsonPath("$.items[0].availability").value("INACTIVE"));
    }
    @Test void expiredCouponIsReportedAndPerUserLimitAppliesAfterOrder() throws Exception {
        MockHttpSession s=customer(); putItem(s,1,0); Coupon c=coupon(10); apply(s,c,1);
        place(s,UUID.randomUUID().toString(),orderRequest(quote(s))).andExpect(status().isOk()); putItem(s,1,3);
        mvc.perform(put("/api/v1/cart/coupon").session(s).with(csrf()).contentType("application/json").content(json.writeValueAsString(Map.of("code",c.code,"expectedCartVersion",4))))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("COUPON_USER_LIMIT"));
        c=coupons.findById(c.id).orElseThrow(); c.expiresAt=Instant.now().minusSeconds(1); coupons.saveAndFlush(c);
        MockHttpSession guest=new MockHttpSession(); putItem(guest,1,0);
        mvc.perform(put("/api/v1/cart/coupon").session(guest).with(csrf()).contentType("application/json").content(json.writeValueAsString(Map.of("code",c.code,"expectedCartVersion",1))))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("COUPON_EXPIRED"));
    }
    @Test void finalCouponUsageCannotBeRedeemedByTwoCustomers() throws Exception {
        MockHttpSession a=customer(),b=customer(); Coupon c=coupon(1);
        putItem(a,1,0); putItem(b,1,0); apply(a,c,1); apply(b,c,1);
        String ra=orderRequest(quote(a)),rb=orderRequest(quote(b));
        List<Integer> statuses;
        try(ExecutorService pool=Executors.newFixedThreadPool(2)) {
            CyclicBarrier barrier=new CyclicBarrier(2);
            Future<Integer> first=pool.submit(() -> { barrier.await(5,TimeUnit.SECONDS); return place(a,UUID.randomUUID().toString(),ra).andReturn().getResponse().getStatus(); });
            Future<Integer> second=pool.submit(() -> { barrier.await(5,TimeUnit.SECONDS); return place(b,UUID.randomUUID().toString(),rb).andReturn().getResponse().getStatus(); });
            statuses=List.of(first.get(15,TimeUnit.SECONDS),second.get(15,TimeUnit.SECONDS));
        }
        assertEquals(1,statuses.stream().filter(status -> status==200).count(),statuses.toString());
        assertEquals(1,coupons.findById(c.id).orElseThrow().usedCount);
        assertEquals(9,variants.findById(variant.id).orElseThrow().stockQuantity);
    }
    @Test void cannotOversellLastPair() throws Exception {
        ProductVariant v=variants.findById(variant.id).orElseThrow(); v.stockQuantity=1; variants.saveAndFlush(v);
        MockHttpSession a=customer(),b=customer(); putItem(a,1,0); putItem(b,1,0);
        String ra=orderRequest(quote(a)),rb=orderRequest(quote(b));
        place(a,UUID.randomUUID().toString(),ra).andExpect(status().isOk());
        place(b,UUID.randomUUID().toString(),rb).andExpect(status().isConflict());
        assertEquals(0,variants.findById(variant.id).orElseThrow().stockQuantity);
    }
    @Test void newsletterDuplicateTokenReplayAndUnsubscribe() throws Exception {
        String email="news-"+UUID.randomUUID()+"@example.com";
        String request=json.writeValueAsString(Map.of("email",email,"consent",true));
        for(int i=0;i<2;i++) mvc.perform(post("/api/v1/newsletter/subscriptions").with(csrf()).contentType("application/json").content(request)).andExpect(status().isOk());
        var outgoing=emails.findAll().stream().filter(e -> e.recipient.equals(email)).toList(); assertEquals(1,outgoing.size());
        String token=outgoing.getFirst().body.split("token=")[1].split("\\s")[0];
        mvc.perform(get("/api/v1/newsletter/confirm").param("token",token)).andExpect(status().isOk());
        assertEquals("PENDING",newsletters.findByNormalizedEmail(email).orElseThrow().status);
        mvc.perform(post("/api/v1/newsletter/confirm").with(csrf()).contentType("application/json").content(json.writeValueAsString(Map.of("token",token)))).andExpect(status().isOk());
        mvc.perform(post("/api/v1/newsletter/confirm").with(csrf()).contentType("application/json").content(json.writeValueAsString(Map.of("token",token)))).andExpect(status().isBadRequest());
        String unsubscribe=emails.findAll().stream().filter(e -> e.recipient.equals(email) && e.subject.startsWith("Đã xác nhận")).findFirst().orElseThrow().body.split("token=")[1];
        mvc.perform(post("/api/v1/newsletter/unsubscribe").with(csrf()).contentType("application/json").content(json.writeValueAsString(Map.of("token",unsubscribe)))).andExpect(status().isOk());
        assertEquals("UNSUBSCRIBED",newsletters.findByNormalizedEmail(email).orElseThrow().status);
    }
    @Test void contactsAreStoredAndPrivateAdminEndpointsAreProtected() throws Exception {
        long before=contacts.count();
        mvc.perform(post("/api/v1/contact-messages").with(csrf()).contentType("application/json")
                .content("{\"fullName\":\"Khách\",\"email\":\"contact@example.com\",\"subject\":\"Đổi size\",\"message\":\"Tư vấn giúp mình\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("NEW"));
        assertEquals(before+1,contacts.count());
        mvc.perform(get("/api/v1/admin/coupons")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/contact-messages").session(customer())).andExpect(status().isForbidden());
    }
    @Test void transactionFailureRollsBackOrderStockRedemptionAndPreservesCart() throws Exception {
        MockHttpSession s=customer(); putItem(s,1,0); Coupon c=coupon(10); apply(s,c,1);
        String request=orderRequest(quote(s)); long before=orders.count();
        OutboxService target=org.springframework.test.util.AopTestUtils.getUltimateTargetObject(outbox);
        doThrow(new IllegalStateException("Injected outbox write failure")).when(target).enqueue(anyString(),anyString(),anyString());
        assertThrows(jakarta.servlet.ServletException.class,() -> place(s,UUID.randomUUID().toString(),request).andReturn());
        assertEquals(before,orders.count());
        assertEquals(10,variants.findById(variant.id).orElseThrow().stockQuantity);
        assertEquals(0,coupons.findById(c.id).orElseThrow().usedCount);
        mvc.perform(get("/api/v1/cart").session(s)).andExpect(jsonPath("$.count").value(1)).andExpect(jsonPath("$.cartVersion").value(2));
    }
}
