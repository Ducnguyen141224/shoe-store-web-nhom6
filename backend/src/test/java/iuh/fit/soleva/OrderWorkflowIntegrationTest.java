package iuh.fit.soleva;

import iuh.fit.soleva.core.dto.CheckoutRequest;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.model.*;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import iuh.fit.soleva.core.service.*;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import iuh.fit.soleva.presentation.controller.OrderSessionController;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.*;
import java.util.concurrent.*;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Runs only against an explicitly supplied, disposable MariaDB database. */
@SpringBootTest(properties={"soleva.orders.scheduling=false","spring.flyway.enabled=false",
        "app.ai.history.enabled=false",
        "spring.ai.model.chat=none","spring.ai.model.embedding=none",
        "spring.ai.model.audio.speech=none","spring.ai.model.audio.transcription=none",
        "spring.ai.model.image=none","spring.ai.model.moderation=none",
        "spring.datasource.hikari.connection-init-sql=SET time_zone = '+00:00'",
        "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named="soleva.test.url",matches="jdbc:mariadb:.*")
class OrderWorkflowIntegrationTest {
    // Checkout integration never calls an external model or consumes provider quota.
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    org.springframework.ai.chat.model.ChatModel chatModel;
    @org.springframework.test.context.bean.override.mockito.MockitoBean(name="aiHttpClientCustomizer")
    org.springframework.boot.web.client.RestClientCustomizer aiHttpClientCustomizer;
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",() -> System.getProperty("soleva.test.url"));
        registry.add("spring.datasource.username",() -> System.getProperty("soleva.test.user","root"));
        registry.add("spring.datasource.password",() -> System.getProperty("soleva.test.password",System.getenv().getOrDefault("SOLEVA_TEST_PASSWORD","")));
    }
    @Autowired OrderWorkflowService workflow;
    @Autowired CheckoutPricingService pricing;
    @Autowired CheckoutDataRepository data;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder passwords;
    @Autowired PaymentService payments;
    @Autowired CouponService coupons;
    @Autowired AssistantOrderService assistantOrders;
    @Autowired AssistantService assistant;
    @Autowired iuh.fit.soleva.core.repository.AssistantMemoryRepository assistantMemory;
    @Autowired iuh.fit.soleva.core.repository.AssistantDraftRepository assistantDrafts;

    long buyer, other, admin, variant;

    @Test void qrDeadlineMatchesDatabaseUtcAndOwnerApi() throws Exception {
        var c=cart(buyer,1); var order=workflow.create(buyer,c,request(c,PaymentMethod.BANK_QR),"qr-clock-test-001");
        var p=payments.getPaymentByOrderId(id(order));
        var row=data.one("SELECT due_at FROM payments WHERE id=?",p.getId());
        assertThat(row.get("due_at")).isInstanceOf(java.time.LocalDateTime.class).isEqualTo(p.getDueAt());
        long seconds=java.time.Duration.between(java.time.LocalDateTime.now(java.time.ZoneOffset.UTC),p.getDueAt()).getSeconds();
        assertThat(seconds).isBetween(890L,900L);
        var owner=new AccountPrincipal(buyer,"buyer@example.invalid","unused","CUSTOMER","ACTIVE",0);
        var response=mvc.perform(get("/api/v1/me/orders/"+id(order)).with(user(owner))).andExpect(status().isOk()).andReturn();
        String deadline=json.readTree(response.getResponse().getContentAsString()).path("payment").path("due_at").asText();
        assertThat(java.time.LocalDateTime.parse(deadline)).isEqualTo(p.getDueAt());
        var stored=data.one("SELECT ordered_at FROM orders WHERE id=?",id(order));
        var ordered=json.readTree(response.getResponse().getContentAsString()).path("order").path("orderedAt").asText();
        assertThat(java.time.OffsetDateTime.parse(ordered).toLocalDateTime()).isEqualTo(stored.get("ordered_at"));
    }

    iuh.fit.soleva.core.dto.ConfirmPaymentRequest receipt(iuh.fit.soleva.core.dto.PaymentResponse p,String reference) {
        return iuh.fit.soleva.core.dto.ConfirmPaymentRequest.builder().amount(p.getAmount()).version(p.getVersion())
            .expectedReference(p.getReference()).reference(reference).confirmedBy(admin).build();
    }
    @Test void paidReceiptRetryIsIdempotentAndRefundPendingCannotBecomePaid() {
        var c=cart(buyer,1); var order=workflow.create(buyer,c,request(c,PaymentMethod.COD),"payment-retry-test");
        var p=payments.getPaymentByOrderId(id(order)); var r=receipt(p,"RECEIPT-RETRY");
        payments.confirmPayment(p.getId(),r); payments.confirmPayment(p.getId(),r);
        assertThat(count("payment_events")).isEqualTo(1);
        workflow.cancel(id(order),buyer,false,"Hủy đơn thử",order.order().getVersion());
        assertThatThrownBy(()->payments.confirmPayment(p.getId(),r)).isInstanceOf(iuh.fit.soleva.presentation.exception.InvalidPaymentStateException.class);
        assertThat(payments.getPaymentByOrderId(id(order)).getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
    }
    @Test void lateQrReceiptCreatesRefundWithoutReopeningOrderOrTakingStock() {
        var c=cart(buyer,1); var order=workflow.create(buyer,c,request(c,PaymentMethod.BANK_QR),"late-receipt-test");
        workflow.cancel(id(order),buyer,false,"Hủy trước nhận tiền",order.order().getVersion());
        var p=payments.getPaymentByOrderId(id(order)); var r=receipt(p,"LATE-RECEIPT-TEST");
        payments.recordLateReceipt(p.getId(),r); payments.recordLateReceipt(p.getId(),r);
        assertThat(stock()).isEqualTo(10); assertThat(count("refunds")).isEqualTo(1);
        assertThat(workflow.detail(id(order),buyer,false).order().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(payments.getPaymentByOrderId(id(order)).getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
        long refund=((Number)data.one("SELECT id FROM refunds WHERE payment_id=?",p.getId()).get("id")).longValue();
        long bankVersion=provideRefundAccount(refund);
        payments.confirmRefund(refund,admin,"LATE-REFUND-DONE",bankVersion);
        payments.confirmRefund(refund,admin,"LATE-REFUND-DONE",bankVersion);
        assertThat(payments.getPaymentByOrderId(id(order)).getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(count("payment_events")).isEqualTo(2);
    }
    @Test void customerMayReadOwnPaymentButCannotReadOrConfirmAnotherPayment() throws Exception {
        var c=cart(buyer,1); var order=workflow.create(buyer,c,request(c,PaymentMethod.COD),"payment-owner-test");
        var owner=new AccountPrincipal(buyer,"buyer@example.invalid","unused","CUSTOMER","ACTIVE",0);
        var stranger=new AccountPrincipal(other,"other@example.invalid","unused","CUSTOMER","ACTIVE",0);
        mvc.perform(get("/api/v1/payments/order/"+id(order)).with(user(owner))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/payments/order/"+id(order)).with(user(stranger))).andExpect(status().isNotFound());
        long p=payments.getPaymentByOrderId(id(order)).getId();
        mvc.perform(post("/api/v1/payments/"+p+"/confirm").with(user(owner)).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
    }
    @Test void cancelledRefundAlreadyReservesEntirePaidAmount() {
        var c=cart(buyer,1); var order=workflow.create(buyer,c,request(c,PaymentMethod.COD),"refund-cap-test");
        var p=payments.getPaymentByOrderId(id(order)); payments.confirmPayment(p.getId(),receipt(p,"REFUND-CAP-RECEIPT"));
        workflow.cancel(id(order),buyer,false,"Hủy đơn",order.order().getVersion());
        var request=iuh.fit.soleva.core.dto.CreateRefundRequest.builder().paymentId(p.getId()).operationKey("extra-refund-key").amount(BigDecimal.ONE).build();
        assertThatThrownBy(()->payments.requestRefund(request,admin)).isInstanceOf(iuh.fit.soleva.presentation.exception.InvalidPaymentStateException.class);
        assertThat(count("refunds")).isEqualTo(1);
    }
    @Test void unavailableCartLineCanBeRemovedAndGuestWishlistMergesAtLogin() throws Exception {
        var session=new MockHttpSession();
        mvc.perform(put("/api/v1/cart/items/"+variant).session(session).with(csrf()).contentType("application/json").content("{\"quantity\":1,\"expectedCartVersion\":0}")).andExpect(status().isOk());
        long product=((Number)data.one("SELECT product_id FROM product_variants WHERE id=?",variant).get("product_id")).longValue();
        mvc.perform(put("/api/v1/wishlist/"+product).session(session).with(csrf())).andExpect(status().isOk());
        data.update("UPDATE product_variants SET active=0 WHERE id=?",variant);
        mvc.perform(get("/api/v1/cart/detail").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.checkoutAllowed").value(false));
        mvc.perform(delete("/api/v1/cart/items/"+variant+"?expectedCartVersion=1").session(session).with(csrf())).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/login").session(session).with(csrf()).contentType("application/json")
            .content("{\"email\":\"buyer@example.invalid\",\"password\":\"test-password-only\"}")).andExpect(status().isOk());
        assertThat(((Number)data.one("SELECT COUNT(*) n FROM wishlist_items WHERE user_id=?",buyer).get("n")).intValue()).isEqualTo(1);
    }

    @Test void thanhPaymentServiceCanConfirmAndRefundDucOrder() {
        var c=cart(buyer,1);
        var order=workflow.create(buyer,c,request(c,PaymentMethod.BANK_QR),"integrated-pay-key");
        long id=Long.parseLong(order.order().getId());
        var payment=payments.getPaymentByOrderId(id);
        payments.confirmPayment(payment.getId(),iuh.fit.soleva.core.dto.ConfirmPaymentRequest.builder()
            .reference("TEST-RECEIPT").amount(payment.getAmount()).expectedReference(payment.getReference()).version(payment.getVersion()).confirmedBy(admin).build());
        var paid=workflow.detail(id,buyer,false);
        assertThat(paid.payment().get("status")).isEqualTo("PAID");
        assertThat(paid.order().getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        var cancelled=workflow.cancel(id,admin,true,"Hủy đơn kiểm thử",paid.order().getVersion());
        assertThat(cancelled.payment().get("status")).isEqualTo("REFUND_PENDING");
        long refund=((Number)data.one("SELECT id FROM refunds WHERE payment_id=?",payment.getId()).get("id")).longValue();
        payments.confirmRefund(refund,admin,"TEST-REFUND",provideRefundAccount(refund));
        assertThat(workflow.detail(id,buyer,false).payment().get("status")).isEqualTo("REFUNDED");
    }

    @Test void nhutNamCouponCrudFeedsDucQuote() {
        coupons.save(null,new iuh.fit.soleva.core.dto.StoreDtos.CouponRequest("MERGE10","PERCENT",new BigDecimal("10"),null,
            BigDecimal.ZERO,java.time.Instant.now().minusSeconds(60),java.time.Instant.now().plusSeconds(3600),100,1,true,0L));
        var c=new CheckoutCart(); c.lines=List.of(new CheckoutCart.Line(variant,1)); c.couponCode="MERGE10";
        var quote=pricing.calculate(c,buyer,false);
        assertThat(quote.discountAmount()).isEqualByComparingTo("149000");
    }

    @Test void perLineCartApiAndCheckoutUseSameSessionCart() throws Exception {
        var session=new MockHttpSession();
        mvc.perform(put("/api/v1/cart/items/"+variant).session(session).with(csrf()).contentType("application/json")
            .content("{\"quantity\":2,\"expectedCartVersion\":0}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        var principal=new AccountPrincipal(buyer,"buyer@example.invalid","unused","CUSTOMER","ACTIVE",0);
        mvc.perform(get("/api/v1/checkout/quote").session(session).with(user(principal)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.subtotal").value("2980000"));
        mvc.perform(get("/api/v1/cart/detail").session(session))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalQuantity").value(2))
            .andExpect(jsonPath("$.lines[0].variantId").value(String.valueOf(variant)));
        mvc.perform(get("/api/v1/payments/order/1").with(user(principal)))
            .andExpect(status().isNotFound());
    }

    @BeforeEach
    void reset() {
        // The test database must be disposable: no real customer data.
        try {
            String script=new org.springframework.core.io.ClassPathResource("db/migration/V7__assistant_memory_and_order_drafts.sql")
                    .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
            for (String sql:script.split(";")) if (!sql.isBlank()) data.update(sql);
        } catch (java.io.IOException error) { throw new IllegalStateException(error); }
        for (String table : List.of("after_sales_events", "after_sales_requests", "exchange_events", "exchange_requests",
                "account_carts", "assistant_history_outbox", "assistant_chat_accounts")) {
            if (data.one("SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name=?", table) != null)
                data.update("DELETE FROM " + table);
        }
        for (String table : List.of("assistant_order_drafts","assistant_conversations","reviews","refunds","payment_events","payments","coupon_redemptions",
                "order_requests","order_status_history","inventory_movements","order_items","orders",
                "email_outbox","audit_logs","wishlist_items","external_identities","password_action_tokens","users","coupons"))
            data.update("DELETE FROM " + table);
        data.update("UPDATE product_variants SET stock_quantity=10,active=1");
        data.update("UPDATE products SET price=1490000,compare_at_price=NULL,lifecycle_status='ACTIVE'");
        buyer = createUser("buyer@example.invalid",1);
        other = createUser("other@example.invalid",1);
        admin = createUser("admin@example.invalid",2);
        variant = ((Number)data.one("SELECT MIN(id) id FROM product_variants").get("id")).longValue();
    }
    long createUser(String email, int role) {
        data.update("INSERT INTO users(role_id,full_name,email,normalized_email,password_hash) VALUES(?,?,?,?,?)",
                role,"Integration test",email,email,passwords.encode("test-password-only"));
        return ((Number)data.one("SELECT id FROM users WHERE normalized_email=?",email).get("id")).longValue();
    }
    CheckoutCart cart(long user, int quantity) {
        var cart = new CheckoutCart();
        cart.lines = List.of(new CheckoutCart.Line(variant,quantity));
        cart.quote = pricing.calculate(cart,user,false);
        return cart;
    }
    CheckoutRequest request(CheckoutCart cart, PaymentMethod method) {
        return new CheckoutRequest(cart.quote.token(),cart.version,"Nguyễn Văn Đức","buyer@example.invalid",
                "0912345678","12 Nguyễn Văn Bảo, TP Hồ Chí Minh","",method);
    }
    long id(OrderWorkflowService.OrderView view) { return Long.parseLong(view.order().getId()); }
    int stock() { return ((Number)data.one("SELECT stock_quantity n FROM product_variants WHERE id=?",variant).get("n")).intValue(); }
    long count(String table) { return ((Number)data.one("SELECT COUNT(*) n FROM " + table).get("n")).longValue(); }
    long provideRefundAccount(long refund) {
        long version=((Number)data.one("SELECT version FROM refunds WHERE id=?",refund).get("version")).longValue();
        return payments.updateRefundBankAccount(refund,buyer,new iuh.fit.soleva.core.dto.RefundBankAccountDtos.Input("Ngân hàng kiểm thử","0000123456","KHACH KIEM THU",version)).getVersion();
    }

    iuh.fit.soleva.core.dto.AssistantOrderRequest assistantSelection() {
        var row=data.variant(variant,false);
        var product=new iuh.fit.soleva.core.dto.AssistantCartProposal(((Number)row.get("product_id")).longValue(),variant,
                (String)row.get("name"),(String)row.get("color_name"),(String)row.get("size_label"),1,(java.math.BigDecimal)row.get("price"));
        var selection=new iuh.fit.soleva.core.dto.AssistantOrderSelection(UUID.randomUUID().toString(),product);
        var snapshot=assistantMemory.load(buyer,false);
        assistantMemory.save(buyer,snapshot.revision(),new AssistantConversation(List.of(),List.of(),selection,null));
        return new iuh.fit.soleva.core.dto.AssistantOrderRequest(UUID.fromString(selection.id()),"Nguyễn Văn Đức","buyer@example.invalid",
                "0912345678","12 Nguyễn Văn Bảo, TP Hồ Chí Minh","Giao giờ hành chính","");
    }

    @Test void assistantDraftIsNotAnOrderAndConfirmationIsDurableAndOwnerBound() {
        var request=assistantSelection();
        var draft=assistantOrders.prepare(buyer,request);
        assertThat(draft.status()).isEqualTo("PREPARED");
        assertThat(count("orders")).isZero(); assertThat(stock()).isEqualTo(10);
        assertThat(assistantOrders.current(other)).isNull();
        assertThatThrownBy(() -> assistantOrders.confirm(other,draft.id())).isInstanceOf(OrderNotFoundException.class);
        var first=assistantOrders.confirm(buyer,draft.id());
        var retry=assistantOrders.confirm(buyer,draft.id());
        assertThat(first.status()).isEqualTo("CONFIRMED");
        assertThat(retry.orderId()).isEqualTo(first.orderId());
        assertThat(count("orders")).isEqualTo(1); assertThat(stock()).isEqualTo(9);
        assertThat(count("email_outbox")).isEqualTo(1);
        assertThat(assistantOrders.current(buyer).orderId()).isEqualTo(first.orderId());
        assertThatThrownBy(() -> assistantOrders.prepare(buyer,request)).isInstanceOf(OrderConflictException.class);
        assistant.reset(buyer);
        assertThat(assistant.conversation(buyer).messages()).isEmpty();
        assertThat(assistantOrders.confirm(buyer,draft.id()).orderId()).isEqualTo(first.orderId());
    }

    @Test void assistantConcurrentConfirmCreatesExactlyOneOrder() throws Exception {
        var draft=assistantOrders.prepare(buyer,assistantSelection());
        var start=new CountDownLatch(1);
        try (var pool=Executors.newVirtualThreadPerTaskExecutor()) {
            var a=pool.submit(() -> { start.await(); return assistantOrders.confirm(buyer,draft.id()).orderId(); });
            var b=pool.submit(() -> { start.await(); return assistantOrders.confirm(buyer,draft.id()).orderId(); });
            start.countDown();
            assertThat(a.get(20,TimeUnit.SECONDS)).isEqualTo(b.get(20,TimeUnit.SECONDS));
        }
        assertThat(count("orders")).isEqualTo(1); assertThat(stock()).isEqualTo(9);
    }

    @Test void assistantHttpConfirmationUsesPrincipalAndExplicitReviewedDraft() throws Exception {
        var request=assistantSelection();
        var principal=new AccountPrincipal(buyer,"buyer@example.invalid","unused","CUSTOMER","ACTIVE",0);
        var stranger=new AccountPrincipal(other,"other@example.invalid","unused","CUSTOMER","ACTIVE",0);
        var prepared=mvc.perform(post("/api/v1/assistant/orders/draft").with(user(principal)).with(csrf())
                .contentType("application/json").content(json.writeValueAsString(request)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PREPARED")).andReturn();
        String id=json.readTree(prepared.getResponse().getContentAsString()).path("id").asText();
        assertThat(count("orders")).isZero();
        mvc.perform(post("/api/v1/assistant/orders/"+id+"/confirm").with(user(stranger)).with(csrf())
                .contentType("application/json").content("{\"confirmed\":true}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/assistant/orders/"+id+"/confirm").with(user(principal)).with(csrf())
                .contentType("application/json").content("{\"confirmed\":false}"))
                .andExpect(status().isBadRequest());
        assertThat(count("orders")).isZero();
        mvc.perform(post("/api/v1/assistant/orders/"+id+"/confirm").with(user(principal)).with(csrf())
                .contentType("application/json").content("{\"confirmed\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.orderCode").isNotEmpty());
        assertThat(count("orders")).isEqualTo(1);
    }

    @Test void assistantPriceChangeRequiresAnotherQuoteAndDoesNotTakeStock() {
        var draft=assistantOrders.prepare(buyer,assistantSelection());
        data.update("UPDATE products SET price=1600000 WHERE id=(SELECT product_id FROM product_variants WHERE id=?)",variant);
        assertThatThrownBy(() -> assistantOrders.confirm(buyer,draft.id())).isInstanceOf(OrderConflictException.class);
        assertThat(count("orders")).isZero(); assertThat(stock()).isEqualTo(10);
        assertThat(assistantDrafts.load(draft.id(),buyer,false).orderId()).isNull();
    }

    @Test void assistantExpiredAndSupersededDraftsCannotBeConfirmed() {
        var selection=assistantSelection();
        var older=assistantOrders.prepare(buyer,selection);
        var newer=assistantOrders.prepare(buyer,selection);
        assertThatThrownBy(() -> assistantOrders.confirm(buyer,older.id())).isInstanceOf(OrderConflictException.class);
        data.update("UPDATE assistant_order_drafts SET payload_json=JSON_SET(payload_json,'$.quote.expiresAt','2000-01-01T00:00:00Z') WHERE id=?",newer.id());
        assertThatThrownBy(() -> assistantOrders.confirm(buyer,newer.id())).isInstanceOf(OrderConflictException.class);
        assertThat(assistantOrders.current(buyer).status()).isEqualTo("EXPIRED");
        assertThat(count("orders")).isZero(); assertThat(stock()).isEqualTo(10);
    }

    @Test void assistantOrderAndDraftCompletionRollbackTogether() {
        var draft=assistantOrders.prepare(buyer,assistantSelection());
        long revision=assistantMemory.load(buyer,false).revision();
        data.update("CREATE TRIGGER test_assistant_outbox_failure BEFORE INSERT ON email_outbox FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test rollback'");
        try {
            assertThatThrownBy(() -> assistantOrders.confirm(buyer,draft.id())).isInstanceOf(RuntimeException.class);
            assertThat(count("orders")).isZero(); assertThat(stock()).isEqualTo(10);
            assertThat(assistantDrafts.load(draft.id(),buyer,false).orderId()).isNull();
            assertThat(assistantMemory.load(buyer,false).revision()).isEqualTo(revision);
        } finally { data.update("DROP TRIGGER test_assistant_outbox_failure"); }
        assertThat(assistantOrders.confirm(buyer,draft.id()).status()).isEqualTo("CONFIRMED");
    }

    @Test void assistantMemoryRestoresRankAndRejectsLostUpdatesAcrossAccounts() {
        var product=new iuh.fit.soleva.core.dto.AssistantProduct(5L,"Đôi đầu tiên","doi-dau",java.math.BigDecimal.TEN,List.of());
        var snapshot=assistantMemory.load(buyer,false);
        var state=new AssistantConversation(List.of(new AssistantConversation.Entry("saved","user","Tôi thích màu đen",List.of(),null,null)),List.of(product),null,null);
        assistantMemory.save(buyer,snapshot.revision(),state);
        assertThat(assistant.conversation(buyer).latestProducts().getFirst().id()).isEqualTo(5L);
        assertThat(assistant.conversation(buyer).messages().getFirst().content()).isEqualTo("Tôi thích màu đen");
        assertThat(assistant.conversation(other).messages()).isEmpty();
        assertThatThrownBy(() -> assistantMemory.save(buyer,snapshot.revision(),AssistantConversation.empty()))
                .isInstanceOf(OrderConflictException.class);
        assertThat(assistant.conversation(buyer).messages()).hasSize(1);
    }

    @Test void checkoutRetryAndOwnership() {
        var cart=cart(buyer,2);
        var request=request(cart,PaymentMethod.COD);
        var first=workflow.create(buyer,cart,request,"retry-key-0001");
        var again=workflow.create(buyer,cart,request,"retry-key-0001");
        assertThat(again.order().getId()).isEqualTo(first.order().getId());
        assertThat(count("orders")).isEqualTo(1);
        assertThat(count("email_outbox")).isEqualTo(1);
        assertThat(stock()).isEqualTo(8);
        assertThat(first.order().getItems().getFirst().getProductName()).isNotBlank();
        assertThatThrownBy(() -> workflow.detail(id(first),other,false)).isInstanceOf(OrderNotFoundException.class);
        assertThatThrownBy(() -> workflow.create(buyer,cart,request,"different-key-0001"))
                .isInstanceOf(OrderConflictException.class);
        var changed=new CheckoutRequest(request.quoteToken(),request.cartVersion(),"Different name",request.recipientEmail(),
                request.recipientPhone(),request.shippingAddress(),"",request.paymentMethod());
        assertThatThrownBy(() -> workflow.create(buyer,cart,changed,"retry-key-0001")).isInstanceOf(OrderConflictException.class);
    }

    @Test void changedPriceAndEmptyCartDoNotCreateOrders() {
        var cart=cart(buyer,1);
        data.update("UPDATE products SET price=1500000 WHERE id=(SELECT product_id FROM product_variants WHERE id=?)",variant);
        assertThatThrownBy(() -> workflow.create(buyer,cart,request(cart,PaymentMethod.COD),"price-key-0001"))
                .isInstanceOf(OrderConflictException.class).hasMessageContaining("Giá");
        assertThatThrownBy(() -> pricing.calculate(new CheckoutCart(),buyer,false)).isInstanceOf(OrderConflictException.class);
        assertThat(count("orders")).isZero();
        assertThat(stock()).isEqualTo(10);
    }

    @Test void outboxFailureRollsBackJpaAndJdbcTogether() {
        var cart=cart(buyer,2);
        data.update("CREATE TRIGGER test_outbox_failure BEFORE INSERT ON email_outbox FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test rollback'");
        try {
            assertThatThrownBy(() -> workflow.create(buyer,cart,request(cart,PaymentMethod.COD),"rollback-key-0001"))
                    .isInstanceOf(RuntimeException.class);
        } finally { data.update("DROP TRIGGER test_outbox_failure"); }
        assertThat(count("orders")).isZero();
        assertThat(count("order_items")).isZero();
        assertThat(count("payments")).isZero();
        assertThat(count("order_requests")).isZero();
        assertThat(count("inventory_movements")).isZero();
        assertThat(stock()).isEqualTo(10);
        assertThat(cart.lines).hasSize(1);
    }

    @Test void competingCustomersCannotOversell() throws Exception {
        data.update("UPDATE product_variants SET stock_quantity=1 WHERE id=?",variant);
        var a=cart(buyer,1); var b=cart(other,1);
        var start=new CountDownLatch(1);
        try(var pool=Executors.newVirtualThreadPerTaskExecutor()) {
            var first=pool.submit(() -> compete(start,buyer,a,"concurrent-key-0001"));
            var second=pool.submit(() -> compete(start,other,b,"concurrent-key-0002"));
            start.countDown();
            assertThat(first.get(15,TimeUnit.SECONDS)+second.get(15,TimeUnit.SECONDS)).isEqualTo(1);
        }
        assertThat(stock()).isZero();
        assertThat(count("orders")).isEqualTo(1);
    }
    int compete(CountDownLatch start,long user,CheckoutCart cart,String key) throws Exception {
        start.await();
        try { workflow.create(user,cart,request(cart,PaymentMethod.COD),key); return 1; }
        catch(OrderConflictException e) { return 0; }
    }

    @Test void editUsesSnapshotAndRejectsStaleVersion() {
        var cart=cart(buyer,2);
        var created=workflow.create(buyer,cart,request(cart,PaymentMethod.COD),"edit-key-0001");
        data.update("UPDATE products SET price=2000000 WHERE id=(SELECT product_id FROM product_variants WHERE id=?)",variant);
        var updated=workflow.edit(id(created),Long.parseLong(created.order().getItems().getFirst().getId()),1,created.order().getVersion(),admin);
        assertThat(updated.order().getSubtotal()).isEqualTo("1490000");
        assertThat(updated.order().getShippingFee()).isEqualTo("30000");
        assertThat(updated.order().getTotalAmount()).isEqualTo("1520000");
        assertThat(stock()).isEqualTo(9);
        assertThatThrownBy(() -> workflow.edit(id(created),Long.parseLong(created.order().getItems().getFirst().getId()),2,created.order().getVersion(),admin))
                .isInstanceOf(OrderConflictException.class);
    }

    @Test void cancellationRestoresOnceAndRefundIsPending() {
        var cart=cart(buyer,2);
        var created=workflow.create(buyer,cart,request(cart,PaymentMethod.BANK_QR),"cancel-key-0001");
        data.update("UPDATE payments SET status='PAID' WHERE order_id=?",id(created));
        var cancelled=workflow.cancel(id(created),buyer,false,"Đổi nhu cầu",created.order().getVersion());
        assertThat(cancelled.order().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(cancelled.payment().get("status")).isEqualTo("REFUND_PENDING");
        workflow.cancel(id(created),buyer,false,"Gửi lại",created.order().getVersion());
        assertThat(stock()).isEqualTo(10);
        assertThat(count("refunds")).isEqualTo(1);
        assertThat(data.one("SELECT status FROM refunds").get("status")).isEqualTo("PENDING");
    }

    @Test void qrExpiryAndTransitionRules() {
        var cart=cart(buyer,1);
        var created=workflow.create(buyer,cart,request(cart,PaymentMethod.BANK_QR),"expiry-key-0001");
        assertThatThrownBy(() -> workflow.transition(id(created),OrderStatus.CONFIRMED,"",created.order().getVersion(),admin))
                .isInstanceOf(OrderConflictException.class);
        data.update("UPDATE payments SET due_at=UTC_TIMESTAMP()-INTERVAL 1 MINUTE, cancel_after_at=UTC_TIMESTAMP()-INTERVAL 1 MINUTE WHERE order_id=?",id(created));
        workflow.expireQrOrders();
        assertThat(workflow.detail(id(created),buyer,false).order().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(stock()).isEqualTo(10);
    }

    @Test void couponsLimitsAndSnapshot() {
        data.update("INSERT INTO coupons(code,discount_type,discount_value,minimum_subtotal,max_redemptions,max_per_customer,active) VALUES('TEST10','PERCENT',10,0,1,1,1)");
        var cart=new CheckoutCart();
        cart.lines=List.of(new CheckoutCart.Line(variant,2)); cart.couponCode="TEST10";
        cart.quote=pricing.calculate(cart,buyer,false);
        var created=workflow.create(buyer,cart,request(cart,PaymentMethod.COD),"coupon-key-0001");
        assertThat(created.order().getDiscountAmount()).isEqualTo("298000");
        var otherCart=new CheckoutCart(); otherCart.lines=cart.lines; otherCart.couponCode="TEST10";
        assertThatThrownBy(() -> pricing.calculate(otherCart,other,false)).isInstanceOf(OrderConflictException.class);
        data.update("UPDATE coupons SET discount_value=50,active=0");
        var updated=workflow.edit(id(created),Long.parseLong(created.order().getItems().getFirst().getId()),1,created.order().getVersion(),admin);
        assertThat(updated.order().getDiscountAmount()).isEqualTo("149000");
        workflow.cancel(id(created),buyer,false,"Hủy",updated.order().getVersion());
        assertThat(((Number)data.one("SELECT redemption_count n FROM coupons").get("n")).intValue()).isZero();
    }

    @Test void httpSecuritySessionCartAndRetry() throws Exception {
        var principal=new AccountPrincipal(buyer,"buyer@example.invalid","unused","CUSTOMER","ACTIVE",0);
        mvc.perform(get("/api/v1/me/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/orders").with(user(principal))).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/orders").with(user(principal)).contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        var session=new MockHttpSession();
        var cart=OrderSessionController.cart(session);
        cart.lines=List.of(new CheckoutCart.Line(variant,1));
        mvc.perform(get("/api/v1/checkout/quote").session(session).with(user(principal))).andExpect(status().isOk());
        cart=OrderSessionController.cart(session);
        String body=json.writeValueAsString(request(cart,PaymentMethod.COD));
        mvc.perform(post("/api/v1/orders").session(session).with(user(principal)).with(csrf())
                .header("Idempotency-Key","http-retry-key-001").contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.order.orderCode").exists());
        assertThat(OrderSessionController.cart(session).lines).isEmpty();
        mvc.perform(post("/api/v1/orders").session(session).with(user(principal)).with(csrf())
                .header("Idempotency-Key","http-retry-key-001").contentType("application/json").content(body))
                .andExpect(status().isOk());
        assertThat(count("orders")).isEqualTo(1);
        data.update("UPDATE users SET status='LOCKED' WHERE id=?",buyer);
        mvc.perform(get("/api/v1/me/orders").with(user(principal))).andExpect(status().isUnauthorized());
    }

    @Test void loginCreatesRealSessionAndInvalidatesOldCsrf() throws Exception {
        var response=mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn();
        var session=(MockHttpSession)response.getRequest().getSession(false);
        var csrf=json.readTree(response.getResponse().getContentAsString());
        var login=mvc.perform(post("/api/v1/auth/login").session(session)
                .header(csrf.get("headerName").asText(),csrf.get("token").asText())
                .contentType("application/json").content("{\"email\":\"buyer@example.invalid\",\"password\":\"test-password-only\"}"))
                .andExpect(status().isOk()).andReturn();
        var authenticated=(MockHttpSession)login.getRequest().getSession(false);
        mvc.perform(get("/api/v1/auth/me").session(authenticated))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(String.valueOf(buyer)));
    }

    @Test void sameUserConcurrentRetryReturnsOneOrder() throws Exception {
        var cart=cart(buyer,1);
        var start=new CountDownLatch(1);
        try(var pool=Executors.newVirtualThreadPerTaskExecutor()) {
            var a=pool.submit(() -> { start.await(); return workflow.create(buyer,cart,request(cart,PaymentMethod.COD),"same-user-key-001").order().getId(); });
            var b=pool.submit(() -> { start.await(); return workflow.create(buyer,cart,request(cart,PaymentMethod.COD),"same-user-key-001").order().getId(); });
            start.countDown();
            assertThat(a.get(15,TimeUnit.SECONDS)).isEqualTo(b.get(15,TimeUnit.SECONDS));
        }
        assertThat(count("orders")).isEqualTo(1);
        assertThat(stock()).isEqualTo(9);
    }

    @Test void codLifecycleRequiresActualPaymentAndTerminalStatesCannotBeCancelled() {
        var cart=cart(buyer,1);
        var created=workflow.create(buyer,cart,request(cart,PaymentMethod.COD),"lifecycle-key-001");
        assertThatThrownBy(() -> workflow.transition(id(created),OrderStatus.SHIPPING,"",created.order().getVersion(),admin))
                .isInstanceOf(OrderConflictException.class);
        var confirmed=workflow.transition(id(created),OrderStatus.CONFIRMED,"Xác nhận",created.order().getVersion(),admin);
        assertThatThrownBy(() -> workflow.cancel(id(created),buyer,false,"Khách hủy",confirmed.order().getVersion()))
                .isInstanceOf(OrderConflictException.class);
        var shipping=workflow.transition(id(created),OrderStatus.SHIPPING,"Giao hàng",confirmed.order().getVersion(),admin);
        assertThatThrownBy(() -> workflow.transition(id(created),OrderStatus.COMPLETED,"",shipping.order().getVersion(),admin))
                .isInstanceOf(OrderConflictException.class);
        data.update("UPDATE payments SET status='PAID' WHERE order_id=?",id(created));
        var completed=workflow.transition(id(created),OrderStatus.COMPLETED,"Thu COD",shipping.order().getVersion(),admin);
        assertThat(completed.order().getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThatThrownBy(() -> workflow.cancel(id(created),admin,true,"Hủy",completed.order().getVersion()))
                .isInstanceOf(OrderConflictException.class);
    }

    @Test void checkoutAndCancellationForSameUserHaveConsistentLockOrder() throws Exception {
        var oldCart=cart(buyer,1);
        var old=workflow.create(buyer,oldCart,request(oldCart,PaymentMethod.COD),"old-order-key-001");
        var nextCart=cart(buyer,1);
        var start=new CountDownLatch(1);
        try(var pool=Executors.newVirtualThreadPerTaskExecutor()) {
            var a=pool.submit(() -> { start.await(); return workflow.create(buyer,nextCart,request(nextCart,PaymentMethod.COD),"new-order-key-001"); });
            var b=pool.submit(() -> { start.await(); return workflow.cancel(id(old),buyer,false,"Đổi đơn",old.order().getVersion()); });
            start.countDown();
            assertThat(a.get(15,TimeUnit.SECONDS).order().getStatus()).isEqualTo(OrderStatus.PENDING_CONFIRMATION);
            assertThat(b.get(15,TimeUnit.SECONDS).order().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        }
        assertThat(stock()).isEqualTo(9);
    }

    @Test void flywayCanBaselineImportedSchemaAndUpgradeRequestKeyCollation() {
        var flyway=org.flywaydb.core.Flyway.configure()
                .dataSource(System.getProperty("soleva.test.url"),System.getProperty("soleva.test.user","root"),
                        System.getProperty("soleva.test.password",System.getenv().getOrDefault("SOLEVA_TEST_PASSWORD","")))
                .locations("classpath:db/migration").baselineVersion("1").load();
        if (data.one("SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='flyway_schema_history'")==null)
            flyway.baseline();
        flyway.migrate();
        assertThat(data.one("SELECT collation_name value FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='order_requests' AND column_name='idempotency_key'").get("value"))
                .isEqualTo("ascii_bin");
    }

    @Test void httpReorderRequiresPreviewAndRechecksStockAndCartVersion() throws Exception {
        var c=cart(buyer,1);
        var created=workflow.create(buyer,c,request(c,PaymentMethod.COD),"reorder-key-001");
        var principal=new AccountPrincipal(buyer,"buyer@example.invalid","unused","CUSTOMER","ACTIVE",0);
        var session=new MockHttpSession();
        String path="/api/v1/me/orders/" + id(created);
        var preview=mvc.perform(post(path + "/reorder-preview").session(session).with(user(principal)).with(csrf()))
                .andExpect(status().isOk()).andReturn();
        var tree=json.readTree(preview.getResponse().getContentAsString());
        var request=Map.of("previewToken",tree.get("previewToken").asText(),"cartVersion",tree.get("cartVersion").asLong());
        mvc.perform(post(path + "/reorder").session(session).with(user(principal)).with(csrf())
                .contentType("application/json").content(json.writeValueAsString(request)))
                .andExpect(status().isOk());
        assertThat(OrderSessionController.cart(session).lines).hasSize(1);
        // Reusing a consumed preview must never add the line again.
        mvc.perform(post(path + "/reorder").session(session).with(user(principal)).with(csrf())
                .contentType("application/json").content(json.writeValueAsString(request)))
                .andExpect(status().isConflict());
        assertThat(OrderSessionController.cart(session).lines.getFirst().quantity()).isEqualTo(1);
        var preview2=mvc.perform(post(path + "/reorder-preview").session(session).with(user(principal)).with(csrf()))
                .andExpect(status().isOk()).andReturn();
        var tree2=json.readTree(preview2.getResponse().getContentAsString());
        data.update("UPDATE product_variants SET stock_quantity=0 WHERE id=?",variant);
        mvc.perform(post(path + "/reorder").session(session).with(user(principal)).with(csrf())
                .contentType("application/json").content(json.writeValueAsString(Map.of(
                        "previewToken",tree2.get("previewToken").asText(),"cartVersion",tree2.get("cartVersion").asLong()))))
                .andExpect(status().isConflict());
    }
}
