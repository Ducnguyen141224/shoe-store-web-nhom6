package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.BankHookDtos.BankTransactionSignal;
import iuh.fit.soleva.core.dto.BankHookDtos.ReconcileResult;
import iuh.fit.soleva.core.dto.BankHookDtos.SyncSummary;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Pulls incoming bank transfer transactions from a fixed BankHook server/worker URL.
 * Allows local or private backends to reconcile payments without needing a public callback URL.
 */
@Service
public class BankHookSyncService {
    private static final Logger log = LoggerFactory.getLogger(BankHookSyncService.class);

    private final BankHookReconciliationService reconciliation;
    private final CheckoutDataRepository data;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final boolean syncEnabled;
    private final String baseUrl;
    private final String adminApiKey;
    private long catchUpPaymentId;
    private long nextCatchUpAt;

    @Value("${soleva.payment.bankhook.catch-up-ms:60000}")
    private long catchUpMs = 60000;

    public BankHookSyncService(
            BankHookReconciliationService reconciliation,
            CheckoutDataRepository data,
            ObjectMapper objectMapper,
            @Value("${soleva.payment.bankhook.sync-enabled:false}") boolean syncEnabled,
            @Value("${soleva.payment.bankhook.base-url:}") String baseUrl,
            @Value("${soleva.payment.bankhook.admin-api-key:}") String adminApiKey
    ) {
        this.reconciliation = reconciliation;
        this.data = data;
        this.objectMapper = objectMapper;
        this.syncEnabled = syncEnabled;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        this.adminApiKey = adminApiKey == null ? "" : adminApiKey.trim();

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    @Scheduled(fixedDelayString = "${soleva.payment.bankhook.poll-ms:4000}")
    public void pollPendingBankQr() {
        if (!syncEnabled || baseUrl.isBlank()) {
            return;
        }
        try {
            if (!hasUnresolvedQr()) {
                return;
            }
            SyncSummary summary = syncNow();
            if (summary.paid() > 0 || summary.lateReceipts() > 0) {
                log.info("BankHook pull sync reconciled paid={}, lateReceipts={}", summary.paid(), summary.lateReceipts());
            }
        } catch (Exception ex) {
            log.warn("BankHook pull sync skipped ({})", ex.getClass().getSimpleName());
        }
    }

    public synchronized SyncSummary syncNow() {
        if (baseUrl.isBlank()) {
            return new SyncSummary(0, 0, 0, 0, 0, 0);
        }
        Map<String, ItemNode> unique = new LinkedHashMap<>();
        addItems(unique, fetchTransactions(null));
        // The deployed Worker supports orderCode filtering, but not cursor pagination.
        // Revisit unresolved payments in bounded batches so an offline period cannot hide an older transfer.
        if (System.currentTimeMillis() >= nextCatchUpAt) {
            try {
                var targets = catchUpTargets(catchUpPaymentId);
                if (targets.isEmpty() && catchUpPaymentId != 0) {
                    catchUpPaymentId = 0;
                    targets = catchUpTargets(0);
                }
                for (var target : targets) {
                    String reference = String.valueOf(target.get("reference"));
                    String orderCode = String.valueOf(target.get("order_code"));
                    addItems(unique, fetchTransactions(reference));
                    if (!orderCode.equals(reference)) addItems(unique, fetchTransactions(orderCode));
                }
                // Advance only after every lookup succeeds; a network failure is retried next time.
                if (!targets.isEmpty()) catchUpPaymentId = ((Number) targets.getLast().get("id")).longValue();
            } catch (RuntimeException error) {
                log.warn("BankHook catch-up will retry ({})", error.getClass().getSimpleName());
            }
            nextCatchUpAt = System.currentTimeMillis() + Math.max(1000, catchUpMs);
        }
        List<ItemNode> items = new ArrayList<>(unique.values());

        int paid = 0;
        int lateReceipts = 0;
        int duplicates = 0;
        int unmatched = 0;
        int rejected = 0;

        for (ItemNode item : items) {
            ReconcileResult result = reconciliation.reconcile(item.signal(), "pull", item.rawJson());
            switch (result.status()) {
                case "PAID" -> paid++;
                case "LATE_RECEIPT_REFUND_PENDING" -> lateReceipts++;
                case "DUPLICATE" -> duplicates++;
                case "UNMATCHED" -> unmatched++;
                case "IGNORED", "EXPIRED_QR" -> { }
                default -> rejected++;
            }
        }
        return new SyncSummary(items.size(), paid, lateReceipts, duplicates, unmatched, rejected);
    }

    private List<ItemNode> fetchTransactions(String orderCode) {
        var uri = UriComponentsBuilder.fromUriString(baseUrl + "/api/v1/transactions")
                .queryParam("limit", 200);
        if (orderCode != null) uri.queryParam("orderCode", orderCode);
        String url = uri.build().encode().toUriString();
        RestClient.RequestHeadersSpec<?> request = restClient.get().uri(url);
        if (!adminApiKey.isBlank()) {
            request = request.header("X-Admin-Key", adminApiKey);
        }

        String responseBody = request.retrieve().body(String.class);
        if (responseBody == null || responseBody.isBlank()) {
            throw new IllegalStateException("BankHook trả về phản hồi trống; sẽ thử đồng bộ lại.");
        }

        List<ItemNode> items = parseItems(responseBody);
        // BankHook lists newest first; process oldest to newest so sequence is deterministic.
        Collections.reverse(items);

        return items;
    }

    private void addItems(Map<String, ItemNode> unique, List<ItemNode> items) {
        for (ItemNode item : items) unique.putIfAbsent(item.rawJson(), item);
    }

    private List<Map<String,Object>> catchUpTargets(long afterId) {
        return data.query("""
                SELECT p.id,p.reference,o.order_code FROM payments p JOIN orders o ON o.id=p.order_id
                WHERE p.id>? AND (
                    (p.method='BANK_QR'
                      AND (p.status='UNPAID'
                           OR (o.status='CANCELLED' AND p.status='CANCELLED'
                               AND o.updated_at >= DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 7 DAY))))
                    OR (p.method='COD' AND p.status='UNPAID' AND p.payment_revision>0
                        AND o.status IN ('PENDING_CONFIRMATION','CONFIRMED')
                        AND o.ordered_at >= DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 DAY))
                )
                ORDER BY p.id LIMIT 10
                """, afterId);
    }

    private boolean hasUnresolvedQr() {
        var row = data.one("""
                SELECT COUNT(*) AS n
                FROM payments p
                JOIN orders o ON o.id = p.order_id
                WHERE (p.method = 'BANK_QR'
                       AND (p.status = 'UNPAID'
                            OR (o.status = 'CANCELLED' AND p.status = 'CANCELLED'
                                AND o.updated_at >= DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 7 DAY))))
                   OR (p.method = 'COD' AND p.status = 'UNPAID' AND p.payment_revision > 0
                       AND o.status IN ('PENDING_CONFIRMATION','CONFIRMED')
                       AND o.ordered_at >= DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 2 DAY))
                """);
        return row != null && ((Number) row.get("n")).longValue() > 0;
    }

    private List<ItemNode> parseItems(String body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode itemsNode = root.path("items");
            if (!itemsNode.isArray()) {
                throw new IllegalStateException("BankHook thiếu danh sách giao dịch.");
            }
            List<ItemNode> items = new ArrayList<>();
            for (JsonNode node : itemsNode) {
                BankTransactionSignal signal = objectMapper.treeToValue(node, BankTransactionSignal.class);
                items.add(new ItemNode(signal, node.toString()));
            }
            return items;
        } catch (Exception ex) {
            throw new IllegalStateException("Không đọc được phản hồi từ BankHook.", ex);
        }
    }

    private record ItemNode(BankTransactionSignal signal, String rawJson) {
    }
}
