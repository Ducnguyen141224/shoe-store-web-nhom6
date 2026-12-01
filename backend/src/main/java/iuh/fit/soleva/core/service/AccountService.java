package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AuthDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.util.Locale;

@Service
public class AccountService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwords;
    private final NotificationService notifications;
    private final ActionTokenService tokens;

    public AccountService(UserRepository users, RoleRepository roles, PasswordEncoder passwords,
                          NotificationService notifications, ActionTokenService tokens) {
        this.users = users;
        this.roles = roles;
        this.passwords = passwords;
        this.notifications = notifications;
        this.tokens = tokens;
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static UserView view(UserAccount user) {
        return new UserView(String.valueOf(user.getId()), user.getFullName(), user.getEmail(),
                user.getPhone(), user.getAddress(), user.getDateOfBirth(),
                user.getRole().getCode(), user.getStatus(), user.getCustomerGroup(),
                user.getPasswordHash() != null && !user.getPasswordHash().isBlank(),
                user.getRefundBankName(), user.getRefundAccountNumber(), user.getRefundAccountHolder());
    }

    public UserAccount requireUser(Long id) {
        return users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                "USER_NOT_FOUND", "Không tìm thấy tài khoản."));
    }

    @Transactional
    public UserView register(RegisterRequest request) {
        requireMatchingPasswords(request.password(), request.confirmPassword());
        String normalized = normalizeEmail(request.email());
        if (users.existsByNormalizedEmail(normalized)) throw duplicateEmail();
        Role customer = roles.findByCode("CUSTOMER").orElseThrow(() ->
                new IllegalStateException("CUSTOMER role is missing from schema seed"));
        UserAccount user = new UserAccount();
        user.setRole(customer);
        user.setFullName(request.fullName().trim());
        user.setEmail(request.email().trim());
        user.setNormalizedEmail(normalized);
        user.setPhone(request.phone().trim());
        user.setPasswordHash(passwords.encode(request.password()));
        user.setStatus("ACTIVE");
        user.setCustomerGroup("NEW");
        users.saveAndFlush(user);
        notifications.queueWelcome(user);
        return view(user);
    }

    @Transactional(readOnly = true)
    public UserView me(Long id) { return view(requireUser(id)); }

    @Transactional
    public UserView updateProfile(Long id, ProfileUpdateRequest request) {
        UserAccount user = requireUser(id);
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        user.setAddress(request.address() == null || request.address().isBlank() ? null : request.address().trim());
        user.setDateOfBirth(request.dateOfBirth());
        if (request.refundBankName() != null || request.refundAccountNumber() != null || request.refundAccountHolder() != null) {
            String bankName = request.refundBankName() == null || request.refundBankName().isBlank() ? null : request.refundBankName().trim();
            String accountNumber = request.refundAccountNumber() == null || request.refundAccountNumber().isBlank() ? null : request.refundAccountNumber().replaceAll("\\s+", "");
            String accountHolder = request.refundAccountHolder() == null || request.refundAccountHolder().isBlank() ? null : request.refundAccountHolder().trim();
            if (bankName == null && accountNumber == null && accountHolder == null) {
                user.setRefundBankName(null);
                user.setRefundAccountNumber(null);
                user.setRefundAccountHolder(null);
            } else {
                if (bankName == null || bankName.length() < 2 || bankName.length() > 160
                        || accountNumber == null || !accountNumber.matches("[A-Za-z0-9]{4,40}")
                        || accountHolder == null || accountHolder.length() < 2 || accountHolder.length() > 160) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REFUND_BANK",
                            "Vui lòng nhập đầy đủ ngân hàng, số tài khoản (4-40 ký tự chữ/số) và tên chủ tài khoản nhận hoàn, hoặc xóa trống cả 3.");
                }
                user.setRefundBankName(bankName);
                user.setRefundAccountNumber(accountNumber);
                user.setRefundAccountHolder(accountHolder);
            }
        }
        return view(user);
    }

    @Transactional
    public void changePassword(Long id, PasswordChangeRequest request) {
        requireMatchingPasswords(request.newPassword(), request.confirmPassword());
        UserAccount user = requireUser(id);
        if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_NOT_SET",
                    "Tài khoản chưa có mật khẩu SOLEVA. Hãy tạo mật khẩu qua email.");
        }
        if (!passwords.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_CURRENT_PASSWORD",
                    "Mật khẩu hiện tại không đúng.");
        }
        if (passwords.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_UNCHANGED",
                    "Mật khẩu mới phải khác mật khẩu hiện tại.");
        }
        user.setPasswordHash(passwords.encode(request.newPassword()));
        user.setSecurityVersion(user.getSecurityVersion() + 1);
    }

    @Transactional
    public void forgotPassword(String email) {
        notifications.requireActionMailConfiguration();
        users.findByNormalizedEmail(normalizeEmail(email))
                .filter(user -> "ACTIVE".equals(user.getStatus()))
                .ifPresent(user -> tokens.issue(user, "RESET_PASSWORD", null,
                        user.getEmail(), Duration.ofMinutes(30)));
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        requireMatchingPasswords(request.password(), request.confirmPassword());
        PasswordActionToken token = tokens.consume(request.token(), "RESET_PASSWORD");
        UserAccount user = token.getUser();
        if (!"ACTIVE".equals(user.getStatus())) throw new ApiException(HttpStatus.BAD_REQUEST,
                "ACCOUNT_UNAVAILABLE", "Tài khoản không còn hoạt động.");
        user.setPasswordHash(passwords.encode(request.password()));
        user.setSecurityVersion(user.getSecurityVersion() + 1);
    }

    @Transactional
    public void beginEmailChange(Long id, String newEmail) {
        UserAccount user = requireUser(id);
        String normalized = normalizeEmail(newEmail);
        if (normalized.equals(user.getNormalizedEmail())) throw new ApiException(
                HttpStatus.BAD_REQUEST, "EMAIL_UNCHANGED", "Email mới giống email hiện tại.");
        if (users.existsByNormalizedEmail(normalized)) throw duplicateEmail();
        tokens.issue(user, "CHANGE_EMAIL", newEmail.trim(), newEmail.trim(), Duration.ofHours(24));
    }

    @Transactional
    public void confirmEmailChange(Long requesterId, String rawToken) {
        PasswordActionToken token = tokens.consume(rawToken, "CHANGE_EMAIL");
        UserAccount user = token.getUser();
        if (!user.getId().equals(requesterId)) throw new ApiException(HttpStatus.BAD_REQUEST,
                "INVALID_TOKEN", "Liên kết không hợp lệ hoặc đã hết hạn.");
        if (!"ACTIVE".equals(user.getStatus())) throw new ApiException(HttpStatus.BAD_REQUEST,
                "ACCOUNT_UNAVAILABLE", "Tài khoản không còn hoạt động.");
        String normalized = normalizeEmail(token.getPendingEmail());
        if (users.existsByNormalizedEmail(normalized)) throw duplicateEmail();
        user.setEmail(token.getPendingEmail());
        user.setNormalizedEmail(normalized);
        user.setSecurityVersion(user.getSecurityVersion() + 1);
    }

    public void sendResetForAdmin(UserAccount user) {
        if (!"ACTIVE".equals(user.getStatus())) throw new ApiException(HttpStatus.CONFLICT,
                "ACCOUNT_UNAVAILABLE", "Chỉ gửi khôi phục cho tài khoản đang hoạt động.");
        tokens.issue(user, "RESET_PASSWORD", null, user.getEmail(), Duration.ofMinutes(30));
    }

    private static void requireMatchingPasswords(String password, String confirmation) {
        if (!password.equals(confirmation)) throw new ApiException(HttpStatus.BAD_REQUEST,
                "PASSWORD_CONFIRMATION", "Mật khẩu xác nhận không khớp.");
    }

    private static ApiException duplicateEmail() {
        return new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email đã được sử dụng.");
    }
}
