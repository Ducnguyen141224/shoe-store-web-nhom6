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
            if (!hasPendingOrRecentCancelledQr()) {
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

    public SyncSummary syncNow() {
        if (baseUrl.isBlank()) {
            return new SyncSummary(0, 0, 0, 0, 0, 0);
        }
        String url = baseUrl + "/api/v1/transactions?limit=50";
        RestClient.RequestHeadersSpec<?> request = restClient.get().uri(url);
        if (!adminApiKey.isBlank()) {
            request = request.header("X-Admin-Key", adminApiKey);
        }

        String responseBody = request.retrieve().body(String.class);
        if (responseBody == null || responseBody.isBlank()) {
            return new SyncSummary(0, 0, 0, 0, 0, 0);
        }

        List<ItemNode> items = parseItems(responseBody);
        // BankHook lists newest first; process oldest to newest so sequence is deterministic.
        Collections.reverse(items);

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
                case "IGNORED", "EXPIRED_QR" -> {
                    // Ignore non-incoming rows or expired unpaid rows awaiting cancellation.
                }
                default -> rejected++;
            }
        }
        return new SyncSummary(items.size(), paid, lateReceipts, duplicates, unmatched, rejected);
    }

    private boolean hasPendingOrRecentCancelledQr() {
        var row = data.one("""
                SELECT COUNT(*) AS n
                FROM payments p
                JOIN orders o ON o.id = p.order_id
                WHERE p.method = 'BANK_QR'
                  AND (p.status = 'UNPAID'
                       OR (o.status = 'CANCELLED' AND p.status = 'CANCELLED' AND o.updated_at >= UTC_TIMESTAMP() - INTERVAL 24 HOUR))
                """);
        return row != null && ((Number) row.get("n")).longValue() > 0;
    }

    private List<ItemNode> parseItems(String body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode itemsNode = root.path("items");
            if (!itemsNode.isArray()) {
                return List.of();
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
