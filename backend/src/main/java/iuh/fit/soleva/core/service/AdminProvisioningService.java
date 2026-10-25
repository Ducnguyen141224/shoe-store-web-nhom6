package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.Role;
import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.repository.RoleRepository;
import iuh.fit.soleva.core.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminProvisioningService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwords;

    public AdminProvisioningService(UserRepository users, RoleRepository roles,
                                    PasswordEncoder passwords) {
        this.users = users;
        this.roles = roles;
        this.passwords = passwords;
    }

    @Transactional
    public void create(String email, String fullName, String password) {
        if (email == null || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") ||
                email.length() > 254) throw new IllegalArgumentException("Valid ADMIN_BOOTSTRAP_EMAIL is required");
        if (fullName == null || fullName.isBlank() || fullName.length() > 160) {
            throw new IllegalArgumentException("Valid ADMIN_BOOTSTRAP_FULL_NAME is required");
        }
        if (password == null || password.length() < 8 || password.length() > 128) {
            throw new IllegalArgumentException("ADMIN_BOOTSTRAP_PASSWORD must have 8-128 characters");
        }
        String normalized = AccountService.normalizeEmail(email);
        if (users.existsByNormalizedEmail(normalized)) {
            throw new IllegalArgumentException("Admin email already exists; no existing account was changed");
        }
        Role admin = roles.findByCode("ADMIN").orElseThrow(() ->
                new IllegalStateException("ADMIN role is missing from schema seed"));
        UserAccount user = new UserAccount();
        user.setRole(admin);
        user.setFullName(fullName.trim());
        user.setEmail(email.trim());
        user.setNormalizedEmail(normalized);
        user.setPasswordHash(passwords.encode(password));
        user.setStatus("ACTIVE");
        user.setCustomerGroup("NEW");
        users.saveAndFlush(user);
    }
}
