package iuh.fit.soleva.infrastructure.config;

import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.repository.UserAccountRepository;
import iuh.fit.soleva.core.service.AccountService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Explicit bootstrap credentials are required; no committed admin password. */
@Component
public class AdminBootstrap implements CommandLineRunner {
    private final UserAccountRepository users;
    private final PasswordEncoder passwords;
    private final String email;
    private final String password;
    public AdminBootstrap(UserAccountRepository users,PasswordEncoder passwords,
            @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,@Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String password) {
        this.users=users; this.passwords=passwords; this.email=email; this.password=password;
    }
    @Override @Transactional
    public void run(String... args) {
        if(email.isBlank() && password.isBlank()) return;
        if(!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || password.length()<12 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)
            throw new IllegalStateException("Supply valid BOOTSTRAP_ADMIN_EMAIL and password of 12+ characters (max 72 UTF-8 bytes)");
        String normalized=AccountService.normalizeEmail(email);
        if(users.findByNormalizedEmail(normalized).isPresent()) return;
        UserAccount user=new UserAccount(); user.fullName="SOLEVA Admin"; user.normalizedEmail=normalized;
        user.passwordHash=passwords.encode(password); user.role="ADMIN"; users.save(user);
    }
}
