package iuh.fit.soleva;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.AfterSalesDtos;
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
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"soleva.orders.scheduling=false","spring.flyway.enabled=false","app.ai.rag.enabled=false",
        "spring.ai.model.chat=none","spring.ai.model.embedding=none","spring.ai.model.image=none","spring.ai.model.moderation=none",
        "spring.ai.model.audio.speech=none","spring.ai.model.audio.transcription=none"})
@AutoConfigureMockMvc @Transactional
@EnabledIfSystemProperty(named="soleva.test.url",matches="jdbc:mariadb:.*soleva_exchange_delivery_test_[a-f0-9]{10}")
class ExchangeDeliveryIntegrationTest {
    @MockitoBean org.springframework.ai.chat.model.ChatModel chatModel;
    @MockitoBean(name="aiHttpClientCustomizer") org.springframework.boot.web.client.RestClientCustomizer customizer;
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry){OrderWorkflowIntegrationTest.database(registry);}
    @Autowired ExchangeService exchanges;
    @Autowired AfterSalesService returns;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired CatalogImageStorage storage;
    final long buyer=94001,admin=94002,other=94003;
    long item,order,original,second,third;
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

    @BeforeEach void fixture(){
        CatalogPurchaseFixture.account(jdbc,buyer,"CUSTOMER");CatalogPurchaseFixture.account(jdbc,other,"CUSTOMER");CatalogPurchaseFixture.account(jdbc,admin,"ADMIN");
        var variants=jdbc.queryForList("SELECT id FROM product_variants WHERE product_id=(SELECT MIN(product_id) FROM product_variants) ORDER BY id LIMIT 3",Long.class);
        original=variants.get(0);second=variants.get(1);third=variants.get(2);
        jdbc.update("UPDATE categories SET active=1");jdbc.update("UPDATE colors SET active=1");jdbc.update("UPDATE sizes SET active=1");
        jdbc.update("UPDATE products SET lifecycle_status='ACTIVE',price=100000 WHERE id=(SELECT product_id FROM product_variants WHERE id=?)",original);
        jdbc.update("UPDATE product_variants SET active=1,stock_initialized=1,stock_quantity=10 WHERE id IN (?,?,?)",original,second,third);
        item=CatalogPurchaseFixture.purchaseVariant(jdbc,original,buyer,"COMPLETED");
        order=jdbc.queryForObject("SELECT order_id FROM order_items WHERE id=?",Long.class,item);
        jdbc.update("UPDATE order_items SET quantity=2,line_total=200000 WHERE id=?",item);
        jdbc.update("UPDATE orders SET subtotal=200000,total_amount=200000 WHERE id=?",order);
        jdbc.update("INSERT INTO payments(order_id,method,amount,status,reference) SELECT id,'COD',total_amount,'PAID',order_code FROM orders WHERE id=?",order);
    }
    AccountPrincipal principal(long id){return AccountPrincipal.from(users.findById(id).orElseThrow());}
    long id(ExchangeDtos.View view){return Long.parseLong(view.id());}
    int stock(long variant){return jdbc.queryForObject("SELECT stock_quantity FROM product_variants WHERE id=?",Integer.class,variant);}
    ExchangeDtos.View request(long target,int qty,Long source){return exchanges.create(buyer,new ExchangeDtos.Create(UUID.randomUUID(),item,target,qty,"Đổi size, sản phẩm còn nguyên.",source,List.of(evidenceKey())));}
    ExchangeDtos.View approve(ExchangeDtos.View row){return exchanges.process(id(row),admin,new ExchangeDtos.Decision("APPROVED","",false,false,row.version()));}
    ExchangeDtos.View send(ExchangeDtos.View row){return exchanges.process(id(row),admin,new ExchangeDtos.Decision("SHIPPING","",true,true,row.version(),"GHN","EX-"+row.id()));}
    ExchangeDtos.View receive(ExchangeDtos.View row){return exchanges.confirmReceipt(id(row),buyer,new ExchangeDtos.Receipt(row.version()));}
    ExchangeDtos.View delivered(long target,int qty,Long source){return receive(send(approve(request(target,qty,source))));}

    @Test void shipmentDoesNotCompleteUntilOwnerConfirmsAndInventoryMovesExactlyOnce() throws Exception {
        var approved=approve(request(second,1,null));
        assertThat(stock(second)).isEqualTo(10);
        assertThatThrownBy(()->exchanges.process(id(approved),admin,new ExchangeDtos.Decision("SHIPPING","",true,true,approved.version())))
                .hasMessageContaining("đơn vị vận chuyển");
        var shipped=send(approved);
        assertThat(shipped.status()).isEqualTo("SHIPPING");assertThat(shipped.receivedAt()).isNull();
        assertThat(stock(second)).isEqualTo(9);assertThat(stock(original)).isEqualTo(11);
        assertThat(exchanges.holdings(order,buyer)).noneMatch(h->shipped.id().equals(h.sourceExchangeId()));
        mvc.perform(post("/api/v1/me/exchanges/"+shipped.id()+"/received").with(user(principal(other))).with(csrf()).contentType("application/json").content("{\"version\":"+shipped.version()+"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/me/exchanges/"+shipped.id()+"/received").with(user(principal(buyer))).contentType("application/json").content("{\"version\":"+shipped.version()+"}"))
                .andExpect(status().isForbidden());
        var complete=receive(shipped);
        assertThat(complete.status()).isEqualTo("COMPLETED");assertThat(complete.receivedAt()).isNotNull();
        receive(shipped);
        assertThat(stock(second)).isEqualTo(9);assertThat(stock(original)).isEqualTo(11);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_movements WHERE operation_key LIKE ?",Integer.class,"exchange-"+shipped.id()+"-%")).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM exchange_events WHERE exchange_id=? AND status='COMPLETED'",Integer.class,id(shipped))).isEqualTo(1);
        mvc.perform(get("/api/v1/me/exchanges/holdings").param("orderId",String.valueOf(order)).with(user(principal(other))))
                .andExpect(status().isNotFound());
    }

    @Test void repeatedExchangeUsesReceivedVariantAndKeepsOriginalSnapshot(){
        var first=delivered(second,1,null);
        var next=request(third,1,id(first));
        assertThat(jdbc.queryForObject("SELECT source_variant_id FROM exchange_requests WHERE id=?",Long.class,id(next))).isEqualTo(second);
        var secondReceipt=receive(send(approve(next)));
        assertThat(secondReceipt.sourceExchangeId()).isEqualTo(first.id());
        assertThat(secondReceipt.remainingQuantity()).isZero();
        assertThat(exchanges.options(item,buyer,id(secondReceipt)).eligible()).isFalse();
        assertThat(exchanges.holdings(order,buyer)).noneMatch(holding->secondReceipt.id().equals(holding.sourceExchangeId()));
        assertThatThrownBy(()->request(original,1,id(secondReceipt)))
                .isInstanceOf(CatalogException.class)
                .extracting(ex->((CatalogException)ex).getCode())
                .isEqualTo("EXCHANGE_LIMIT_REACHED");
        assertThat(jdbc.queryForObject("SELECT variant_id FROM order_items WHERE id=?",Long.class,item)).isEqualTo(original);
        assertThat(exchanges.holdings(order,buyer).stream().mapToInt(ExchangeDtos.Holding::remainingQuantity).sum()).isEqualTo(1);
        assertThat(stock(original)).isEqualTo(11);assertThat(stock(second)).isEqualTo(10);assertThat(stock(third)).isEqualTo(9);
        assertThatThrownBy(()->request(third,1,id(first))).hasMessageContaining("vượt số lượng");
    }

    @Test void twoDifferentReceivedLotsAndReturnRestockTheirOwnVariants(){
        var first=delivered(second,1,null);var secondReceipt=delivered(third,1,null);
        assertThat(exchanges.holdings(order,buyer)).hasSize(2);
        assertThat(returns.options(order,buyer).lines().stream().filter(l->l.remainingQuantity()>0)).hasSize(2);
        int old=stock(original), a=stock(second),b=stock(third);
        var requested=returns.create(buyer,new AfterSalesDtos.Create(UUID.randomUUID(),"RETURN",order,item,1,"Trả đôi vừa đổi.","Ngân hàng thử","0000123456","KHACH THU",id(secondReceipt),List.of(evidenceKey())));
        var approved=returns.process(Long.parseLong(requested.id()),admin,new AfterSalesDtos.Decision("APPROVED","",false,false,requested.version()));
        returns.process(Long.parseLong(requested.id()),admin,new AfterSalesDtos.Decision("COMPLETED","",true,true,approved.version()));
        assertThat(stock(original)).isEqualTo(old);assertThat(stock(second)).isEqualTo(a);assertThat(stock(third)).isEqualTo(b+1);
        assertThatThrownBy(()->request(original,1,id(secondReceipt))).hasMessageContaining("vượt số lượng");
        assertThat(exchanges.holdings(order,buyer)).singleElement().extracting(ExchangeDtos.Holding::sourceExchangeId).isEqualTo(first.id());
    }

    @Test void repeatWindowStartsAtCustomerReceiptAndRejectsUnreceivedOrExpiredSources(){
        var inTransit=send(approve(request(second,1,null)));
        assertThatThrownBy(()->request(third,1,id(inTransit))).hasMessageContaining("xác nhận đã nhận");
        var received=receive(inTransit);
        jdbc.update("UPDATE orders SET updated_at=UTC_TIMESTAMP()-INTERVAL 40 DAY WHERE id=?",order);
        assertThat(exchanges.options(item,buyer,id(received)).eligible()).isTrue();
        var next=request(third,1,id(received));assertThat(next.status()).isEqualTo("REQUESTED");
        exchanges.cancel(id(next),buyer,next.version());
        jdbc.update("UPDATE exchange_requests SET received_at=UTC_TIMESTAMP()-INTERVAL 15 DAY WHERE id=?",id(received));
        assertThatThrownBy(()->request(third,1,id(received))).hasMessageContaining("14 ngày");
    }

    @Test void failedDeliveryCanBeSentAgainWithoutTakingStockTwice(){
        var sent=send(approve(request(second,1,null)));int a=stock(original),b=stock(second);
        var failed=exchanges.process(id(sent),admin,new ExchangeDtos.Decision("DELIVERY_FAILED","Khách hẹn giao lại.",false,false,sent.version()));
        assertThatThrownBy(()->receive(failed)).hasMessageContaining("đang được giao");
        var retry=send(failed);receive(retry);
        assertThat(stock(original)).isEqualTo(a);assertThat(stock(second)).isEqualTo(b);
    }

    @Test void removedCounterHandoverEndpointCannotChangeRequestOrStock() throws Exception {
        var request=request(second,1,null);
        mvc.perform(post("/api/v1/admin/exchanges/"+request.id()+"/quick-complete").with(user(principal(admin))).with(csrf())
                .contentType("application/json").content("{\"version\":0,\"receivedReturned\":true,\"restockReturned\":true}"))
                .andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT status FROM exchange_requests WHERE id=?",String.class,id(request))).isEqualTo("REQUESTED");
        assertThat(stock(original)).isEqualTo(10);assertThat(stock(second)).isEqualTo(10);
    }

    @Test void returnAndRepeatedExchangeShareTheReceivedQuantityBudget(){
        var first=delivered(second,2,null);
        var child=request(third,1,id(first));
        assertThatThrownBy(()->returns.create(buyer,new AfterSalesDtos.Create(UUID.randomUUID(),"RETURN",order,item,2,"Trả đôi vừa đổi.","Ngân hàng thử","0000123456","KHACH THU",id(first),List.of(evidenceKey())))).hasMessageContaining("Số lượng vượt");
        var returned=returns.create(buyer,new AfterSalesDtos.Create(UUID.randomUUID(),"RETURN",order,item,1,"Trả một đôi.","Ngân hàng thử","0000123456","KHACH THU",id(first),List.of(evidenceKey())));
        assertThat(exchanges.options(item,buyer,id(first)).remainingQuantity()).isZero();
        exchanges.cancel(id(child),buyer,child.version());
        returns.withdraw(Long.parseLong(returned.id()),buyer,returned.version());
        assertThat(exchanges.options(item,buyer,id(first)).remainingQuantity()).isEqualTo(2);
    }

    @Test void administratorCannotCompleteWithoutCustomerAndReceiptChecksVersion() throws Exception {
        var sent=send(approve(request(second,1,null)));
        mvc.perform(post("/api/v1/admin/exchanges/"+sent.id()+"/process").with(user(principal(admin))).with(csrf()).contentType("application/json")
                .content(json.writeValueAsString(new ExchangeDtos.Decision("COMPLETED","",false,false,sent.version())))).andExpect(status().isBadRequest());
        assertThatThrownBy(()->exchanges.confirmReceipt(id(sent),buyer,new ExchangeDtos.Receipt(0L))).hasMessageContaining("đã thay đổi");
        var result=mvc.perform(post("/api/v1/me/exchanges/"+sent.id()+"/received").with(user(principal(buyer))).with(csrf()).contentType("application/json")
                .content("{\"version\":"+sent.version()+"}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED")).andReturn();
        assertThat(json.readTree(result.getResponse().getContentAsString()).get("remainingQuantity").asInt()).isEqualTo(1);
    }

    @Test void availableReceiptsDoNotDependOnTheFirstHistoryPage(){
        var received=delivered(second,1,null);
        for(int i=0;i<21;i++){
            var cancelled=request(third,1,id(received));
            exchanges.cancel(id(cancelled),buyer,cancelled.version());
        }
        assertThat(exchanges.list(buyer,false,order,"",0,20).items()).noneMatch(row->row.id().equals(received.id()));
        assertThat(exchanges.holdings(order,buyer)).anyMatch(row->received.id().equals(row.sourceExchangeId())&&row.remainingQuantity()==1);
    }

    @Test void automaticReceiptAfterFourteenDaysIsAuditedAsSystemAndDoesNotMoveStockAgain(){
        var sent=send(approve(request(second,1,null)));
        var shippedAt=LocalDateTime.now(ZoneOffset.UTC).minusDays(15).withNano(0);
        jdbc.update("UPDATE exchange_requests SET outbound_shipped_at=? WHERE id=?",shippedAt,id(sent));
        int oldStock=stock(original),replacementStock=stock(second);
        exchanges.autoConfirmDeliveredExchanges();exchanges.autoConfirmDeliveredExchanges();
        var receipt=exchanges.confirmReceipt(id(sent),buyer,new ExchangeDtos.Receipt(sent.version()));
        assertThat(receipt.status()).isEqualTo("COMPLETED");
        assertThat(receipt.receivedAt()).isEqualTo(shippedAt.plusDays(14));
        assertThat(receipt.receiptAutomatic()).isTrue();
        assertThat(receipt.history()).filteredOn(event->event.status().equals("COMPLETED")).singleElement().satisfies(event->{
            assertThat(event.actorName()).isEqualTo("Hệ thống");assertThat(event.note()).contains("tự xác nhận","14 ngày");
        });
        assertThat(exchanges.list(buyer,false,order,"COMPLETED",0,20).items()).extracting(ExchangeDtos.View::id).contains(sent.id());
        assertThat(exchanges.list(admin,true,order,"COMPLETED",0,20).items()).extracting(ExchangeDtos.View::id).contains(sent.id());
        assertThat(stock(original)).isEqualTo(oldStock);assertThat(stock(second)).isEqualTo(replacementStock);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE entity_type='EXCHANGE' AND entity_id=? AND action='EXCHANGE_COMPLETED' AND actor_id IS NULL",Integer.class,sent.id())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM email_outbox WHERE event_key LIKE ?",Integer.class,"exchange-"+sent.id()+"-COMPLETED-%")).isEqualTo(1);
        assertThat(exchanges.options(item,buyer,id(sent)).eligible()).isTrue();
    }

    @Test void automaticReceiptDoesNotCloseEarlyOrOverrideManualReceipt(){
        var sent=send(approve(request(second,1,null)));
        jdbc.update("UPDATE exchange_requests SET outbound_shipped_at=UTC_TIMESTAMP()-INTERVAL 13 DAY WHERE id=?",id(sent));
        exchanges.autoConfirmDeliveredExchanges();
        assertThat(jdbc.queryForObject("SELECT status FROM exchange_requests WHERE id=?",String.class,id(sent))).isEqualTo("SHIPPING");
        var manual=receive(sent);
        jdbc.update("UPDATE exchange_requests SET outbound_shipped_at=UTC_TIMESTAMP()-INTERVAL 15 DAY WHERE id=?",id(sent));
        exchanges.autoConfirmDeliveredExchanges();
        var unchanged=exchanges.list(buyer,false,order,"COMPLETED",0,20).items().getFirst();
        assertThat(unchanged.receiptAutomatic()).isFalse();assertThat(unchanged.receivedAt()).isEqualTo(manual.receivedAt());
        assertThat(unchanged.version()).isEqualTo(manual.version());
    }

    @Test void failedDeliveryMustBeSentAgainAndGetsANewFourteenDayDeadline(){
        var sent=send(approve(request(second,1,null)));
        jdbc.update("UPDATE exchange_requests SET outbound_shipped_at=UTC_TIMESTAMP()-INTERVAL 15 DAY WHERE id=?",id(sent));
        var failed=exchanges.process(id(sent),admin,new ExchangeDtos.Decision("DELIVERY_FAILED","Khách hẹn giao lại.",false,false,sent.version()));
        exchanges.autoConfirmDeliveredExchanges();
        assertThat(jdbc.queryForObject("SELECT status FROM exchange_requests WHERE id=?",String.class,id(sent))).isEqualTo("DELIVERY_FAILED");
        var resent=send(failed);exchanges.autoConfirmDeliveredExchanges();
        assertThat(jdbc.queryForObject("SELECT status FROM exchange_requests WHERE id=?",String.class,id(sent))).isEqualTo("SHIPPING");
        assertThat(resent.outboundShippedAt()).isAfter(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        jdbc.update("UPDATE exchange_requests SET outbound_shipped_at=UTC_TIMESTAMP()-INTERVAL 14 DAY WHERE id=?",id(sent));
        exchanges.autoConfirmDeliveredExchanges();
        assertThat(jdbc.queryForObject("SELECT status FROM exchange_requests WHERE id=?",String.class,id(sent))).isEqualTo("COMPLETED");
    }

    @Test void restartDoesNotExtendTheExchangeWindowWhenAnOldShipmentIsAutomaticallyClosed(){
        var sent=send(approve(request(second,1,null)));
        jdbc.update("UPDATE exchange_requests SET outbound_shipped_at=UTC_TIMESTAMP()-INTERVAL 30 DAY WHERE id=?",id(sent));
        exchanges.autoConfirmDeliveredExchanges();
        assertThat(exchanges.options(item,buyer,id(sent)).eligible()).isFalse();
        assertThat(exchanges.holdings(order,buyer)).noneMatch(holding->sent.id().equals(holding.sourceExchangeId()));
    }

    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void manualAndAutomaticReceiptRacingOnlyCompleteOnce() throws Exception {
        var sent=send(approve(request(second,1,null)));
        jdbc.update("UPDATE exchange_requests SET outbound_shipped_at=UTC_TIMESTAMP()-INTERVAL 15 DAY WHERE id=?",id(sent));
        var pool=Executors.newFixedThreadPool(2);var ready=new CountDownLatch(2);var start=new CountDownLatch(1);
        try{
            var automatic=pool.submit(()->{ready.countDown();start.await();exchanges.autoConfirmDeliveredExchanges();return true;});
            var manual=pool.submit(()->{ready.countDown();start.await();return receive(sent);});
            assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();
            automatic.get(20,TimeUnit.SECONDS);assertThat(manual.get(20,TimeUnit.SECONDS).status()).isEqualTo("COMPLETED");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM exchange_events WHERE exchange_id=? AND status='COMPLETED'",Integer.class,id(sent))).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_movements WHERE operation_key LIKE ?",Integer.class,"exchange-"+sent.id()+"-%")).isEqualTo(2);
        }finally{start.countDown();pool.shutdownNow();pool.awaitTermination(10,TimeUnit.SECONDS);}
    }

    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void concurrentRepeatRequestsCannotConsumeTheSameReceivedPairTwice() throws Exception {
        var received=delivered(second,1,null);
        var pool=Executors.newFixedThreadPool(2);var ready=new CountDownLatch(2);var start=new CountDownLatch(1);
        try{
            Callable<Boolean> attempt=()->{ready.countDown();start.await();try{request(third,1,id(received));return true;}
                catch(CatalogException exception){assertThat(exception.getCode()).isEqualTo("EXCHANGE_QUANTITY");return false;}};
            var first=pool.submit(attempt);var secondAttempt=pool.submit(attempt);
            assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();
            assertThat((first.get(20,TimeUnit.SECONDS)?1:0)+(secondAttempt.get(20,TimeUnit.SECONDS)?1:0)).isEqualTo(1);
            assertThat(exchanges.options(item,buyer,id(received)).remainingQuantity()).isZero();
        }finally{start.countDown();pool.shutdownNow();pool.awaitTermination(10,TimeUnit.SECONDS);}
    }
}
