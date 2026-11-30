package iuh.fit.soleva.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.BankHookDtos.BankTransactionSignal;
import iuh.fit.soleva.core.dto.BankHookDtos.ReconcileResult;
import iuh.fit.soleva.core.service.BankHookReconciliationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Receives direct BankHook / SePay-compatible push webhooks secured by API key and HMAC-SHA256. */
@RestController
@RequestMapping("/api/v1/webhooks")
public class BankWebhookController {
    private static final long MAX_TIMESTAMP_SKEW_SECONDS = 300;

    private final BankHookReconciliationService reconciliation;
    private final ObjectMapper objectMapper;
    private final String webhookApiKey;
    private final String webhookSecret;

    public BankWebhookController(
            BankHookReconciliationService reconciliation,
            ObjectMapper objectMapper,
            @Value("${soleva.payment.bankhook.webhook-api-key:}") String webhookApiKey,
            @Value("${soleva.payment.bankhook.webhook-secret:}") String webhookSecret
    ) {
        this.reconciliation = reconciliation;
        this.objectMapper = objectMapper;
        this.webhookApiKey = webhookApiKey == null ? "" : webhookApiKey.trim();
        this.webhookSecret = webhookSecret == null ? "" : webhookSecret.trim();
    }

    @PostMapping("/bankhook")
    public ResponseEntity<Map<String, Object>> receive(
            @RequestBody String rawBody,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-BankHook-Timestamp", required = false) String timestampHeader,
            @RequestHeader(value = "X-BankHook-Signature", required = false) String signatureHeader
    ) {
        if (webhookApiKey.isEmpty() && webhookSecret.isEmpty()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("success", false, "error", "WEBHOOK_NOT_CONFIGURED"));
        }

        if (!webhookApiKey.isEmpty() && !validApiKey(authorization, webhookApiKey)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "error", "UNAUTHORIZED"));
        }

        if (!webhookSecret.isEmpty() && !validHmac(timestampHeader, signatureHeader, rawBody, webhookSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "error", "INVALID_SIGNATURE"));
        }

        BankTransactionSignal signal;
        try {
            signal = objectMapper.readValue(rawBody, BankTransactionSignal.class);
        } catch (Exception ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "error", "INVALID_PAYLOAD"));
        }

        ReconcileResult result = reconciliation.reconcile(signal, "push", rawBody);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("status", result.status());
        body.put("message", result.message());
        if (result.orderCode() != null) {
            body.put("orderCode", result.orderCode());
        }
        if (result.reference() != null) {
            body.put("reference", result.reference());
        }
        return ResponseEntity.ok(body);
    }

    private static boolean validApiKey(String authorization, String expectedKey) {
        if (authorization == null) {
            return false;
        }
        String trimmed = authorization.trim();
        if (trimmed.length() < 7 || !trimmed.regionMatches(true, 0, "Apikey ", 0, 7)) {
            return false;
        }
        String candidate = trimmed.substring(7).trim();
        return MessageDigest.isEqual(
                candidate.getBytes(StandardCharsets.UTF_8),
                expectedKey.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static boolean validHmac(String timestampHeader, String signatureHeader, String rawBody, String secret) {
        if (timestampHeader == null || signatureHeader == null) {
            return false;
        }
        long timestamp;
        try {
            timestamp = Long.parseLong(timestampHeader.trim());
        } catch (NumberFormatException ex) {
            return false;
        }
        long now = Instant.now().getEpochSecond();
        if (Math.abs(now - timestamp) > MAX_TIMESTAMP_SKEW_SECONDS) {
            return false;
        }
        String normalizedSig = signatureHeader.trim().toLowerCase(Locale.ROOT);
        if (!normalizedSig.startsWith("sha256=")) {
            return false;
        }
        String providedHex = normalizedSig.substring("sha256=".length());
        if (!providedHex.matches("^[0-9a-f]{64}$")) {
            return false;
        }
        String expectedHex = computeHmacSha256Hex(secret, timestampHeader.trim() + "." + rawBody);
        return MessageDigest.isEqual(
                providedHex.getBytes(StandardCharsets.US_ASCII),
                expectedHex.getBytes(StandardCharsets.US_ASCII)
        );
    }

    public static String computeHmacSha256Hex(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot compute HMAC-SHA256", ex);
        }
    }
}
