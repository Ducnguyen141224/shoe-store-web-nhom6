package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.PasswordActionTokenRepository;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class ActionTokenService {
    private final PasswordActionTokenRepository tokens;
    private final NotificationService notifications;
    private final SecureRandom random = new SecureRandom();

    public ActionTokenService(PasswordActionTokenRepository tokens, NotificationService notifications) {
        this.tokens = tokens;
        this.notifications = notifications;
    }

    public void issue(UserAccount user, String purpose, String pendingEmail,
                      String recipient, Duration lifetime) {
        notifications.requireActionMailConfiguration();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        tokens.findByUserIdAndPurposeAndUsedAtIsNull(user.getId(), purpose)
                .forEach(previous -> previous.setUsedAt(now));
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        PasswordActionToken token = new PasswordActionToken();
        token.setUser(user);
        token.setPurpose(purpose);
        token.setTokenHash(hash(raw));
        token.setPendingEmail(pendingEmail);
        token.setExpiresAt(now.plus(lifetime));
        tokens.saveAndFlush(token);
        notifications.queueAction(token, raw, recipient);
    }

    public PasswordActionToken consume(String raw, String purpose) {
        PasswordActionToken token = tokens.findByTokenHashAndPurpose(hash(raw), purpose)
                .orElseThrow(ActionTokenService::invalidToken);
        if (token.getUsedAt() != null ||
                !token.getExpiresAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
            throw invalidToken();
        }
        token.setUsedAt(LocalDateTime.now(ZoneOffset.UTC));
        return token;
    }

    private static ApiException invalidToken() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN",
                "Liên kết không hợp lệ hoặc đã hết hạn.");
    }

    private static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 unavailable", error);
        }
    }
}
