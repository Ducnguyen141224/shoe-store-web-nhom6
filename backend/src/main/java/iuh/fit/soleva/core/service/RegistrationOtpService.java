package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AuthDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mail.RegistrationOtpMailer;
import iuh.fit.soleva.infrastructure.mail.TokenPayloadCipher;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
public class RegistrationOtpService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final RegistrationChallengeRepository challenges;
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwords;
    private final TokenPayloadCipher cipher;
    private final RegistrationOtpMailer mailer;
    private final NotificationService notifications;

    public RegistrationOtpService(RegistrationChallengeRepository challenges, UserRepository users,
                                  RoleRepository roles, PasswordEncoder passwords,
                                  TokenPayloadCipher cipher, RegistrationOtpMailer mailer,
                                  NotificationService notifications) {
        this.challenges = challenges;
        this.users = users;
        this.roles = roles;
        this.passwords = passwords;
        this.cipher = cipher;
        this.mailer = mailer;
        this.notifications = notifications;
    }

    @Transactional
    public void begin(RegisterRequest request) {
        if (!request.password().equals(request.confirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_CONFIRMATION",
                    "Mật khẩu xác nhận không khớp.");
        }
        mailer.requireReady();
        cipher.requireKey();
        String normalized = AccountService.normalizeEmail(request.email());
        if (users.existsByNormalizedEmail(normalized)) throw duplicateEmail();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        RegistrationChallenge challenge = challenges.findByNormalizedEmail(normalized)
                .orElseGet(RegistrationChallenge::new);
        checkSendAllowed(challenge, now);
        challenge.setFullName(request.fullName().trim());
        challenge.setEmail(request.email().trim());
        challenge.setNormalizedEmail(normalized);
        challenge.setPhone(request.phone().trim());
        challenge.setPasswordHash(passwords.encode(request.password()));
        issue(challenge, now);
    }

    @Transactional
    public void resend(String email) {
        mailer.requireReady();
        cipher.requireKey();
        RegistrationChallenge challenge = challenges.findByNormalizedEmail(
                AccountService.normalizeEmail(email)).orElseThrow(RegistrationOtpService::missingChallenge);
        if (users.existsByNormalizedEmail(challenge.getNormalizedEmail())) throw duplicateEmail();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (challenge.getAttempts() >= 5 && challenge.getExpiresAt().isAfter(now)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_ATTEMPTS_EXCEEDED",
                    "Bạn đã nhập sai quá 5 lần. Hãy đợi mã hết hạn để yêu cầu mã mới.");
        }
        checkSendAllowed(challenge, now);
        issue(challenge, now);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public UserView verify(String email, String submittedCode) {
        RegistrationChallenge challenge = challenges.findByNormalizedEmail(
                AccountService.normalizeEmail(email)).orElseThrow(RegistrationOtpService::missingChallenge);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (!challenge.getExpiresAt().isAfter(now)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_EXPIRED",
                    "Mã đã hết hạn. Vui lòng gửi lại mã.");
        }
        if (challenge.getAttempts() >= 5) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_ATTEMPTS_EXCEEDED",
                    "Bạn đã nhập sai quá 5 lần. Hãy đợi mã hết hạn để yêu cầu mã mới.");
        }
        byte[] actual = cipher.decrypt(challenge.getEncryptedCode()).getBytes(StandardCharsets.US_ASCII);
        byte[] submitted = submittedCode.getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(actual, submitted)) {
            challenge.setAttempts(challenge.getAttempts() + 1);
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID",
                    "Mã xác thực không đúng.");
        }
        if (users.existsByNormalizedEmail(challenge.getNormalizedEmail())) throw duplicateEmail();
        Role customer = roles.findByCode("CUSTOMER").orElseThrow(() ->
                new IllegalStateException("CUSTOMER role is missing from schema seed"));
        UserAccount user = new UserAccount();
        user.setRole(customer);
        user.setFullName(challenge.getFullName());
        user.setEmail(challenge.getEmail());
        user.setNormalizedEmail(challenge.getNormalizedEmail());
        user.setPhone(challenge.getPhone());
        user.setPasswordHash(challenge.getPasswordHash());
        user.setStatus("ACTIVE");
        user.setCustomerGroup("NEW");
        users.saveAndFlush(user);
        challenges.delete(challenge);
        notifications.queueWelcome(user);
        return AccountService.view(user);
    }

    @Scheduled(fixedDelay = 86_400_000)
    @Transactional
    public void discardOldChallenges() {
        challenges.deleteExpiredBefore(LocalDateTime.now(ZoneOffset.UTC).minusDays(1));
    }

    private void issue(RegistrationChallenge challenge, LocalDateTime now) {
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        challenge.setEncryptedCode(cipher.encrypt(code));
        challenge.setExpiresAt(now.plusMinutes(10));
        challenge.setLastSentAt(now);
        challenge.setAttempts(0);
        challenges.saveAndFlush(challenge);
        mailer.send(challenge.getEmail(), challenge.getFullName(), code);
    }

    private static void checkSendAllowed(RegistrationChallenge challenge, LocalDateTime now) {
        if (challenge.getId() != null && challenge.getAttempts() >= 5 &&
                challenge.getExpiresAt().isAfter(now)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_ATTEMPTS_EXCEEDED",
                    "Bạn đã nhập sai quá 5 lần. Hãy đợi mã hết hạn để yêu cầu mã mới.");
        }
        if (challenge.getId() != null && challenge.getLastSentAt().plusSeconds(60).isAfter(now)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_RESEND_WAIT",
                    "Vui lòng đợi 60 giây trước khi gửi lại mã.");
        }
        if (challenge.getId() == null || !challenge.getSendWindowStartedAt().plusHours(1).isAfter(now)) {
            challenge.setSendWindowStartedAt(now);
            challenge.setSendCount(1);
        } else if (challenge.getSendCount() >= 5) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_SEND_LIMIT",
                    "Bạn đã yêu cầu quá nhiều mã. Vui lòng thử lại sau.");
        } else {
            challenge.setSendCount(challenge.getSendCount() + 1);
        }
    }

    private static ApiException missingChallenge() {
        return new ApiException(HttpStatus.NOT_FOUND, "OTP_REQUEST_NOT_FOUND",
                "Không tìm thấy yêu cầu đăng ký. Vui lòng đăng ký lại.");
    }

    private static ApiException duplicateEmail() {
        return new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email đã được sử dụng.");
    }
}
