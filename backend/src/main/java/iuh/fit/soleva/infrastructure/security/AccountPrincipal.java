package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.core.entity.UserAccount;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.Collection;
import java.util.List;

public record AccountPrincipal(
        Long id, String username, String password, String roleCode,
        String status, long securityVersion) implements UserDetails, UserIdPrincipal, iuh.fit.soleva.core.model.CatalogCustomerPrincipal {

    public static AccountPrincipal from(UserAccount user) {
        return new AccountPrincipal(user.getId(), user.getNormalizedEmail(),
                user.getPasswordHash(), user.getRole().getCode(),
                user.getStatus(), user.getSecurityVersion());
    }

    @Override public Long getUserId() { return id; }
    @Override public String getName() { return username; }

    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + roleCode));
    }

    @Override public String getPassword() { return password; }
    @Override public String getUsername() { return username; }
    @Override public boolean isEnabled() { return "ACTIVE".equals(status); }
    @Override public boolean isAccountNonLocked() { return "ACTIVE".equals(status); }
}
