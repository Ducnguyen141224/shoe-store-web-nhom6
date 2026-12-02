package iuh.fit.soleva;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.ExchangeDtos;
import iuh.fit.soleva.core.repository.UserRepository;
import iuh.fit.soleva.core.service.*;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"soleva.orders.scheduling=false","spring.flyway.enabled=false","app.ai.rag.enabled=false",
        "spring.ai.model.chat=none","spring.ai.model.embedding=none","spring.ai.model.image=none","spring.ai.model.moderation=none",
        "spring.ai.model.audio.speech=none","spring.ai.model.audio.transcription=none"})
@AutoConfigureMockMvc @Transactional
@EnabledIfSystemProperty(named="soleva.test.url",matches="jdbc:mariadb:.*soleva_staff_exchange_test_[a-f0-9]{10}")
class StaffExchangeIntegrationTest {
    @MockitoBean org.springframework.ai.chat.model.ChatModel chatModel;
    @MockitoBean(name="aiHttpClientCustomizer") org.springframework.boot.web.client.RestClientCustomizer aiHttpClientCustomizer;
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) { OrderWorkflowIntegrationTest.database(registry); }
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired ExchangeService exchanges;
    @Autowired UserRepository users;
    @Autowired CatalogImageStorage storage;
    final long admin=90001,buyer=90002,other=90003;
    long item,order,original,replacement;
    final List<String> uploadedEvidence = new ArrayList<>();

    @AfterEach void cleanupEvidence() { uploadedEvidence.forEach(storage::discardNewUpload); uploadedEvidence.clear(); }

    String evidenceKey() {
        try {
            BufferedImage img = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "png", out);
            String key = storage.storeEvidenceImage(new MockMultipartFile("file", "shoe.png", "image/png", out.toByteArray())).key();
            uploadedEvidence.add(key);
            return key;
        } catch (Exception ex) { throw new RuntimeException(ex); }
    }

    @BeforeEach void fixture() {
        CatalogPurchaseFixture.account(jdbc,admin,"ADMIN");
        CatalogPurchaseFixture.account(jdbc,buyer,"CUSTOMER");
        CatalogPurchaseFixture.account(jdbc,other,"CUSTOMER");
        original=jdbc.queryForObject("SELECT MIN(v.id) FROM product_variants v JOIN products p ON p.id=v.product_id WHERE p.lifecycle_status='ACTIVE'",Long.class);
        replacement=jdbc.queryForObject("SELECT MIN(v.id) FROM product_variants v WHERE v.product_id=(SELECT product_id FROM product_variants WHERE id=?) AND v.id<>?",Long.class,original,original);
        jdbc.update("UPDATE categories SET active=1"); jdbc.update("UPDATE colors SET active=1"); jdbc.update("UPDATE sizes SET active=1");
        jdbc.update("UPDATE product_variants SET active=1,stock_initialized=1,stock_quantity=10 WHERE id IN (?,?)",original,replacement);
        item=CatalogPurchaseFixture.purchaseVariant(jdbc,original,buyer,"COMPLETED");
        jdbc.update("UPDATE order_items SET quantity=2,line_total=unit_price*2 WHERE id=?",item);
        order=jdbc.queryForObject("SELECT order_id FROM order_items WHERE id=?",Long.class,item);
        jdbc.update("INSERT INTO payments(order_id,method,amount,status,reference) SELECT id,'COD',total_amount,'PAID',order_code FROM orders WHERE id=?",order);
    }
    AccountPrincipal principal(long id) { return AccountPrincipal.from(users.findById(id).orElseThrow()); }
    ExchangeDtos.Create request(int quantity) { return new ExchangeDtos.Create(UUID.randomUUID(),item,replacement,quantity,"Size chưa vừa, sản phẩm chưa sử dụng.",null,List.of(evidenceKey())); }
    ExchangeDtos.Decision decision(String status,long version,boolean restock,boolean received) { return new ExchangeDtos.Decision(status,"Đã kiểm tra và hướng dẫn khách.",restock,received,version,"GHN","TEST-EXCHANGE"); }
    int stock(long variant) { return jdbc.queryForObject("SELECT stock_quantity FROM product_variants WHERE id=?",Integer.class,variant); }

    @Test void adminQueueRequiresAdminRole() throws Exception {
        mvc.perform(get("/api/v1/admin/orders").with(user(principal(admin)))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/exchanges").with(user(principal(admin)))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/orders").with(user(principal(buyer)))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/exchanges").with(user(principal(buyer)))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/exchanges")).andExpect(status().isUnauthorized());
    }

    @Test void customersOnlySeeTheirOwnOrdersAndCanCancelPendingExchange() throws Exception {
        mvc.perform(get("/api/v1/me/order-items/"+item+"/exchange-options").with(user(principal(other)))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/me/order-items/"+item+"/exchange-options").with(user(principal(buyer)))).andExpect(status().isOk()).andExpect(jsonPath("$.eligible").value(true));
        var input=request(1); var created=exchanges.create(buyer,input);
        assertThat(exchanges.create(buyer,input).id()).isEqualTo(created.id());
        assertThat(exchanges.list(other,false,null,"",0,20).items()).isEmpty();
        mvc.perform(post("/api/v1/me/exchanges/"+created.id()+"/cancel").with(user(principal(other))).with(csrf()).contentType("application/json").content("{\"version\":0}"))
                .andExpect(status().isNotFound());
        var cancelled=exchanges.cancel(Long.parseLong(created.id()),buyer,created.version());
        assertThat(cancelled.status()).isEqualTo("CANCELLED");
        assertThat(exchanges.options(item,buyer).remainingQuantity()).isEqualTo(2);
        assertThat(stock(original)).isEqualTo(10); assertThat(stock(replacement)).isEqualTo(10);
    }

    @Test void rejectsExcessQuantityOtherProductsAndUnfinishedOrRefundedOrders() {
        assertThatThrownBy(()->exchanges.create(buyer,request(3))).hasMessageContaining("vượt số lượng");
        long another=jdbc.queryForObject("SELECT MIN(id) FROM product_variants WHERE product_id<>(SELECT product_id FROM product_variants WHERE id=?)",Long.class,original);
        assertThatThrownBy(()->exchanges.create(buyer,new ExchangeDtos.Create(UUID.randomUUID(),item,another,1,"Đổi thử",null,List.of(evidenceKey())))).hasMessageContaining("cùng sản phẩm");
        jdbc.update("UPDATE orders SET status='SHIPPING' WHERE id=?",order);
        assertThatThrownBy(()->exchanges.create(buyer,request(1))).hasMessageContaining("đã hoàn thành");
        jdbc.update("UPDATE orders SET status='COMPLETED' WHERE id=?",order);
        jdbc.update("UPDATE payments SET status='REFUNDED' WHERE order_id=?",order);
        assertThatThrownBy(()->exchanges.create(buyer,request(1))).hasMessageContaining("hoàn tiền");
    }

    @Test void shipmentAndCustomerReceiptMoveStockExactlyOnce() {
        long actor=admin;
        var created=exchanges.create(buyer,request(2)); long id=Long.parseLong(created.id());
        assertThat(stock(replacement)).isEqualTo(10);
        assertThatThrownBy(()->exchanges.process(id,actor,decision("SHIPPING",created.version(),true,true))).hasMessageContaining("theo bước");
        var approved=exchanges.process(id,actor,decision("APPROVED",created.version(),false,false));
        assertThat(stock(replacement)).isEqualTo(10);
        assertThatThrownBy(()->exchanges.process(id,actor,decision("SHIPPING",approved.version(),true,false))).hasMessageContaining("nhận và kiểm tra");
        var shipped=exchanges.process(id,actor,decision("SHIPPING",approved.version(),true,true));
        var completed=exchanges.confirmReceipt(id,buyer,new ExchangeDtos.Receipt(shipped.version()));
        assertThat(completed.status()).isEqualTo("COMPLETED"); assertThat(completed.history()).hasSize(4);
        assertThat(stock(original)).isEqualTo(12); assertThat(stock(replacement)).isEqualTo(8);
        exchanges.confirmReceipt(id,buyer,new ExchangeDtos.Receipt(shipped.version()));
        assertThat(stock(original)).isEqualTo(12); assertThat(stock(replacement)).isEqualTo(8);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_movements WHERE operation_key LIKE ?",Integer.class,"exchange-"+id+"-%")).isEqualTo(2);
    }

    @Test void insufficientReplacementStockRollsBackAndNonSellableReturnsAreNotRestocked() {
        var created=exchanges.create(buyer,request(1)); long id=Long.parseLong(created.id());
        var approved=exchanges.process(id,admin,decision("APPROVED",created.version(),false,false));
        jdbc.update("UPDATE product_variants SET stock_quantity=0 WHERE id=?",replacement);
        assertThatThrownBy(()->exchanges.process(id,admin,decision("SHIPPING",approved.version(),true,true))).hasMessageContaining("Không đủ tồn");
        assertThat(stock(original)).isEqualTo(10);
        assertThat(jdbc.queryForObject("SELECT status FROM exchange_requests WHERE id=?",String.class,id)).isEqualTo("APPROVED");
        jdbc.update("UPDATE product_variants SET stock_quantity=10 WHERE id=?",replacement);
        exchanges.process(id,admin,decision("SHIPPING",approved.version(),false,true));
        assertThat(stock(original)).isEqualTo(10); assertThat(stock(replacement)).isEqualTo(9);
    }

    @Test void httpFlowAcceptsFrontendStringIdsAndRequiresCsrfAndReceiptConfirmation() throws Exception {
        var actor=principal(admin);
        String withoutEvidence=json.writeValueAsString(Map.of("requestKey",UUID.randomUUID().toString(),"orderItemId",Long.toString(item),
                "replacementVariantId",Long.toString(replacement),"quantity",1,"reason","Đổi size chưa vừa"));
        mvc.perform(post("/api/v1/me/exchanges").with(user(principal(buyer))).with(csrf()).contentType("application/json").content(withoutEvidence))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("EVIDENCE_IMAGES_REQUIRED"));
        String input=json.writeValueAsString(Map.of("requestKey",UUID.randomUUID().toString(),"orderItemId",Long.toString(item),
                "replacementVariantId",Long.toString(replacement),"quantity",1,"reason","Đổi size chưa vừa","evidenceImages",List.of(evidenceKey())));
        mvc.perform(post("/api/v1/me/exchanges").with(user(principal(buyer))).contentType("application/json").content(input))
                .andExpect(status().isForbidden());
        var response=mvc.perform(post("/api/v1/me/exchanges").with(user(principal(buyer))).with(csrf()).contentType("application/json").content(input))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("REQUESTED")).andReturn();
        String id=json.readTree(response.getResponse().getContentAsString()).path("id").asText();
        mvc.perform(post("/api/v1/admin/exchanges/"+id+"/process").with(user(actor)).with(csrf()).contentType("application/json")
                .content(json.writeValueAsString(decision("APPROVED",0,false,false))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        mvc.perform(post("/api/v1/admin/exchanges/"+id+"/process").with(user(actor)).with(csrf()).contentType("application/json")
                .content(json.writeValueAsString(decision("SHIPPING",1,true,false))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("RETURN_NOT_RECEIVED"));
        mvc.perform(post("/api/v1/admin/exchanges/"+id+"/process").with(user(actor)).with(csrf()).contentType("application/json")
                .content(json.writeValueAsString(decision("SHIPPING",1,true,true))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SHIPPING"));
        mvc.perform(post("/api/v1/me/exchanges/"+id+"/received").with(user(principal(buyer))).with(csrf()).contentType("application/json").content("{\"version\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        assertThat(stock(original)).isEqualTo(11); assertThat(stock(replacement)).isEqualTo(9);
    }

    @Test void rejectionFreesQuantityAndStaleDecisionCannotOverwriteARequest() {
        var created=exchanges.create(buyer,request(2)); long id=Long.parseLong(created.id());
        var approved=exchanges.process(id,admin,decision("APPROVED",created.version(),false,false));
        assertThatThrownBy(()->exchanges.process(id,admin,decision("REJECTED",created.version(),false,false))).hasMessageContaining("đã thay đổi");
        var rejected=exchanges.process(id,admin,decision("REJECTED",approved.version(),false,false));
        assertThat(rejected.status()).isEqualTo("REJECTED");
        assertThat(exchanges.options(item,buyer).remainingQuantity()).isEqualTo(2);
        assertThat(stock(original)).isEqualTo(10); assertThat(stock(replacement)).isEqualTo(10);
    }

    @RepeatedTest(4) @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void concurrentRequestsCannotExceedPurchasedQuantity() throws Exception {
        var pool=Executors.newFixedThreadPool(2); var ready=new CountDownLatch(2); var start=new CountDownLatch(1);
        try {
            Callable<Boolean> call=()-> { ready.countDown(); start.await(); try { exchanges.create(buyer,request(2)); return true; }
                catch(CatalogException error) { assertThat(error.getCode()).isEqualTo("EXCHANGE_QUANTITY"); return false; } };
            var first=pool.submit(call); var second=pool.submit(call); assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue(); start.countDown();
            int successes=(first.get(20,TimeUnit.SECONDS)?1:0)+(second.get(20,TimeUnit.SECONDS)?1:0);
            assertThat(successes).isEqualTo(1);
            assertThat(exchanges.options(item,buyer).remainingQuantity()).isZero();
        } finally { start.countDown(); pool.shutdownNow(); pool.awaitTermination(10,TimeUnit.SECONDS); }
    }
}
