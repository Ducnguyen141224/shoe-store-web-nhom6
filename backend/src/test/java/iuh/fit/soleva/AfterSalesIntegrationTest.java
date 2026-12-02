package iuh.fit.soleva;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.AfterSalesDtos;
import iuh.fit.soleva.core.dto.ExchangeDtos;
import iuh.fit.soleva.core.entity.*;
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
import java.math.BigDecimal;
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
@EnabledIfSystemProperty(named="soleva.test.url",matches="jdbc:mariadb:.*soleva_after_sales_test_[a-f0-9]{10}")
class AfterSalesIntegrationTest {
    @MockitoBean org.springframework.ai.chat.model.ChatModel chatModel;
    @MockitoBean(name="aiHttpClientCustomizer") org.springframework.boot.web.client.RestClientCustomizer customizer;
    @DynamicPropertySource static void database(DynamicPropertyRegistry r){OrderWorkflowIntegrationTest.database(r);}
    @Autowired AfterSalesService service;
    @Autowired ExchangeService exchanges;
    @Autowired OrderWorkflowService orders;
    @Autowired PaymentService payments;
    @Autowired CheckoutPricingService pricing;
    @Autowired ProductVariantService variants;
    @Autowired UserRepository users;
    @Autowired iuh.fit.soleva.core.repository.CustomerOrderMetricsRepository metrics;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CatalogImageStorage storage;
    final long buyer=92001,admin=92003,other=92004;
    long item,order,variant,replacement,payment;
    BigDecimal metricsBefore;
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
        CatalogPurchaseFixture.account(jdbc,buyer,"CUSTOMER");CatalogPurchaseFixture.account(jdbc,other,"CUSTOMER");
        CatalogPurchaseFixture.account(jdbc,admin,"ADMIN");
        jdbc.update("UPDATE users SET refund_bank_name=NULL,refund_account_number=NULL,refund_account_holder=NULL WHERE id=?",buyer);
        variant=jdbc.queryForObject("SELECT MIN(id) FROM product_variants",Long.class);
        replacement=jdbc.queryForObject("SELECT MIN(id) FROM product_variants WHERE product_id=(SELECT product_id FROM product_variants WHERE id=?) AND id<>?",Long.class,variant,variant);
        jdbc.update("UPDATE categories SET active=1");jdbc.update("UPDATE colors SET active=1");jdbc.update("UPDATE sizes SET active=1");
        jdbc.update("UPDATE products SET lifecycle_status='ACTIVE',price=100001 WHERE id=(SELECT product_id FROM product_variants WHERE id=?)",variant);
        jdbc.update("UPDATE product_variants SET active=1,stock_initialized=1,stock_quantity=10 WHERE id IN (?,?)",variant,replacement);
        item=CatalogPurchaseFixture.purchaseVariant(jdbc,variant,buyer,"COMPLETED");
        order=jdbc.queryForObject("SELECT order_id FROM order_items WHERE id=?",Long.class,item);
        jdbc.update("UPDATE order_items SET quantity=3,line_total=300003 WHERE id=?",item);
        jdbc.update("UPDATE orders SET subtotal=300003,discount_amount=50000,shipping_fee=30000,total_amount=280003 WHERE id=?",order);
        jdbc.update("INSERT INTO payments(order_id,method,amount,status,reference) SELECT id,'COD',total_amount,'PAID',order_code FROM orders WHERE id=?",order);
        payment=jdbc.queryForObject("SELECT id FROM payments WHERE order_id=?",Long.class,order);
        metricsBefore=metrics.paidCompletedTotal(buyer);
    }
    AccountPrincipal principal(long id){return AccountPrincipal.from(users.findById(id).orElseThrow());}
    AfterSalesDtos.Create returned(int qty){return new AfterSalesDtos.Create(UUID.randomUUID(),"RETURN",order,item,qty,"Hàng chưa sử dụng, muốn trả sản phẩm.","Ngân hàng kiểm thử","0000123456","KHACH KIEM THU",null,List.of(evidenceKey()));}
    AfterSalesDtos.Create cancellation(){return new AfterSalesDtos.Create(UUID.randomUUID(),"CANCEL",order,null,null,"Không còn nhu cầu.","Ngân hàng kiểm thử","0000123456","KHACH KIEM THU");}
    AfterSalesDtos.Decision decision(String status,long version,boolean received,boolean restock){return new AfterSalesDtos.Decision(status,"Đã kiểm tra với khách.",received,restock,version);}
    long id(AfterSalesDtos.View r){return Long.parseLong(r.id());}
    int stock(){return jdbc.queryForObject("SELECT stock_quantity FROM product_variants WHERE id=?",Integer.class,variant);}
    AfterSalesDtos.View complete(AfterSalesDtos.View request,boolean restock){var approved=service.process(id(request),admin,decision("APPROVED",request.version(),false,false));return service.process(id(request),admin,decision("COMPLETED",approved.version(),true,restock));}
    long provideRefundAccount(long refund){
        long version=jdbc.queryForObject("SELECT version FROM refunds WHERE id=?",Long.class,refund);
        return payments.updateRefundBankAccount(refund,buyer,new iuh.fit.soleva.core.dto.RefundBankAccountDtos.Input("Ngân hàng kiểm thử","0000123456","KHACH KIEM THU",version)).getVersion();
    }
    long cancellationRefund(){
        jdbc.update("UPDATE orders SET status='PENDING_CONFIRMATION' WHERE id=?",order);
        orders.cancel(order,admin,true,"Admin hủy đơn đã thanh toán.",0);
        return jdbc.queryForObject("SELECT id FROM refunds WHERE operation_key=?",Long.class,"cancel-"+order);
    }

    @Test void customerProvidesBankAccountAndOnlyOwnerOrAdminCanReadDetails() throws Exception {
        long refund=cancellationRefund();
        var input=new iuh.fit.soleva.core.dto.RefundBankAccountDtos.Input(" Ngân hàng kiểm thử ","0000 123456"," KHACH KIEM THU ",0L);
        String path="/api/v1/me/refunds/"+refund+"/bank-account";
        mvc.perform(patch(path).with(user(principal(other))).with(csrf()).contentType("application/json").content(json.writeValueAsString(input)))
                .andExpect(status().isNotFound());
        mvc.perform(patch(path).with(user(principal(admin))).with(csrf()).contentType("application/json").content(json.writeValueAsString(input)))
                .andExpect(status().isForbidden());
        mvc.perform(patch(path).with(user(principal(buyer))).contentType("application/json").content(json.writeValueAsString(input)))
                .andExpect(status().isForbidden());
        mvc.perform(patch(path).with(user(principal(buyer))).with(csrf()).contentType("application/json").content(json.writeValueAsString(input)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bankAccount.accountNumber").value("0000123456"))
                .andExpect(jsonPath("$.bankAccount.accountHolder").value("KHACH KIEM THU"))
                .andExpect(jsonPath("$.bankAccountProvided").value(true)).andExpect(jsonPath("$.version").value(1));
        mvc.perform(get("/api/v1/payments/"+payment+"/refunds").with(user(principal(buyer))))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].bankAccount.accountNumber").value("0000123456"));
        mvc.perform(get("/api/v1/payments/"+payment+"/refunds").with(user(principal(other))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/payments/"+payment+"/refunds").with(user(principal(admin))))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].bankAccount.accountNumber").value("0000123456"))
                .andExpect(jsonPath("$[0].bankAccountProvided").value(true));
        assertThat(service.refunds("PENDING",0,50).items()).filteredOn(row->row.id().equals(Long.toString(refund))).hasSize(1)
                .allSatisfy(row->assertThat(row.bankAccount().accountNumber()).isEqualTo("0000123456"));
    }

    @Test void bankAccountValidationReturnsFieldErrorsWithoutChangingRefund() throws Exception {
        long refund=cancellationRefund();
        mvc.perform(patch("/api/v1/me/refunds/"+refund+"/bank-account").with(user(principal(buyer))).with(csrf())
                        .contentType("application/json").content("{\"bankName\":\" \",\"accountNumber\":\"12#\",\"accountHolder\":\" \",\"version\":0}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.bankName").exists())
                .andExpect(jsonPath("$.fieldErrors.accountNumber").exists()).andExpect(jsonPath("$.fieldErrors.accountHolder").exists());
        assertThat(payments.refunds(payment).getFirst().isBankAccountProvided()).isFalse();
    }

    @Test void refundConfirmationRequiresBankAccountAndRejectsStaleAccountVersion() {
        long refund=cancellationRefund();
        assertThatThrownBy(()->payments.confirmRefund(refund,admin,"BANK-REFUND-"+refund,0))
                .isInstanceOfSatisfying(iuh.fit.soleva.presentation.exception.ApiException.class,error->assertThat(error.getCode()).isEqualTo("REFUND_ACCOUNT_REQUIRED"));
        long first=provideRefundAccount(refund);
        var changed=payments.updateRefundBankAccount(refund,buyer,new iuh.fit.soleva.core.dto.RefundBankAccountDtos.Input("Ngân hàng mới","0000987654","KHACH KIEM THU",first));
        assertThatThrownBy(()->payments.confirmRefund(refund,admin,"BANK-REFUND-"+refund,first))
                .isInstanceOfSatisfying(iuh.fit.soleva.presentation.exception.ApiException.class,error->assertThat(error.getCode()).isEqualTo("STALE_REFUND"));
        var completed=payments.confirmRefund(refund,admin,"BANK-REFUND-"+refund,changed.getVersion());
        assertThat(completed.getStatus()).isEqualTo(RefundStatus.COMPLETED);
        assertThat(completed.getBankAccount().accountNumber()).isEqualTo("0000987654");
        assertThat(completed.getConfirmedBy()).isEqualTo(admin);
        payments.confirmRefund(refund,admin,"BANK-REFUND-"+refund,changed.getVersion());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payment_events WHERE payment_id=? AND event_type='REFUND_COMPLETED'",Integer.class,payment)).isEqualTo(1);
        assertThatThrownBy(()->payments.updateRefundBankAccount(refund,buyer,new iuh.fit.soleva.core.dto.RefundBankAccountDtos.Input("Ngân hàng khác","12345678","KHACH KIEM THU",completed.getVersion())))
                .hasMessageContaining("Chỉ sửa tài khoản");
    }

    @Test void staleBankUpdateCannotOverwriteAndSeparateReturnsDoNotShareAccounts() {
        var first=complete(service.create(buyer,new AfterSalesDtos.Create(UUID.randomUUID(),"RETURN",order,item,1,"Trả hàng lần 1.","Ngân hàng A","0000111111","KHACH A",null,List.of(evidenceKey()))),false);
        long refund=Long.parseLong(first.refundId());
        long versionAfterUpdate=payments.updateRefundBankAccount(refund,buyer,new iuh.fit.soleva.core.dto.RefundBankAccountDtos.Input("Ngân hàng A mới","0000111199","KHACH A",0L)).getVersion();
        assertThat(versionAfterUpdate).isEqualTo(1L);
        assertThatThrownBy(()->payments.updateRefundBankAccount(refund,buyer,new iuh.fit.soleva.core.dto.RefundBankAccountDtos.Input("Ngân hàng khác","12345678","KHACH KIEM THU",0L)))
                .hasMessageContaining("đã thay đổi");
        var second=complete(service.create(buyer,new AfterSalesDtos.Create(UUID.randomUUID(),"RETURN",order,item,1,"Trả hàng lần 2.","Ngân hàng B","0000222222","KHACH B",null,List.of(evidenceKey()))),false);
        assertThat(payments.refunds(payment)).filteredOn(row->row.getId().toString().equals(first.refundId()))
                .allSatisfy(row->{assertThat(row.getBankAccount().bankName()).isEqualTo("Ngân hàng A mới");assertThat(row.getBankAccount().accountNumber()).isEqualTo("0000111199");});
        assertThat(payments.refunds(payment)).filteredOn(row->row.getId().toString().equals(second.refundId()))
                .allSatisfy(row->{assertThat(row.getBankAccount().bankName()).isEqualTo("Ngân hàng B");assertThat(row.getBankAccount().accountNumber()).isEqualTo("0000222222");});
    }

    @Test void unconfirmedPaidOrderCancelsImmediatelyAndRestoresStockAndRefundExactlyOnce(){
        jdbc.update("UPDATE orders SET status='PENDING_CONFIRMATION' WHERE id=?",order);
        var options=service.options(order,buyer);
        assertThat(options.cancellationEligible()).isTrue();
        assertThat(options.cancellationRequiresApproval()).isFalse();
        assertThatThrownBy(()->service.create(other,cancellation())).hasMessageContaining("Không tìm thấy");
        var request=cancellation();var done=service.create(buyer,request);
        assertThat(done.status()).isEqualTo("COMPLETED");
        assertThat(done.refundAmount()).isEqualByComparingTo("280003");
        assertThat(done.refundStatus()).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,order)).isEqualTo("CANCELLED");
        assertThat(stock()).isEqualTo(13);
        assertThat(service.create(buyer,request).id()).isEqualTo(done.id());
        assertThat(stock()).isEqualTo(13);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refunds WHERE payment_id=?",Integer.class,payment)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM after_sales_requests WHERE order_id=? AND status='REQUESTED'",Integer.class,order)).isZero();
        assertThat(jdbc.queryForObject("SELECT processed_by FROM after_sales_requests WHERE id=?",Long.class,id(done))).isEqualTo(buyer);
        assertThat(done.history()).extracting(AfterSalesDtos.Event::status).containsExactly("COMPLETED");
        assertThat(service.options(order,buyer).cancellationEligible()).isFalse();
        assertThatThrownBy(()->service.withdraw(id(done),buyer,done.version())).hasMessageContaining("đang chờ duyệt");
    }
    @Test void cancellationWaitsForAdminApprovalAndRefundAndStockHappenExactlyOnce(){
        jdbc.update("UPDATE orders SET status='CONFIRMED' WHERE id=?",order);
        assertThat(service.options(order,buyer).cancellationRequiresApproval()).isTrue();
        var request=cancellation();var created=service.create(buyer,request);
        assertThat(created.status()).isEqualTo("REQUESTED");assertThat(stock()).isEqualTo(10);
        assertThat(service.create(buyer,request).id()).isEqualTo(created.id());
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,order)).isEqualTo("CONFIRMED");
        assertThatThrownBy(()->orders.transition(order,OrderStatus.SHIPPING,"Giao",0,admin)).hasMessageContaining("yêu cầu hủy");
        assertThatThrownBy(()->service.create(buyer,cancellation())).hasMessageContaining("Đã có yêu cầu");
        var done=service.process(id(created),admin,decision("APPROVED",created.version(),false,false));
        assertThat(done.status()).isEqualTo("COMPLETED");assertThat(done.refundAmount()).isEqualByComparingTo("280003");
        assertThat(stock()).isEqualTo(13);
        service.process(id(created),admin,decision("APPROVED",created.version(),false,false));
        assertThat(stock()).isEqualTo(13);assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refunds WHERE payment_id=?",Integer.class,payment)).isEqualTo(1);
    }
    @Test void rejectionAndWithdrawalKeepOrdersAndReleaseRequestCapacity(){
        jdbc.update("UPDATE orders SET status='CONFIRMED' WHERE id=?",order);
        var created=service.create(buyer,cancellation());
        var rejected=service.process(id(created),admin,decision("REJECTED",0,false,false));
        assertThat(rejected.status()).isEqualTo("REJECTED");assertThat(stock()).isEqualTo(10);
        var second=service.create(buyer,cancellation());
        service.withdraw(id(second),buyer,0);
        assertThat(service.options(order,buyer).cancellationEligible()).isTrue();
    }
    @Test void selectedQuantityUsesNetPriceKeepsShippingAndSharesQuotaWithExchanges(){
        var created=service.create(buyer,returned(1));assertThat(created.refundAmount()).isEqualByComparingTo("83334");
        assertThatThrownBy(()->exchanges.create(buyer,new ExchangeDtos.Create(UUID.randomUUID(),item,replacement,3,"Đổi size",null,List.of(evidenceKey())))).hasMessageContaining("vượt số lượng");
        exchanges.create(buyer,new ExchangeDtos.Create(UUID.randomUUID(),item,replacement,2,"Đổi size",null,List.of(evidenceKey())));
        assertThatThrownBy(()->service.create(buyer,returned(1))).hasMessageContaining("Số lượng vượt");
        var approved=service.process(id(created),admin,decision("APPROVED",0,false,false));
        assertThatThrownBy(()->service.process(id(created),admin,decision("COMPLETED",approved.version(),false,true))).hasMessageContaining("đã nhận");
        var done=service.process(id(created),admin,decision("COMPLETED",approved.version(),true,true));
        assertThat(stock()).isEqualTo(11);assertThat(done.refundStatus()).isEqualTo("PENDING");
        service.process(id(created),admin,decision("COMPLETED",approved.version(),true,true));assertThat(stock()).isEqualTo(11);
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,order)).isEqualTo("COMPLETED");
        long refund=Long.parseLong(done.refundId());
        payments.confirmRefund(refund,admin,"RETURN-TEST-"+order,provideRefundAccount(refund));
        assertThat(payments.getPaymentByOrderId(order).getStatus()).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
    }
    @Test void sequentialPartialReturnsAllocateEveryPaidMerchandiseDongWithoutRefundingDelivery(){
        BigDecimal total=BigDecimal.ZERO;
        for(int i=0;i<3;i++){
            var done=complete(service.create(buyer,returned(1)),false);total=total.add(done.refundAmount());
            long refund=Long.parseLong(done.refundId());
            payments.confirmRefund(refund,admin,"PARTIAL-"+order+"-"+i,provideRefundAccount(refund));
        }
        assertThat(total).isEqualByComparingTo("250003");assertThat(stock()).isEqualTo(10);
        assertThat(metrics.paidCompletedTotal(buyer)).isEqualByComparingTo(metricsBefore.subtract(total));
        assertThat(service.options(order,buyer).returnEligible()).isFalse();
        assertThat(service.refunds("COMPLETED",0,50).items()).filteredOn(r->r.orderId().equals(Long.toString(order))).hasSize(3);
    }
    @Test void cannotForgeOwnershipQuantityRefundOrUseShippedOrdersForCancellation() throws Exception {
        mvc.perform(get("/api/v1/me/orders/"+order+"/after-sales-options").with(user(principal(other)))).andExpect(status().isNotFound());
        var request=returned(1);
        assertThatThrownBy(()->service.create(other,request)).hasMessageContaining("Không tìm thấy");
        assertThatThrownBy(()->service.create(buyer,returned(4))).hasMessageContaining("Số lượng vượt");
        mvc.perform(post("/api/v1/me/after-sales").with(user(principal(buyer))).with(csrf()).contentType("application/json")
                .content(json.writeValueAsString(request).replace("\"reason\":","\"refundAmount\":99999999,\"reason\":"))).andExpect(status().isBadRequest());
        jdbc.update("UPDATE orders SET status='SHIPPING' WHERE id=?",order);
        assertThatThrownBy(()->service.create(buyer,cancellation())).hasMessageContaining("trước khi giao");
        assertThatThrownBy(()->service.create(buyer,returned(1))).hasMessageContaining("hoàn thành");
    }
    @Test void customerCancelEndpointImmediatelyCancelsUnconfirmedUnpaidOrder() throws Exception {
        jdbc.update("UPDATE orders SET status='PENDING_CONFIRMATION' WHERE id=?",order);
        jdbc.update("UPDATE payments SET status='UNPAID' WHERE id=?",payment);
        String path="/api/v1/me/orders/"+order+"/cancel";
        String body="{\"version\":0,\"reason\":\"Khách muốn hủy\"}";
        mvc.perform(post(path).with(user(principal(buyer))).with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(post(path).with(user(principal(buyer))).with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CANCEL_NOT_ALLOWED"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM after_sales_requests WHERE order_id=? AND request_type='CANCEL'",Integer.class,order)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,order)).isEqualTo("CANCELLED");
        assertThat(stock()).isEqualTo(13);
        assertThat(jdbc.queryForObject("SELECT status FROM payments WHERE id=?",String.class,payment)).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refunds WHERE payment_id=?",Integer.class,payment)).isZero();
    }
    @Test void customerCancelEndpointCreatesRequestForConfirmedOrderAndCustomerCannotAccessAdminAfterSales() throws Exception {
        jdbc.update("UPDATE orders SET status='CONFIRMED' WHERE id=?",order);
        mvc.perform(post("/api/v1/me/orders/"+order+"/cancel").with(user(principal(buyer))).with(csrf()).contentType("application/json")
                .content("{\"version\":0,\"reason\":\"Khách muốn hủy\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REQUESTED"));
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,order)).isEqualTo("CONFIRMED");
        mvc.perform(get("/api/v1/admin/after-sales").with(user(principal(admin)))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/after-sales/refunds").with(user(principal(admin)))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/after-sales").with(user(principal(buyer)))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/after-sales/refunds").with(user(principal(buyer)))).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/payments/refund/1/confirm?reference=test&version=0").with(user(principal(buyer))).with(csrf())).andExpect(status().isForbidden());
    }
    @Test void rejectedAndWithdrawnReturnsReleaseQuantityAndStaleDecisionCannotOverwrite(){
        var first=service.create(buyer,returned(3));service.withdraw(id(first),buyer,0);
        var second=service.create(buyer,returned(3));var rejected=service.process(id(second),admin,decision("REJECTED",0,false,false));
        assertThatThrownBy(()->service.process(id(second),admin,decision("APPROVED",0,false,false))).hasMessageContaining("đã thay đổi");
        assertThat(service.options(order,buyer).lines().getFirst().remainingQuantity()).isEqualTo(3);
        assertThat(rejected.history()).hasSize(2);
    }
    @RepeatedTest(3) @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void customerCancellationRacingWithApprovalUsesTheLockedOrderStatus() throws Exception {
        jdbc.update("UPDATE orders SET status='PENDING_CONFIRMATION' WHERE id=?",order);
        var pool=Executors.newFixedThreadPool(2);var ready=new CountDownLatch(2);var start=new CountDownLatch(1);
        try{
            var a=pool.submit(()->{ready.countDown();start.await();return service.create(buyer,cancellation());});
            var b=pool.submit(()->{ready.countDown();start.await();try{orders.transition(order,OrderStatus.CONFIRMED,"Duyệt đơn",0,admin);return true;}catch(OrderConflictException ex){return false;}});
            assertThat(ready.await(5,TimeUnit.SECONDS)).isTrue();start.countDown();
            var result=a.get(20,TimeUnit.SECONDS);boolean approved=b.get(20,TimeUnit.SECONDS);
            assertThat(result.status()).isEqualTo(approved?"REQUESTED":"COMPLETED");
            assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,order)).isEqualTo(approved?"CONFIRMED":"CANCELLED");
            assertThat(stock()).isEqualTo(approved?10:13);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refunds WHERE payment_id=?",Integer.class,payment)).isEqualTo(approved?0:1);
        }finally{pool.shutdownNow();}
    }
    @RepeatedTest(3) @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void parallelReturnAndExchangeCannotClaimSamePurchasedUnits() throws Exception {
        var pool=Executors.newFixedThreadPool(2);var ready=new CountDownLatch(2);var start=new CountDownLatch(1);
        try{
            var a=pool.submit(()->{ready.countDown();start.await();try{service.create(buyer,returned(3));return true;}catch(CatalogException|OrderConflictException ex){return false;}});
            var b=pool.submit(()->{ready.countDown();start.await();try{exchanges.create(buyer,new ExchangeDtos.Create(UUID.randomUUID(),item,replacement,3,"Đổi size",null,List.of(evidenceKey())));return true;}catch(CatalogException|OrderConflictException ex){return false;}});
            assertThat(ready.await(5,TimeUnit.SECONDS)).isTrue();start.countDown();
            assertThat((a.get(20,TimeUnit.SECONDS)?1:0)+(b.get(20,TimeUnit.SECONDS)?1:0)).isEqualTo(1);
            assertThat(service.options(order,buyer).lines().getFirst().remainingQuantity()).isZero();
        }finally{pool.shutdownNow();}
    }
    @Test void approvedExchangeStockCannotBePurchasedAndReleasesAfterExpiryOrRejection() {
        jdbc.update("UPDATE product_variants SET stock_quantity=1 WHERE id=?",replacement);
        var req=exchanges.create(buyer,new ExchangeDtos.Create(UUID.randomUUID(),item,replacement,1,"Đổi size",null,List.of(evidenceKey())));
        var approved=exchanges.process(Long.parseLong(req.id()),admin,new ExchangeDtos.Decision("APPROVED","",false,false,req.version()));
        assertThat(variants.get(replacement,false).availableQuantity()).isZero();
        assertThat(variants.get(replacement,true).availableQuantity()).isEqualTo(1);
        var cart=new iuh.fit.soleva.core.model.CheckoutCart();
        cart.lines=List.of(new iuh.fit.soleva.core.model.CheckoutCart.Line(replacement,1));
        assertThatThrownBy(()->pricing.calculate(cart,other,true)).hasMessageContaining("đang được giữ");
        assertThat(jdbc.queryForObject("SELECT stock_quantity FROM product_variants WHERE id=?",Integer.class,replacement)).isEqualTo(1);
        exchanges.process(Long.parseLong(req.id()),admin,new ExchangeDtos.Decision("REJECTED","Khách không đổi nữa",false,false,approved.version()));
        assertThat(pricing.calculate(cart,other,true).lines()).hasSize(1);
        var next=exchanges.create(buyer,new ExchangeDtos.Create(UUID.randomUUID(),item,replacement,1,"Đổi size",null,List.of(evidenceKey())));
        exchanges.process(Long.parseLong(next.id()),admin,new ExchangeDtos.Decision("APPROVED","",false,false,next.version()));
        jdbc.update("UPDATE exchange_requests SET reserve_expires_at=UTC_TIMESTAMP()-INTERVAL 1 SECOND WHERE id=?",Long.parseLong(next.id()));
        assertThat(pricing.calculate(cart,other,true).lines()).hasSize(1);
    }

    @Test void oldQuoteCannotConsumeStockReservedAfterQuoteWasIssued() {
        jdbc.update("UPDATE product_variants SET stock_quantity=1 WHERE id=?",replacement);
        var cart=new iuh.fit.soleva.core.model.CheckoutCart();
        cart.lines=List.of(new iuh.fit.soleva.core.model.CheckoutCart.Line(replacement,1));
        cart.quote=pricing.calculate(cart,other,false);
        var req=exchanges.create(buyer,new ExchangeDtos.Create(UUID.randomUUID(),item,replacement,1,"Đổi size",null,List.of(evidenceKey())));
        exchanges.process(Long.parseLong(req.id()),admin,new ExchangeDtos.Decision("APPROVED","",false,false,req.version()));
        var checkout=new iuh.fit.soleva.core.dto.CheckoutRequest(cart.quote.token(),cart.version,"Khách kiểm thử","test@example.invalid","0900000000","Địa chỉ kiểm thử","",PaymentMethod.COD);
        assertThatThrownBy(()->orders.create(other,cart,checkout,"reserved-quote-test")).hasMessageContaining("đang được giữ");
        assertThat(jdbc.queryForObject("SELECT stock_quantity FROM product_variants WHERE id=?",Integer.class,replacement)).isEqualTo(1);
    }

    @Test void timelyReturnCanBeApprovedAndCompletedAfterFourteenDayWindow() {
        var req=service.create(buyer,returned(1));
        jdbc.update("UPDATE orders SET updated_at=UTC_TIMESTAMP()-INTERVAL 16 DAY WHERE id=?",order);
        jdbc.update("UPDATE after_sales_requests SET created_at=UTC_TIMESTAMP()-INTERVAL 3 DAY WHERE id=?",id(req));
        assertThat(service.options(order,buyer).returnEligible()).isFalse();
        var done=complete(req,true);
        assertThat(done.status()).isEqualTo("COMPLETED");
        assertThat(done.refundStatus()).isEqualTo("PENDING");
        assertThatThrownBy(()->service.create(buyer,returned(1))).hasMessageContaining("14 ngày");
    }

    @Test void timelyExchangeCanBeCompletedAfterWindowWhileReservationIsActive() {
        var req=exchanges.create(buyer,new ExchangeDtos.Create(UUID.randomUUID(),item,replacement,1,"Đổi size",null,List.of(evidenceKey())));
        var approved=exchanges.process(Long.parseLong(req.id()),admin,new ExchangeDtos.Decision("APPROVED","",false,false,req.version()));
        jdbc.update("UPDATE orders SET updated_at=UTC_TIMESTAMP()-INTERVAL 16 DAY WHERE id=?",order);
        jdbc.update("UPDATE exchange_requests SET created_at=UTC_TIMESTAMP()-INTERVAL 3 DAY WHERE id=?",Long.parseLong(req.id()));
        var sent=exchanges.process(Long.parseLong(req.id()),admin,new ExchangeDtos.Decision("SHIPPING","",true,true,approved.version(),"GHN","TIMELY-EXCHANGE"));
        var done=exchanges.confirmReceipt(Long.parseLong(req.id()),buyer,new ExchangeDtos.Receipt(sent.version()));
        assertThat(done.status()).isEqualTo("COMPLETED");
        assertThatThrownBy(()->exchanges.create(buyer,new ExchangeDtos.Create(UUID.randomUUID(),item,replacement,1,"Đổi size",null,List.of(evidenceKey())))).hasMessageContaining("14 ngày");
    }

    @RepeatedTest(2) @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void checkoutRacingExchangeApprovalCannotSellReservedLastPair() throws Exception {
        jdbc.update("UPDATE product_variants SET stock_quantity=1 WHERE id=?",replacement);
        var req=exchanges.create(buyer,new ExchangeDtos.Create(UUID.randomUUID(),item,replacement,1,"Đổi size",null,List.of(evidenceKey())));
        var cart=new iuh.fit.soleva.core.model.CheckoutCart();
        cart.lines=List.of(new iuh.fit.soleva.core.model.CheckoutCart.Line(replacement,1));
        cart.quote=pricing.calculate(cart,other,false);
        var checkout=new iuh.fit.soleva.core.dto.CheckoutRequest(cart.quote.token(),cart.version,"Khách kiểm thử","test@example.invalid","0900000000","Địa chỉ kiểm thử","",PaymentMethod.COD);
        var pool=Executors.newFixedThreadPool(2);var ready=new CountDownLatch(2);var start=new CountDownLatch(1);
        OrderWorkflowService.OrderView bought=null;
        try {
            var a=pool.submit(()->{ready.countDown();start.await();try{return exchanges.process(Long.parseLong(req.id()),admin,new ExchangeDtos.Decision("APPROVED","",false,false,req.version()));}catch(CatalogException|OrderConflictException ex){return null;}});
            var b=pool.submit(()->{ready.countDown();start.await();try{return orders.create(other,cart,checkout,"reserve-race-"+UUID.randomUUID());}catch(OrderConflictException ex){return null;}});
            assertThat(ready.await(5,TimeUnit.SECONDS)).isTrue();start.countDown();
            var approved=a.get(25,TimeUnit.SECONDS);bought=b.get(25,TimeUnit.SECONDS);
            assertThat((approved==null?0:1)+(bought==null?0:1)).isEqualTo(1);
            int remaining=jdbc.queryForObject("SELECT stock_quantity FROM product_variants WHERE id=?",Integer.class,replacement);
            assertThat(remaining).isEqualTo(approved==null?0:1);
        } finally {
            pool.shutdownNow();
            var row=jdbc.queryForMap("SELECT status,version FROM exchange_requests WHERE id=?",Long.parseLong(req.id()));
            if("APPROVED".equals(row.get("status")))exchanges.process(Long.parseLong(req.id()),admin,new ExchangeDtos.Decision("REJECTED","Dọn dữ liệu kiểm thử",false,false,((Number)row.get("version")).longValue()));
            if(bought!=null)orders.cancel(Long.parseLong(bought.order().getId()),admin,true,"Dọn dữ liệu kiểm thử",bought.order().getVersion());
        }
    }

}
