package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.BankHookDtos.BankTransactionSignal;
import iuh.fit.soleva.core.entity.Payment;
import iuh.fit.soleva.core.entity.PaymentMethod;
import iuh.fit.soleva.core.entity.PaymentStatus;
import iuh.fit.soleva.core.entity.Refund;
import iuh.fit.soleva.core.entity.RefundStatus;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import iuh.fit.soleva.core.repository.PaymentRepository;
import iuh.fit.soleva.core.repository.RefundRepository;
import iuh.fit.soleva.presentation.controller.BankWebhookController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BankHookReconciliationServiceTest {

    @Mock
    private PaymentRepository payments;
    @Mock
    private RefundRepository refunds;
    @Mock
    private CheckoutDataRepository data;

    private ObjectMapper objectMapper;
    private BankHookReconciliationService service;
    private Payment qrPayment;

    @BeforeEach
    void setup() {
        objectMapper = new ObjectMapper();
        TransactionTemplate tx = mock(TransactionTemplate.class);
        lenient().when(tx.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        });
        service = new BankHookReconciliationService(payments, refunds, data, objectMapper, tx, true);
        lenient().when(data.one(contains("FROM payment_events WHERE source=?"), any(), any())).thenReturn(null);
        qrPayment = Payment.builder()
                .id(11L)
                .orderId(101L)
                .method(PaymentMethod.BANK_QR)
                .amount(new BigDecimal("850000"))
                .currency("VND")
                .status(PaymentStatus.UNPAID)
                .paymentRevision(0)
                .reference("SLV7K9M2P4Q8R0")
                .dueAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(20))
                .version(0L)
                .build();
    }

    private void stubMatch(String referenceKey, String orderStatus, int paymentRevision) {
        when(data.one(contains("UPPER(REPLACE(p.reference"), eq(referenceKey))).thenReturn(Map.of(
                "payment_id", 11L,
                "order_id", 101L,
                "user_id", 7L,
                "order_code", "SLV7K9M2P4Q8",
                "reference", "SLV7K9M2P4Q8R0",
                "payment_revision", paymentRevision
        ));
        stubOrderLock(orderStatus);
    }

    private void stubOrderLock(String orderStatus) {
        when(data.one("SELECT id FROM users WHERE id=? FOR UPDATE", 7L)).thenReturn(Map.of("id", 7L));
        when(data.one(contains("FROM orders WHERE id=? FOR UPDATE"), eq(101L))).thenReturn(Map.of(
                "id", 101L,
                "user_id", 7L,
                "order_code", "SLV7K9M2P4Q8",
                "status", orderStatus,
                "recipient_email", "buyer@example.com",
                "recipient_name", "Minh Anh",
                "total_amount", new BigDecimal("850000"),
                "version", 0L
        ));
        when(payments.findByIdForUpdate(11L)).thenReturn(Optional.of(qrPayment));
    }

    private BankTransactionSignal signal(String code, String content, BigDecimal amount, String refCode) {
        return new BankTransactionSignal(
                1L, "MBBank", "2026-11-30 16:00:00", "03xxx456",
                code, content, "in", content, amount, refCode, new BigDecimal("5000000")
        );
    }

    @Test
    void extractsNormalizedReferencesFromBankMessages() {
        var found = BankHookReconciliationService.extractCandidates(
                signal(null, "MBVCB.847123. slv7k9m2p4q8-r0 chuyen khoan", new BigDecimal("850000"), "FT123")
        );
        assertThat(found).containsExactly("SLV7K9M2P4Q8R0");
    }

    @Test
    void incomingMatchingTransferMarksPaidAndAutoConfirmsOrder() {
        stubMatch("SLV7K9M2P4Q8R0", "PENDING_CONFIRMATION", 0);
        when(data.one(contains("FROM payment_events WHERE source=?"), eq(BankHookReconciliationService.EVENT_SOURCE), eq("REF:TRACE847671")))
                .thenReturn(null);
        when(payments.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(data.update(contains("UPDATE orders SET status='CONFIRMED'"), any(), eq(101L))).thenReturn(1);

        var result = service.reconcile(
                signal("SLV7K9M2P4Q8R0", "SLV7K9M2P4Q8R0", new BigDecimal("850000"), "TRACE847671"),
                "pull",
                "{}"
        );

        assertThat(result.status()).isEqualTo("PAID");
        assertThat(qrPayment.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(qrPayment.getConfirmedBy()).isNull();
        verify(data).update(contains("INSERT INTO payment_events"), eq(11L), eq(BankHookReconciliationService.EVENT_SOURCE),
                eq("REF:TRACE847671"), eq("PAYMENT_RECEIVED"), eq(new BigDecimal("850000")), eq("SLV7K9M2P4Q8R0"), anyString(), eq("PROCESSED"));
        verify(data).update(contains("INSERT IGNORE INTO email_outbox"), eq("bankhook-confirmed-101"), any(), eq("ORDER_UPDATED"), eq("buyer@example.com"), anyString());
    }

    @Test
    void duplicateTransactionReturnsDuplicateWithoutDoubleConfirming() {
        stubMatch("SLV7K9M2P4Q8R0", "CONFIRMED", 0);
        when(data.one(contains("FROM payment_events WHERE source=?"), eq(BankHookReconciliationService.EVENT_SOURCE), eq("REF:TRACE847671")))
                .thenReturn(Map.of("payment_id", 11L, "processing_status", "PROCESSED", "event_type", "PAYMENT_RECEIVED"));

        var result = service.reconcile(
                signal("SLV7K9M2P4Q8R0", "SLV7K9M2P4Q8R0", new BigDecimal("850000"), "TRACE847671"),
                "push",
                "{}"
        );

        assertThat(result.status()).isEqualTo("DUPLICATE");
        verify(payments, never()).saveAndFlush(any());
    }

    @Test
    void mismatchedAmountIsRejectedAndLeavesPaymentUnpaid() {
        stubMatch("SLV7K9M2P4Q8R0", "PENDING_CONFIRMATION", 0);
        when(data.one(contains("FROM payment_events WHERE source=?"), eq(BankHookReconciliationService.EVENT_SOURCE), eq("REF:TRACE999")))
                .thenReturn(null);

        var result = service.reconcile(
                signal("SLV7K9M2P4Q8R0", "SLV7K9M2P4Q8R0", new BigDecimal("800000"), "TRACE999"),
                "pull",
                "{}"
        );

        assertThat(result.status()).isEqualTo("AMOUNT_MISMATCH");
        assertThat(qrPayment.getStatus()).isEqualTo(PaymentStatus.UNPAID);
        verify(payments, never()).saveAndFlush(any());
        verify(data).update(contains("INSERT INTO payment_events"), eq(11L), eq(BankHookReconciliationService.EVENT_SOURCE),
                eq("REF:TRACE999"), eq("AMOUNT_MISMATCH"), eq(new BigDecimal("800000")), eq("SLV7K9M2P4Q8R0"), anyString(), eq("REJECTED"));
    }

    @Test
    void orderCodeWithoutRevisionMatchesRevisionZeroButRejectsEditedOrder() {
        when(data.one(contains("UPPER(REPLACE(p.reference"), eq("SLV7K9M2P4Q8"))).thenReturn(null);
        when(data.one(contains("UPPER(REPLACE(o.order_code"), eq("SLV7K9M2P4Q8"))).thenReturn(Map.of(
                "payment_id", 11L,
                "order_id", 101L,
                "user_id", 7L,
                "order_code", "SLV7K9M2P4Q8",
                "reference", "SLV7K9M2P4Q8R1",
                "payment_revision", 1
        ));
        qrPayment.setPaymentRevision(1);
        qrPayment.setReference("SLV7K9M2P4Q8R1");
        stubOrderLock("PENDING_CONFIRMATION");

        var result = service.reconcile(
                signal(null, "Thanh toan SLV7K9M2P4Q8", new BigDecimal("850000"), "TRACE111"),
                "pull",
                "{}"
        );

        assertThat(result.status()).isEqualTo("REJECTED");
        assertThat(qrPayment.getStatus()).isEqualTo(PaymentStatus.UNPAID);
    }

    @Test
    void lateReceiptAfterCancellationCreatesPendingRefund() {
        qrPayment.setStatus(PaymentStatus.CANCELLED);
        stubMatch("SLV7K9M2P4Q8R0", "CANCELLED", 0);
        when(refunds.findByOperationKey("late-receipt-11")).thenReturn(Optional.empty());
        when(payments.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        var result = service.reconcile(
                signal("SLV7K9M2P4Q8R0", "SLV7K9M2P4Q8R0", new BigDecimal("850000"), "TRACE777"),
                "pull",
                "{}"
        );

        assertThat(result.status()).isEqualTo("LATE_RECEIPT_REFUND_PENDING");
        assertThat(qrPayment.getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
        verify(refunds).save(any(Refund.class));
    }

    @Test
    void expiredQrAwaitsExpiryCancellationWithoutConsumingEventKey() {
        qrPayment.setDueAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(2));
        stubMatch("SLV7K9M2P4Q8R0", "PENDING_CONFIRMATION", 0);

        var result = service.reconcile(
                signal("SLV7K9M2P4Q8R0", "SLV7K9M2P4Q8R0", new BigDecimal("850000"), "TRACE555"),
                "pull",
                "{}"
        );

        assertThat(result.status()).isEqualTo("EXPIRED_QR");
        verify(data, never()).update(contains("INSERT INTO payment_events"), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void webhookControllerVerifiesApiKeyAndHmacBeforeReconciling() {
        BankHookReconciliationService mockReconcile = mock(BankHookReconciliationService.class);
        BankWebhookController unconfigured = new BankWebhookController(mockReconcile, objectMapper, "", "");
        assertThat(unconfigured.receive("{}", null, null, null).getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        BankWebhookController secured = new BankWebhookController(mockReconcile, objectMapper, "secret-key", "hmac-secret");
        String payload = "{\"id\":9,\"gateway\":\"MBBank\",\"transferType\":\"in\",\"transferAmount\":850000,\"code\":\"SLV7K9M2P4Q8R0\",\"referenceCode\":\"FT99\"}";
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String sig = "sha256=" + BankWebhookController.computeHmacSha256Hex("hmac-secret", ts + "." + payload);

        assertThat(secured.receive(payload, "Apikey wrong", ts, sig).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(secured.receive(payload, "Apikey secret-key", ts, "sha256=" + "0".repeat(64)).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        when(mockReconcile.reconcile(any(), eq("push"), eq(payload))).thenReturn(
                new iuh.fit.soleva.core.dto.BankHookDtos.ReconcileResult("PAID", "OK", 11L, 101L, "SLV7K9M2P4Q8", "SLV7K9M2P4Q8R0"));
        var okResponse = secured.receive(payload, "Apikey secret-key", ts, sig);
        assertThat(okResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(okResponse.getBody()).containsEntry("success", true).containsEntry("status", "PAID");
    }
    @Test
    void paymentReferenceChangedWhileWaitingForLockIsRejectedEvenWhenAmountIsUnchanged() {
        stubMatch("SLV7K9M2P4Q8R0", "PENDING_CONFIRMATION", 0);
        qrPayment.setPaymentRevision(1);
        qrPayment.setReference("SLV7K9M2P4Q8R1");
        var result = service.reconcile(signal("SLV7K9M2P4Q8R0", "SLV7K9M2P4Q8R0",
                new BigDecimal("850000"), "RACE-OLD-REF"), "pull", "{}");
        assertThat(result.status()).isEqualTo("REJECTED");
        assertThat(qrPayment.getStatus()).isEqualTo(PaymentStatus.UNPAID);
        verify(payments, never()).saveAndFlush(any());
    }

    @Test
    void incomingTransferAfterQrFifteenMinutesStillReconcilesWithinTwentyFourHourHoldAndResolvesClaim() {
        qrPayment.setDueAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(10));
        qrPayment.setCancelAfterAt(LocalDateTime.now(ZoneOffset.UTC).plusHours(20));
        qrPayment.setClaimStatus("REPORTED");
        stubMatch("SLV7K9M2P4Q8R0", "PENDING_CONFIRMATION", 0);
        when(data.one(contains("FROM payment_events WHERE source=?"), eq(BankHookReconciliationService.EVENT_SOURCE), eq("REF:LATEWITHINHOLD")))
                .thenReturn(null);
        when(payments.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(data.update(contains("UPDATE orders SET status='CONFIRMED'"), any(), eq(101L))).thenReturn(1);

        var result = service.reconcile(
                signal("SLV7K9M2P4Q8R0", "SLV7K9M2P4Q8R0", new BigDecimal("850000"), "LATEWITHINHOLD"),
                "pull",
                "{}"
        );

        assertThat(result.status()).isEqualTo("PAID");
        assertThat(qrPayment.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(qrPayment.getClaimStatus()).isEqualTo("RESOLVED");
    }

    @Test
    void qrTransferR0ArrivingAfterCustomerSwitchedToCodConvertsOrderBackToPaidQrInsteadOfDoubleCharging() {
        qrPayment.setMethod(PaymentMethod.COD);
        qrPayment.setPaymentRevision(1);
        qrPayment.setReference("SLV7K9M2P4Q8R1");
        when(data.one(contains("UPPER(REPLACE(p.reference"), eq("SLV7K9M2P4Q8R0"))).thenReturn(null);
        when(data.one(contains("UPPER(REPLACE(o.order_code"), eq("SLV7K9M2P4Q8R0"))).thenReturn(null);
        when(data.one(contains("UPPER(REPLACE(o.order_code"), eq("SLV7K9M2P4Q8"))).thenReturn(Map.of(
                "payment_id", 11L, "order_id", 101L, "user_id", 7L,
                "order_code", "SLV7K9M2P4Q8", "reference", "SLV7K9M2P4Q8R1", "payment_revision", 1
        ));
        stubOrderLock("PENDING_CONFIRMATION");
        when(data.one(contains("FROM payment_events WHERE source=?"), eq(BankHookReconciliationService.EVENT_SOURCE), eq("REF:CODSWITCH1")))
                .thenReturn(null);
        when(payments.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(data.update(contains("UPDATE orders SET status='CONFIRMED'"), any(), eq(101L))).thenReturn(1);

        var result = service.reconcile(
                signal("SLV7K9M2P4Q8R0", "SLV7K9M2P4Q8R0", new BigDecimal("850000"), "CODSWITCH1"),
                "pull",
                "{}"
        );

        assertThat(result.status()).isEqualTo("PAID");
        assertThat(qrPayment.getMethod()).isEqualTo(PaymentMethod.BANK_QR);
        assertThat(qrPayment.getStatus()).isEqualTo(PaymentStatus.PAID);
        verify(data).update(contains("UPDATE orders SET payment_method='BANK_QR'"), any(), eq(101L));
    }

}
