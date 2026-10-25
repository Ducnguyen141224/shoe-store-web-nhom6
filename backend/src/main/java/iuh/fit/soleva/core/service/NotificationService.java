package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.EmailOutboxRepository;
import iuh.fit.soleva.infrastructure.mail.TokenPayloadCipher;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

@Service
public class NotificationService {
    private final EmailOutboxRepository outbox;
    private final ObjectMapper mapper;
    private final TokenPayloadCipher cipher;
    private final String frontendUrl;
    private final boolean mailEnabled;
    private final String mailHost;
    private final String mailSender;

    public NotificationService(EmailOutboxRepository outbox, ObjectMapper mapper,
                               TokenPayloadCipher cipher,
                               @Value("${app.frontend-url:}") String frontendUrl,
                               @Value("${app.mail.enabled:false}") boolean mailEnabled,
                               @Value("${spring.mail.host:}") String mailHost,
                               @Value("${app.mail.from:}") String mailSender) {
        this.outbox = outbox;
        this.mapper = mapper;
        this.cipher = cipher;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
        this.mailEnabled = mailEnabled;
        this.mailHost = mailHost;
        this.mailSender = mailSender;
    }

    public void queueWelcome(UserAccount user) {
        queue("registration:" + user.getId(), user, "REGISTRATION", user.getEmail(),
                Map.of("fullName", user.getFullName()));
    }

    /** Called by the order service inside its transaction after an order is saved. */
    public void queueOrderConfirmation(long orderId, UserAccount user,
                                       String orderCode, BigDecimal totalAmount) {
        queue("order-confirmation:" + orderId, user, "ORDER_CONFIRMATION", user.getEmail(),
                Map.of("fullName", user.getFullName(), "orderCode", orderCode,
                        "totalAmount", totalAmount.toPlainString()));
    }

    public void requireActionMailConfiguration() {
        if (!mailEnabled || mailHost.isBlank() || mailSender.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_NOT_CONFIGURED",
                    "Email bảo mật chưa được cấu hình.");
        }
        cipher.requireKey();
        if (frontendUrl.isBlank()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "MAIL_NOT_CONFIGURED", "Chưa cấu hình địa chỉ giao diện cho email bảo mật.");
    }

    public void queueAction(PasswordActionToken token, String rawToken, String recipient) {
        requireActionMailConfiguration();
        String path = switch (token.getPurpose()) {
            case "RESET_PASSWORD" -> "/dat-lai-mat-khau";
            case "ACCEPT_INVITATION" -> "/chap-nhan-loi-moi";
            case "CHANGE_EMAIL" -> "/xac-nhan-email";
            default -> throw new IllegalArgumentException("Unknown token purpose");
        };
        String link = frontendUrl + path + "?token=" + rawToken;
        queue("account-action:" + token.getId(), token.getUser(), token.getPurpose(), recipient,
                Map.of("fullName", token.getUser().getFullName(), "encryptedLink", cipher.encrypt(link)));
    }

    private void queue(String eventKey, UserAccount user, String template,
                       String recipient, Map<String, String> payload) {
        if (outbox.existsByEventKey(eventKey)) return;
        EmailOutbox message = new EmailOutbox();
        message.setEventKey(eventKey);
        message.setUser(user);
        message.setTemplateCode(template);
        message.setRecipientEmail(recipient);
        try {
            message.setPayload(mapper.writeValueAsString(payload));
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Could not serialize email payload", error);
        }
        message.setNextAttemptAt(LocalDateTime.now(ZoneOffset.UTC));
        outbox.save(message);
    }
}
