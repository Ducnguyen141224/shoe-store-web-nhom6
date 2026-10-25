package iuh.fit.soleva.infrastructure.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import iuh.fit.soleva.core.model.CatalogCustomerPrincipal;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.core.authority.AuthorityUtils;

// Tài khoản thử catalog trong dev. Khi ghép nhóm, dùng tài khoản/Session của Văn Nam.
@Configuration
@Profile("dev")
public class DevAdminConfig {

    @Bean
    UserDetailsService devAdminUsers(@Value("${APP_DEV_ADMIN_PASSWORD}") String password,
            @Value("${APP_DEV_CUSTOMER_PASSWORD:}") String customerPassword,
            @Value("${APP_DEV_CUSTOMER_ID:1}") Long customerId) {
        if (password.isBlank()) {
            throw new IllegalArgumentException("APP_DEV_ADMIN_PASSWORD must not be blank");
        }
        String encoded = "{bcrypt}" + new BCryptPasswordEncoder().encode(password);
        if (customerId < 1) throw new IllegalArgumentException("APP_DEV_CUSTOMER_ID must be positive");
        String customerEncoded = customerPassword.isBlank() ? null : "{bcrypt}" + new BCryptPasswordEncoder().encode(customerPassword);
        // Trả principal gốc để giữ ID khách; không suy ID từ username do client cung cấp.
        return username -> {
            // Security có thể xóa credentials sau xác thực: tạo một principal mới mỗi lần.
            if ("admin".equals(username)) return User.withUsername("admin").password(encoded).roles("ADMIN").build();
            if ("customer".equals(username) && customerEncoded != null) return new DevCustomer(customerId, customerEncoded);
            throw new UsernameNotFoundException("User not found");
        };
    }

    private static class DevCustomer extends User implements CatalogCustomerPrincipal {
        private final Long userId;
        DevCustomer(Long userId, String password) {
            super("customer", password, AuthorityUtils.createAuthorityList("ROLE_CUSTOMER"));
            this.userId = userId;
        }
        @Override public Long getUserId() { return userId; }
    }
}
