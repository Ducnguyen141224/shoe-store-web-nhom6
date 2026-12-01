package iuh.fit.soleva.core.service;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.PaymentMapper;
import iuh.fit.soleva.presentation.exception.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {
    @Mock PaymentRepository payments;
    @Mock RefundRepository refunds;
    @Mock CheckoutDataRepository data;
    PaymentService service;
    Payment payment;
    @BeforeEach void setup() {
        service=new PaymentService(payments,refunds,new PaymentMapper(),data);
        payment=Payment.builder().id(1L).orderId(100L).amount(new BigDecimal("100000")).currency("VND")
            .method(PaymentMethod.COD).status(PaymentStatus.UNPAID).reference("ORDER-R0").version(0L).build();
    }
    void lock(String status) {
        when(data.one("SELECT p.order_id,o.user_id FROM payments p JOIN orders o ON o.id=p.order_id WHERE p.id=?",1L))
            .thenReturn(Map.of("order_id",100L,"user_id",7L));
        when(data.one("SELECT id,status FROM users WHERE id=? FOR UPDATE",7L)).thenReturn(Map.of("id",7L,"status","ACTIVE"));
        when(data.one("SELECT status FROM orders WHERE id=? FOR UPDATE",100L)).thenReturn(Map.of("status",status));
        when(payments.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
    }
    ConfirmPaymentRequest receipt() {
        return ConfirmPaymentRequest.builder().reference("RECEIPT-1").amount(payment.getAmount())
            .expectedReference(payment.getReference()).version(0L).confirmedBy(7L).build();
    }
    CreateRefundRequest refund(String amount) {
        return CreateRefundRequest.builder().paymentId(1L).amount(new BigDecimal(amount)).operationKey("refund-key-001").reason("Hủy đơn").build();
    }
    @Test void createsPaymentUsingPersistedOrderAmount() {
        when(data.one("SELECT user_id FROM orders WHERE id=?",100L)).thenReturn(Map.of("user_id",7L));
        when(data.one("SELECT id,status FROM users WHERE id=? FOR UPDATE",7L)).thenReturn(Map.of("id",7L,"status","ACTIVE"));
        when(data.one("SELECT * FROM orders WHERE id=? FOR UPDATE",100L)).thenReturn(Map.of("status","CONFIRMED","total_amount",new BigDecimal("100000"),"payment_method","COD","order_code","ORDER"));
        when(payments.save(any())).thenAnswer(i->i.getArgument(0));
        var result=service.createPayment(CreatePaymentRequest.builder().orderId(100L).amount(payment.getAmount()).method(PaymentMethod.COD).build());
        assertThat(result.getStatus()).isEqualTo(PaymentStatus.UNPAID);
        assertThat(result.getAmount()).isEqualByComparingTo("100000");
    }
    @Test void confirmsReceiptAndKeepsInstructionReference() {
        lock("CONFIRMED"); when(payments.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        when(data.one("SELECT payment_id,event_type,amount FROM payment_events WHERE source=? AND external_event_key=?","MANUAL_COD","RECEIPT-1")).thenReturn(null);
        var result=service.confirmPayment(1L,receipt());
        assertThat(result.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(result.getReference()).isEqualTo("ORDER-R0");
        assertThat(result.getConfirmedBy()).isEqualTo(7L);
    }
    ConfirmPaymentRequest simpleReceipt() {
        return ConfirmPaymentRequest.builder().version(0L).expectedReference("ORDER-R0").confirmedBy(7L).build();
    }
    void noPreviousReceipt(String source) {
        when(data.one("SELECT payment_id,event_type,amount FROM payment_events WHERE source=? AND external_event_key=?",
                source,"manual-receipt-1-r0")).thenReturn(null);
    }
    @Test void simpleConfirmationDoesNotRequireAmountOrReceiptAndUsesStoredMoney() {
        try(var factory=jakarta.validation.Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(simpleReceipt())).isEmpty();
        }
        lock("SHIPPING"); noPreviousReceipt("MANUAL_COD");
        when(payments.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        var result=service.confirmPayment(1L,simpleReceipt());
        assertThat(result.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(result.getAmount()).isEqualByComparingTo("100000");
        assertThat(result.getConfirmedBy()).isEqualTo(7L);
        assertThat(result.getConfirmedAt()).isNotNull();
        assertThat(result.getReference()).isEqualTo("ORDER-R0");
        verify(data).one("SELECT payment_id,event_type,amount FROM payment_events WHERE source=? AND external_event_key=?",
                "MANUAL_COD","manual-receipt-1-r0");
    }
    @Test void retryingSimpleConfirmationDoesNotRecordAnotherReceipt() {
        lock("SHIPPING"); noPreviousReceipt("MANUAL_COD");
        when(payments.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        var first=service.confirmPayment(1L,simpleReceipt());
        when(data.one("SELECT id FROM payment_events WHERE payment_id=? AND external_event_key=? AND event_type='PAYMENT_RECEIVED'",
                1L,"manual-receipt-1-r0")).thenReturn(Map.of("id",5L));
        var retry=service.confirmPayment(1L,simpleReceipt());
        assertThat(retry.getConfirmedAt()).isEqualTo(first.getConfirmedAt());
        verify(payments,times(1)).saveAndFlush(any());
        verify(data,times(1)).update(contains("INSERT INTO payment_events"),any(Object[].class));
    }
    @Test void simpleConfirmationStillRejectsChangedPayment() {
        lock("SHIPPING"); payment.setAmount(new BigDecimal("200000")); payment.setVersion(1L);
        assertThatThrownBy(()->service.confirmPayment(1L,simpleReceipt())).isInstanceOf(OrderConflictException.class);
        verify(payments,never()).saveAndFlush(any());
    }
    @Test void simpleConfirmationStillRejectsChangedTransferReference() {
        lock("SHIPPING"); payment.setReference("ORDER-R1");
        assertThatThrownBy(()->service.confirmPayment(1L,simpleReceipt()))
                .isInstanceOf(InvalidPaymentStateException.class).hasMessageContaining("Mã thanh toán đã thay đổi");
        verify(payments,never()).saveAndFlush(any());
    }
    @Test void simpleQrConfirmationUsesCurrentAmount() {
        lock("PENDING_CONFIRMATION"); payment.setMethod(PaymentMethod.BANK_QR);
        noPreviousReceipt("MANUAL_BANK_QR");
        payment.setDueAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10));
        when(payments.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        assertThat(service.confirmPayment(1L,simpleReceipt()).getStatus()).isEqualTo(PaymentStatus.PAID);
        verify(data).one("SELECT payment_id,event_type,amount FROM payment_events WHERE source=? AND external_event_key=?",
                "MANUAL_BANK_QR","manual-receipt-1-r0");
    }
    @Test void simpleLateQrReceiptCreatesPendingRefund() {
        lock("CANCELLED"); payment.setMethod(PaymentMethod.BANK_QR); payment.setStatus(PaymentStatus.CANCELLED);
        noPreviousReceipt("MANUAL_BANK_QR");
        when(payments.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        var result=service.recordLateReceipt(1L,simpleReceipt());
        assertThat(result.getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
        assertThat(result.getConfirmedBy()).isEqualTo(7L);
        var saved=ArgumentCaptor.forClass(Refund.class); verify(refunds).save(saved.capture());
        assertThat(saved.getValue().getAmount()).isEqualByComparingTo("100000");
        assertThat(saved.getValue().getStatus()).isEqualTo(RefundStatus.PENDING);
    }
    @Test void cannotConfirmRefundPendingPaymentAgain() {
        lock("CANCELLED"); payment.setStatus(PaymentStatus.REFUND_PENDING);
        assertThatThrownBy(()->service.confirmPayment(1L,receipt())).isInstanceOf(InvalidPaymentStateException.class);
        verify(payments,never()).saveAndFlush(any());
    }
    @Test void cannotConfirmCancelledPayment() {
        lock("CANCELLED"); payment.setStatus(PaymentStatus.CANCELLED);
        assertThatThrownBy(()->service.confirmPayment(1L,receipt())).isInstanceOf(InvalidPaymentStateException.class);
    }
    @Test void wrongAmountCannotBeConfirmed() {
        lock("CONFIRMED"); var r=receipt(); r.setAmount(new BigDecimal("99999"));
        assertThatThrownBy(()->service.confirmPayment(1L,r)).isInstanceOf(InvalidPaymentStateException.class).hasMessageContaining("Số tiền");
    }
    @Test void staleRevisionCannotBeConfirmed() {
        lock("CONFIRMED"); var r=receipt(); r.setVersion(9L);
        assertThatThrownBy(()->service.confirmPayment(1L,r)).isInstanceOf(OrderConflictException.class);
    }
    @Test void cancelledOrderCannotBeMarkedPaidEvenIfPaymentStillUnpaid() {
        lock("CANCELLED");
        assertThatThrownBy(()->service.confirmPayment(1L,receipt())).isInstanceOf(InvalidPaymentStateException.class);
    }
    @Test void expiredQrCannotBeConfirmedAsOrdinaryReceipt() {
        lock("PENDING_CONFIRMATION"); payment.setMethod(PaymentMethod.BANK_QR); payment.setDueAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1));
        assertThatThrownBy(()->service.confirmPayment(1L,receipt())).isInstanceOf(InvalidPaymentStateException.class).hasMessageContaining("quá hạn");
    }
    @Test void refundCannotExceedPaidAmount() {
        lock("CANCELLED"); payment.setStatus(PaymentStatus.PAID);
        assertThatThrownBy(()->service.requestRefund(refund("200000"),7L)).isInstanceOf(InvalidPaymentStateException.class).hasMessageContaining("vượt");
        verify(refunds,never()).saveAndFlush(any());
    }
    @Test void pendingRefundAlsoConsumesRefundBudget() {
        lock("CANCELLED"); payment.setStatus(PaymentStatus.REFUND_PENDING);
        when(refunds.findAllByPaymentIdOrderByIdAsc(1L)).thenReturn(List.of(Refund.builder().amount(new BigDecimal("80000")).status(RefundStatus.PENDING).build()));
        assertThatThrownBy(()->service.requestRefund(refund("30000"),7L)).isInstanceOf(InvalidPaymentStateException.class).hasMessageContaining("vượt");
    }
    @Test void createsPendingRefundForCancelledPaidOrder() {
        lock("CANCELLED"); payment.setStatus(PaymentStatus.PAID);
        when(refunds.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        var result=service.requestRefund(refund("100000"),7L);
        assertThat(result.getStatus()).isEqualTo(RefundStatus.PENDING);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
    }
    @Test void cannotRefundAnActiveOrder() {
        lock("CONFIRMED"); payment.setStatus(PaymentStatus.PAID);
        assertThatThrownBy(()->service.requestRefund(refund("100000"),7L)).isInstanceOf(InvalidPaymentStateException.class);
    }
    @Test void codDoesNotExposeBankQr() {
        when(payments.findById(1L)).thenReturn(Optional.of(payment));
        assertThatThrownBy(()->service.generateQrPaymentInfo(1L)).isInstanceOf(InvalidPaymentStateException.class);
    }
    @Test void missingBankConfigurationCannotExposeSampleAccount() {
        payment.setMethod(PaymentMethod.BANK_QR); when(payments.findById(1L)).thenReturn(Optional.of(payment));
        assertThatThrownBy(()->service.generateQrPaymentInfo(1L)).isInstanceOf(ApiException.class).hasMessageContaining("Chưa cấu hình");
    }
    @Test void qrUsesExactAmountAndCurrentRevision() {
        payment.setMethod(PaymentMethod.BANK_QR); when(payments.findById(1L)).thenReturn(Optional.of(payment));
        ReflectionTestUtils.setField(service,"bankBin","970000"); ReflectionTestUtils.setField(service,"bankName","Test bank");
        ReflectionTestUtils.setField(service,"accountNumber","00000000"); ReflectionTestUtils.setField(service,"accountHolder","TEST ONLY");
        var qr=service.generateQrPaymentInfo(1L);
        assertThat(qr.getTransferContent()).isEqualTo("ORDER-R0");
        assertThat(qr.getQrImageUrl()).contains("amount=100000").contains("addInfo=ORDER-R0");
    }
    @Test void qrPaymentDefaultsToFifteenMinuteDeadlineAndRejectsExpiredQrInfo() {
        when(data.one("SELECT user_id FROM orders WHERE id=?",100L)).thenReturn(Map.of("user_id",7L));
        when(data.one("SELECT id,status FROM users WHERE id=? FOR UPDATE",7L)).thenReturn(Map.of("id",7L,"status","ACTIVE"));
        when(data.one("SELECT * FROM orders WHERE id=? FOR UPDATE",100L)).thenReturn(Map.of("status","PENDING_CONFIRMATION","total_amount",new BigDecimal("100000"),"payment_method","BANK_QR","order_code","SLVTEST123"));
        when(payments.save(any())).thenAnswer(i->i.getArgument(0));
        var created=service.createPayment(CreatePaymentRequest.builder().orderId(100L).amount(new BigDecimal("100000")).method(PaymentMethod.BANK_QR).build());
        long seconds=Duration.between(LocalDateTime.now(ZoneOffset.UTC),created.getDueAt()).getSeconds();
        assertThat(seconds).isBetween(890L,900L);
        long holdHours=Duration.between(LocalDateTime.now(ZoneOffset.UTC),created.getCancelAfterAt()).toHours();
        assertThat(holdHours).isBetween(23L,24L);

        payment.setMethod(PaymentMethod.BANK_QR);
        payment.setDueAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1));
        when(payments.findById(1L)).thenReturn(Optional.of(payment));
        assertThatThrownBy(()->service.generateQrPaymentInfo(1L)).isInstanceOf(InvalidPaymentStateException.class).hasMessageContaining("hết hạn");
    }

    @Test void adminCanConfirmQrAfterFifteenMinutesWithinHoldAndAutoConfirmsOrder() {
        lock("PENDING_CONFIRMATION");
        payment.setMethod(PaymentMethod.BANK_QR);
        payment.setDueAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(10));
        payment.setCancelAfterAt(LocalDateTime.now(ZoneOffset.UTC).plusHours(20));
        payment.setClaimStatus("REPORTED");
        noPreviousReceipt("MANUAL_BANK_QR");
        when(payments.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        when(data.one("SELECT id FROM after_sales_requests WHERE order_id=? AND request_type='CANCEL' AND status='REQUESTED'",100L)).thenReturn(null);
        lenient().when(data.update(contains("UPDATE orders SET status='CONFIRMED'"),any(),eq(100L))).thenReturn(1);
        when(data.one("SELECT full_name FROM users WHERE id=?",7L)).thenReturn(Map.of("full_name","Admin Soleva"));

        var result=service.confirmPayment(1L,simpleReceipt());

        assertThat(result.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(result.getClaimStatus()).isEqualTo("RESOLVED");
        verify(data).update(contains("INSERT INTO order_status_history"),eq(100L),eq("PENDING_CONFIRMATION"),eq("CONFIRMED"),eq(7L),eq("Admin Soleva"),anyString());
    }

    @Test void submitRejectAndRefreshQrClaimLifecycle() {
        when(data.one("SELECT p.id,o.user_id FROM payments p JOIN orders o ON o.id=p.order_id WHERE p.order_id=?",100L))
                .thenReturn(Map.of("id",1L,"user_id",7L));
        lock("PENDING_CONFIRMATION");
        payment.setMethod(PaymentMethod.BANK_QR);
        payment.setDueAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(5));
        payment.setCancelAfterAt(LocalDateTime.now(ZoneOffset.UTC).plusHours(20));
        when(payments.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));

        var claimed=service.submitPaymentClaim(100L,7L,new PaymentClaimDtos.Submit("FT9988","Đã chuyển 100k qua VCB lúc 18:30"));
        assertThat(claimed.getClaimStatus()).isEqualTo("REPORTED");
        assertThat(claimed.getClaimReference()).isEqualTo("FT9988");

        var rejected=service.rejectPaymentClaim(1L,7L,new PaymentClaimDtos.Reject("Chưa thấy biến động số dư",0L));
        assertThat(rejected.getClaimStatus()).isEqualTo("REJECTED");
        assertThat(rejected.getClaimStaffNote()).isEqualTo("Chưa thấy biến động số dư");

        var refreshed=service.refreshQrSession(100L,7L);
        assertThat(Duration.between(LocalDateTime.now(ZoneOffset.UTC),refreshed.getDueAt()).toMinutes()).isBetween(14L,15L);
    }

    @Test void confirmRefundAllowsSameTransferReferenceForMultipleRefundsOfSamePaymentAndNotifiesOnPartialRefund() {
        lock("COMPLETED");
        payment.setMethod(PaymentMethod.BANK_QR);
        payment.setStatus(PaymentStatus.REFUND_PENDING);
        payment.setAmount(new BigDecimal("100000"));
        Refund first=Refund.builder().id(10L).paymentId(1L).operationKey("ret-1").amount(new BigDecimal("20000"))
                .reason("Trả đôi 1").status(RefundStatus.PENDING).bankName("VCB").accountNumber("00112233").accountHolder("NGUYEN A").version(0L).build();
        Refund second=Refund.builder().id(11L).paymentId(1L).operationKey("ret-2").amount(new BigDecimal("30000"))
                .reason("Trả đôi 2").status(RefundStatus.PENDING).bankName("VCB").accountNumber("00112233").accountHolder("NGUYEN A").version(0L).build();
        when(data.one("SELECT payment_id FROM refunds WHERE id=?",10L)).thenReturn(Map.of("payment_id",1L));
        when(data.one("SELECT payment_id FROM refunds WHERE id=?",11L)).thenReturn(Map.of("payment_id",1L));
        when(refunds.findByIdForUpdate(10L)).thenReturn(Optional.of(first));
        when(refunds.findByIdForUpdate(11L)).thenReturn(Optional.of(second));
        when(refunds.findAllByPaymentIdOrderByIdAsc(1L)).thenReturn(List.of(first,second));
        when(data.one("SELECT id FROM refunds WHERE reference=? AND payment_id<>? AND status='COMPLETED'","FT-BATCH-1",1L)).thenReturn(null);
        when(data.one("SELECT id FROM payment_events WHERE source=? AND external_event_key=?","MANUAL_BANK_QR","FT-BATCH-1"))
                .thenReturn(null)
                .thenReturn(Map.of("id",99L));
        when(data.one("SELECT payment_id,event_type,amount FROM payment_events WHERE source=? AND external_event_key=?","MANUAL_BANK_QR","FT-BATCH-1")).thenReturn(null);
        when(data.one("SELECT payment_id,event_type,amount FROM payment_events WHERE source=? AND external_event_key=?","MANUAL_BANK_QR","FT-BATCH-1#R11")).thenReturn(null);
        when(payments.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        when(data.one("SELECT user_id,order_code,recipient_name,recipient_email,total_amount FROM orders WHERE id=?",100L))
                .thenReturn(Map.of("user_id",7L,"order_code","SLV100","recipient_name","Duc","recipient_email","duc@example.com","total_amount",new BigDecimal("100000")));

        var r1=service.confirmRefund(10L,7L,"FT-BATCH-1",0L);
        assertThat(r1.getStatus()).isEqualTo(RefundStatus.COMPLETED);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);

        var r2=service.confirmRefund(11L,7L,"FT-BATCH-1",0L);
        assertThat(r2.getStatus()).isEqualTo(RefundStatus.COMPLETED);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
        verify(data).update(contains("INSERT IGNORE INTO email_outbox"), eq("refund-completed-11"), any(), any(), any(), any(), any(), any(), any(), eq("PARTIALLY_REFUNDED"), anyString());
    }

    @Test void requestRefundAllowsCompletedOrderWithSavedUserBank() {
        lock("COMPLETED");
        payment.setStatus(PaymentStatus.PAID);
        when(refunds.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        when(data.one("SELECT u.refund_bank_name,u.refund_account_number,u.refund_account_holder FROM orders o JOIN users u ON u.id=o.user_id WHERE o.id=?",100L))
                .thenReturn(Map.of("refund_bank_name","MB Bank","refund_account_number","0983823558","refund_account_holder","NGUYEN VAN DUC"));
        var res=service.requestRefund(refund("50000"),7L);
        assertThat(res.getStatus()).isEqualTo(RefundStatus.PENDING);
        assertThat(res.getBankAccount().bankName()).isEqualTo("MB Bank");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
    }
}
