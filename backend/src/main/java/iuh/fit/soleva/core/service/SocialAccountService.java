package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class SocialAccountService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final ExternalIdentityRepository identities;
    private final NotificationService notifications;

    public SocialAccountService(UserRepository users, RoleRepository roles,
                                ExternalIdentityRepository identities, NotificationService notifications) {
        this.users = users;
        this.roles = roles;
        this.identities = identities;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<String> linkedProviders(Long userId) {
        return identities.findByUserId(userId).stream()
                .map(ExternalIdentity::getProvider)
                .filter("google"::equals)
                .distinct().toList();
    }

    @Transactional(readOnly = true)
    public UserAccount activeUser(Long id, long securityVersion) {
        UserAccount user = users.findById(id).orElseThrow(SocialAccountService::accountUnavailable);
        if (!"ACTIVE".equals(user.getStatus()) || user.getSecurityVersion() != securityVersion) {
            throw accountUnavailable();
        }
        return user;
    }

    @Transactional
    public UserAccount loginOrRegister(String provider, String subject, String email, String displayName) {
        requireGoogle(provider);
        ExternalIdentity linked = identities.findByProviderAndSubject(provider, subject).orElse(null);
        if (linked != null) {
            UserAccount user = linked.getUser();
            if (!"ACTIVE".equals(user.getStatus())) throw accountUnavailable();
            return user;
        }
        String normalized = AccountService.normalizeEmail(email);
        if (users.existsByNormalizedEmail(normalized)) {
            throw new ApiException(HttpStatus.CONFLICT, "SOCIAL_LINK_REQUIRED",
                    "Email này đã có tài khoản SOLEVA. Hãy đăng nhập bằng mật khẩu rồi liên kết tài khoản.");
        }
        Role customer = roles.findByCode("CUSTOMER").orElseThrow(() ->
                new IllegalStateException("CUSTOMER role is missing from schema seed"));
        UserAccount user = new UserAccount();
        user.setRole(customer);
        user.setEmail(email.trim());
        user.setNormalizedEmail(normalized);
        String name = displayName == null || displayName.isBlank()
                ? normalized.substring(0, normalized.indexOf('@')) : displayName.trim();
        user.setFullName(name.substring(0, Math.min(name.length(), 160)));
        user.setStatus("ACTIVE");
        user.setCustomerGroup("NEW");
        users.saveAndFlush(user);
        saveIdentity(provider, subject, user);
        notifications.queueWelcome(user);
        return user;
    }

    @Transactional
    public UserAccount link(Long userId, long securityVersion, String provider, String subject) {
        requireGoogle(provider);
        UserAccount user = activeUser(userId, securityVersion);
        ExternalIdentity linked = identities.findByProviderAndSubject(provider, subject).orElse(null);
        if (linked != null) {
            if (!linked.getUser().getId().equals(userId)) {
                throw new ApiException(HttpStatus.CONFLICT, "SOCIAL_ALREADY_LINKED",
                        "Tài khoản mạng xã hội này đã liên kết với một tài khoản khác.");
            }
            return user;
        }
        boolean providerAlreadyLinked = identities.findByUserId(userId).stream()
                .anyMatch(identity -> provider.equals(identity.getProvider()));
        if (providerAlreadyLinked) {
            throw new ApiException(HttpStatus.CONFLICT, "SOCIAL_PROVIDER_ALREADY_LINKED",
                    "Tài khoản SOLEVA đã liên kết với một tài khoản của nhà cung cấp này.");
        }
        saveIdentity(provider, subject, user);
        return user;
    }

    private void saveIdentity(String provider, String subject, UserAccount user) {
        ExternalIdentity identity = new ExternalIdentity();
        identity.setProvider(provider);
        identity.setSubject(subject);
        identity.setUser(user);
        identities.saveAndFlush(identity);
    }

    private static ApiException accountUnavailable() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_UNAVAILABLE",
                "Tài khoản không còn hoạt động. Vui lòng đăng nhập lại.");
    }

    private static void requireGoogle(String provider) {
        if (!"google".equals(provider)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "SOCIAL_PROVIDER_UNAVAILABLE",
                    "Nhà cung cấp đăng nhập này chưa được cấu hình.");
        }
    }
}
