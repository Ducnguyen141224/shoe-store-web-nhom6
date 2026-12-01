package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.BankHookDtos.BankTransactionSignal;
import iuh.fit.soleva.core.dto.BankHookDtos.ReconcileResult;
import iuh.fit.soleva.core.entity.Payment;
import iuh.fit.soleva.core.entity.PaymentMethod;
import iuh.fit.soleva.core.entity.PaymentStatus;
import iuh.fit.soleva.core.entity.Refund;
import iuh.fit.soleva.core.entity.RefundStatus;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import iuh.fit.soleva.core.repository.PaymentRepository;
import iuh.fit.soleva.core.repository.RefundRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reconciles incoming bank transfer signals (from either Push webhooks or Pull sync)
 * against SOLEVA QR payments using idempotent payment_events and deadlock-safe locking.
 */
@Service
public class BankHookReconciliationService {
    private static final Logger log = LoggerFactory.getLogger(BankHookReconciliationService.class);
    public static final String EVENT_SOURCE = "BANKHOOK_MB";

    private static final Pattern REFERENCE_CANDIDATE_PATTERN = Pattern.compile(
            "(?<![A-Z0-9])(?:SLV|ORD|ORDER)[- ]?[A-Z0-9]{6,36}(?:[- ]?R\\d+)?(?![A-Z0-9])",
            Pattern.CASE_INSENSITIVE
    );

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final CheckoutDataRepository data;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate tx;
    private final boolean autoConfirmOrder;

    public BankHookReconciliationService(PaymentRepository paymentRepository,
                                         RefundRepository refundRepository,
                                         CheckoutDataRepository data,
                                         ObjectMapper objectMapper,
                                         TransactionTemplate tx) {
        this(paymentRepository, refundRepository, data, objectMapper, tx, true);
    }

    @Autowired
    public BankHookReconciliationService(PaymentRepository paymentRepository,
                                         RefundRepository refundRepository,
                                         CheckoutDataRepository data,
                                         ObjectMapper objectMapper,
                                         TransactionTemplate tx,
                                         @Value("${soleva.payment.bankhook.auto-confirm-order:true}") boolean autoConfirmOrder) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.data = data;
        this.objectMapper = objectMapper;
        this.tx = tx;
        this.autoConfirmOrder = autoConfirmOrder;
    }

    public ReconcileResult reconcile(BankTransactionSignal signal, String channel, String rawPayload) {
        if (signal == null || !"in".equalsIgnoreCase(signal.transferType())
                || signal.transferAmount() == null || signal.transferAmount().signum() <= 0) {
            return new ReconcileResult("IGNORED", "Bỏ qua giao dịch không phải tiền vào hợp lệ.", null, null, null, null);
        }

        List<String> candidates = extractCandidates(signal);
        if (candidates.isEmpty()) {
            return new ReconcileResult("UNMATCHED", "Không tìm thấy mã đơn hoặc mã tham chiếu SOLEVA trong nội dung chuyển khoản.", null, null, null, null);
        }

        TargetMatch target = findTargetPayment(candidates);
        if (target == null) {
            return new ReconcileResult("UNMATCHED", "Không có thanh toán nào khớp với mã tham chiếu trong giao dịch.", null, null, null, candidates.getFirst());
        }

        String eventKey = buildExternalEventKey(signal);
        String storedPayload = buildStoredPayload(signal, channel, rawPayload);

        return tx.execute(status -> processLocked(target, signal, eventKey, storedPayload));
    }

    private ReconcileResult processLocked(TargetMatch target,
                                          BankTransactionSignal signal,
                                          String eventKey,
                                          String storedPayload) {
        data.one("SELECT id FROM users WHERE id=? FOR UPDATE", target.userId());
        var order = data.one("SELECT id, user_id, order_code, status, recipient_email, recipient_name, total_amount, version FROM orders WHERE id=? FOR UPDATE",
                target.orderId());
        if (order == null) {
            return new ReconcileResult("UNMATCHED", "Không tìm thấy đơn hàng.", null, target.orderId(), target.orderCode(), target.reference());
        }
        Payment payment = paymentRepository.findByIdForUpdate(target.paymentId()).orElse(null);
        if (payment == null) {
            return new ReconcileResult("UNMATCHED", "Không tìm thấy bản ghi thanh toán.", target.paymentId(), target.orderId(), target.orderCode(), target.reference());
        }

        var existingEvent = data.one(
                "SELECT payment_id, processing_status, event_type FROM payment_events WHERE source=? AND external_event_key=?",
                EVENT_SOURCE, eventKey
        );
        if (existingEvent != null) {
            long existingPaymentId = ((Number) existingEvent.get("payment_id")).longValue();
            if (existingPaymentId != payment.getId()) {
                log.warn("BankHook event key {} already bound to payment {} (rejected for payment {})",
                        eventKey, existingPaymentId, payment.getId());
                return new ReconcileResult("REJECTED", "Mã giao dịch ngân hàng đã được gán cho thanh toán khác.",
                        payment.getId(), target.orderId(), target.orderCode(), payment.getReference());
            }
            return new ReconcileResult("DUPLICATE", "Giao dịch ngân hàng này đã được đối soát trước đó.",
                    payment.getId(), target.orderId(), target.orderCode(), payment.getReference());
        }

        if (payment.getMethod() != PaymentMethod.BANK_QR) {
            recordEvent(payment, "METHOD_MISMATCH", eventKey, signal.transferAmount(), storedPayload, "REJECTED");
            return new ReconcileResult("REJECTED", "Đơn hàng không sử dụng phương thức chuyển khoản QR.",
                    payment.getId(), target.orderId(), target.orderCode(), payment.getReference());
        }

        if (!normalizeReferenceToken(target.reference()).equals(normalizeReferenceToken(payment.getReference()))
                || target.matchedWithoutRevision() && payment.getPaymentRevision() != null && payment.getPaymentRevision() > 0) {
            recordEvent(payment, "STALE_REFERENCE", eventKey, signal.transferAmount(), storedPayload, "REJECTED");
            return new ReconcileResult("REJECTED", "Mã thanh toán đã thay đổi; cần đối soát đúng mã hiện tại của đơn.",
                    payment.getId(), target.orderId(), target.orderCode(), payment.getReference());
        }

        boolean amountMatched = signal.transferAmount().compareTo(payment.getAmount()) == 0;
        String orderStatus = String.valueOf(order.get("status"));
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);

        if (("PENDING_CONFIRMATION".equals(orderStatus) || "CONFIRMED".equals(orderStatus))
                && payment.getStatus() == PaymentStatus.UNPAID) {
            if (!amountMatched) {
                recordEvent(payment, "AMOUNT_MISMATCH", eventKey, signal.transferAmount(), storedPayload, "REJECTED");
                return new ReconcileResult("AMOUNT_MISMATCH", "Số tiền chuyển khoản không khớp số tiền cần thanh toán.",
                        payment.getId(), target.orderId(), target.orderCode(), payment.getReference());
            }
            if (payment.getDueAt() != null && !payment.getDueAt().isAfter(nowUtc)) {
                // Leave eventKey unconsumed so once expireQrOrders() cancels the order, the next sync transitions it to REFUND_PENDING.
                return new ReconcileResult("EXPIRED_QR", "Mã QR đã quá hạn; chờ hệ thống hủy đơn để ghi nhận hoàn tiền.",
                        payment.getId(), target.orderId(), target.orderCode(), payment.getReference());
            }

            payment.setStatus(PaymentStatus.PAID);
            payment.setConfirmedAt(nowUtc);
            payment.setConfirmedBy(null);
            paymentRepository.saveAndFlush(payment);
            recordEvent(payment, "PAYMENT_RECEIVED", eventKey, signal.transferAmount(), storedPayload, "PROCESSED");

            if (autoConfirmOrder && "PENDING_CONFIRMATION".equals(orderStatus)) {
                autoConfirmPaidOrder(order, eventKey, nowUtc);
            }
            return new ReconcileResult("PAID", "Đã tự động xác nhận thanh toán QR.",
                    payment.getId(), target.orderId(), target.orderCode(), payment.getReference());
        }

        if ("CANCELLED".equals(orderStatus) && payment.getStatus() == PaymentStatus.CANCELLED) {
            if (!amountMatched) {
                recordEvent(payment, "AMOUNT_MISMATCH", eventKey, signal.transferAmount(), storedPayload, "REJECTED");
                return new ReconcileResult("AMOUNT_MISMATCH", "Tiền đến muộn nhưng số tiền không khớp đơn đã hủy.",
                        payment.getId(), target.orderId(), target.orderCode(), payment.getReference());
            }
            String refundKey = "late-receipt-" + payment.getId();
            if (refundRepository.findByOperationKey(refundKey).isEmpty()) {
                refundRepository.save(Refund.builder()
                        .paymentId(payment.getId())
                        .operationKey(refundKey)
                        .amount(payment.getAmount())
                        .reason("Nhận tiền chuyển khoản QR sau khi đơn đã hủy (" + eventKey + "); không khôi phục đơn/tồn kho.")
                        .status(RefundStatus.PENDING)
                        .build());
            }
            payment.setStatus(PaymentStatus.REFUND_PENDING);
            payment.setConfirmedAt(nowUtc);
            payment.setConfirmedBy(null);
            paymentRepository.saveAndFlush(payment);
            recordEvent(payment, "LATE_RECEIPT", eventKey, signal.transferAmount(), storedPayload, "PROCESSED");
            return new ReconcileResult("LATE_RECEIPT_REFUND_PENDING",
                    "Đơn đã hủy trước đó; hệ thống đã chuyển sang chờ hoàn tiền.",
                    payment.getId(), target.orderId(), target.orderCode(), payment.getReference());
        }

        if (payment.getStatus() == PaymentStatus.PAID
                || payment.getStatus() == PaymentStatus.REFUND_PENDING
                || payment.getStatus() == PaymentStatus.REFUNDED) {
            recordEvent(payment, "DUPLICATE_TRANSFER_REJECTED", eventKey, signal.transferAmount(), storedPayload, "REJECTED");
            return new ReconcileResult("REJECTED", "Thanh toán của đơn đã được ghi nhận trước đó.",
                    payment.getId(), target.orderId(), target.orderCode(), payment.getReference());
        }

        recordEvent(payment, "INVALID_ORDER_STATE", eventKey, signal.transferAmount(), storedPayload, "REJECTED");
        return new ReconcileResult("REJECTED", "Trạng thái đơn hàng/thanh toán không hợp lệ để đối soát.",
                payment.getId(), target.orderId(), target.orderCode(), payment.getReference());
    }

    private void autoConfirmPaidOrder(Map<String, Object> order, String eventKey, LocalDateTime nowUtc) {
        long orderId = ((Number) order.get("id")).longValue();
        String orderCode = String.valueOf(order.get("order_code"));
        long currentVersion = ((Number) order.get("version")).longValue();
        int updated = data.update(
                "UPDATE orders SET status='CONFIRMED', updated_at=?, version=version+1 WHERE id=? AND status='PENDING_CONFIRMATION'",
                nowUtc, orderId
        );
        if (updated != 1) {
            return;
        }
        String reason = "Tự động xác nhận sau khi nhận thanh toán QR (" + eventKey + ")";
        data.update(
                "INSERT INTO order_status_history(order_id,from_status,to_status,actor_id,actor_name_snapshot,reason) VALUES(?,?,?,?,?,?)",
                orderId, "PENDING_CONFIRMATION", "CONFIRMED", null, "Hệ thống (BankHook)", reason
        );
        data.update(
                "INSERT INTO audit_logs(actor_id,action,entity_type,entity_id,change_summary) VALUES(?,?,?,?,?)",
                null, "ORDER_CONFIRMED", "ORDER", String.valueOf(orderId),
                encodeJson(Map.of("reason", reason, "from", "PENDING_CONFIRMATION", "to", "CONFIRMED", "version", currentVersion + 1))
        );
        data.update(
                "INSERT IGNORE INTO email_outbox(event_key,user_id,template_code,recipient_email,payload) VALUES(?,?,?,?,?)",
                "bankhook-confirmed-" + orderId,
                order.get("user_id"),
                "ORDER_UPDATED",
                order.get("recipient_email"),
                encodeJson(Map.of(
                        "orderId", String.valueOf(orderId),
                        "orderCode", orderCode,
                        "fullName", order.get("recipient_name") == null ? "" : String.valueOf(order.get("recipient_name")),
                        "totalAmount", ((BigDecimal) order.get("total_amount")).toPlainString(),
                        "status", "CONFIRMED"
                ))
        );
    }

    private void recordEvent(Payment payment,
                             String eventType,
                             String eventKey,
                             BigDecimal amount,
                             String payload,
                             String processingStatus) {
        data.update("""
                INSERT INTO payment_events(payment_id,source,external_event_key,event_type,amount,reference,payload,processing_status,processed_at)
                VALUES(?,?,?,?,?,?,?,?,UTC_TIMESTAMP(6))
                """,
                payment.getId(), EVENT_SOURCE, eventKey, eventType, amount,
                payment.getReference(), payload, processingStatus
        );
    }

    private TargetMatch findTargetPayment(List<String> candidates) {
        for (String candidate : candidates) {
            var exact = data.one("""
                    SELECT p.id AS payment_id, p.order_id, o.user_id, o.order_code, p.reference, p.payment_revision
                    FROM payments p
                    JOIN orders o ON o.id = p.order_id
                    WHERE UPPER(REPLACE(p.reference, '-', '')) = ?
                    """, candidate);
            if (exact != null) {
                return toMatch(exact, false);
            }
        }
        for (String candidate : candidates) {
            var fallback = data.one("""
                    SELECT p.id AS payment_id, p.order_id, o.user_id, o.order_code, p.reference, p.payment_revision
                    FROM payments p
                    JOIN orders o ON o.id = p.order_id
                    WHERE UPPER(REPLACE(o.order_code, '-', '')) = ?
                    """, candidate);
            if (fallback != null) {
                return toMatch(fallback, true);
            }
        }
        return null;
    }

    private TargetMatch toMatch(Map<String, Object> row, boolean withoutRevision) {
        return new TargetMatch(
                ((Number) row.get("payment_id")).longValue(),
                ((Number) row.get("order_id")).longValue(),
                ((Number) row.get("user_id")).longValue(),
                String.valueOf(row.get("order_code")),
                String.valueOf(row.get("reference")),
                withoutRevision
        );
    }

    static List<String> extractCandidates(BankTransactionSignal signal) {
        Set<String> found = new LinkedHashSet<>();
        collectTokens(signal.code(), found);
        collectTokens(signal.content(), found);
        collectTokens(signal.description(), found);
        return new ArrayList<>(found);
    }

    private static void collectTokens(String raw, Set<String> out) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        Matcher matcher = REFERENCE_CANDIDATE_PATTERN.matcher(raw);
        while (matcher.find()) {
            String normalized = normalizeReferenceToken(matcher.group());
            if (!normalized.isEmpty()) {
                out.add(normalized);
            }
        }
    }

    static String normalizeReferenceToken(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("-", "").replace(" ", "").trim().toUpperCase(Locale.ROOT);
    }

    private static String buildExternalEventKey(BankTransactionSignal signal) {
        if (signal.referenceCode() != null && !signal.referenceCode().isBlank()) {
            String cleanRef = signal.referenceCode().trim().toUpperCase(Locale.ROOT);
            return cleanRef.length() <= 150 ? "REF:" + cleanRef : "HASH:" + CheckoutPricingService.hash(cleanRef);
        }
        if (signal.id() != null) {
            return "TX:" + signal.id();
        }
        String fingerprint = String.join("|",
                String.valueOf(signal.transactionDate()),
                signal.transferAmount().toPlainString(),
                String.valueOf(signal.content()),
                String.valueOf(signal.description()));
        return "HASH:" + CheckoutPricingService.hash(fingerprint);
    }

    private String buildStoredPayload(BankTransactionSignal signal, String channel, String rawPayload) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("channel", channel);
        envelope.put("gateway", signal.gateway());
        envelope.put("transactionDate", signal.transactionDate());
        envelope.put("referenceCode", signal.referenceCode());
        envelope.put("raw", rawPayload == null ? signal : rawPayload);
        return encodeJson(envelope);
    }

    private String encodeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private record TargetMatch(
            long paymentId,
            long orderId,
            long userId,
            String orderCode,
            String reference,
            boolean matchedWithoutRevision
    ) {
    }
}
