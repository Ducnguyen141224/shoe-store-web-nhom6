package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.ShippingWebhookDtos.Result;
import iuh.fit.soleva.core.dto.ShippingWebhookDtos.Signal;
import iuh.fit.soleva.core.service.CatalogException;
import iuh.fit.soleva.core.service.ShippingWebhookService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Receives carrier delivery status callbacks (simulated via Postman) secured by API key. */
@RestController
@RequestMapping("/api/v1/webhooks")
public class ShippingWebhookController {
    private final ShippingWebhookService shippingWebhook;
    private final String webhookApiKey;

    public ShippingWebhookController(
            ShippingWebhookService shippingWebhook,
            @Value("${soleva.shipping.webhook-api-key:}") String webhookApiKey
    ) {
        this.shippingWebhook = shippingWebhook;
        this.webhookApiKey = webhookApiKey == null ? "" : webhookApiKey.trim();
    }

    @PostMapping("/shipping")
    public Result receive(
            @Valid @RequestBody Signal signal,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Shipping-Key", required = false) String shippingKey
    ) {
        if (webhookApiKey.isEmpty()) {
            throw new CatalogException(503, "WEBHOOK_NOT_CONFIGURED", "Chưa cấu hình khóa xác thực webhook vận chuyển.");
        }
        String candidate = extractKey(authorization, shippingKey);
        if (candidate == null || !MessageDigest.isEqual(
                candidate.getBytes(StandardCharsets.UTF_8),
                webhookApiKey.getBytes(StandardCharsets.UTF_8))) {
            throw new CatalogException(401, "UNAUTHORIZED", "Khóa xác thực webhook vận chuyển không hợp lệ.");
        }
        return shippingWebhook.process(signal);
    }

    private static String extractKey(String authorization, String shippingKey) {
        if (shippingKey != null && !shippingKey.isBlank()) {
            return shippingKey.trim();
        }
        if (authorization == null) {
            return null;
        }
        String trimmed = authorization.trim();
        if (trimmed.length() < 7 || !trimmed.regionMatches(true, 0, "Apikey ", 0, 7)) {
            return null;
        }
        return trimmed.substring(7).trim();
    }
}
