package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.core.entity.UserAccount;
import org.springframework.security.core.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.io.Serial;
import java.util.*;

public final class AccountPrincipal implements UserDetails {
    @Serial private static final long serialVersionUID=1L;
    private final long id;
    private final String email;
    private final String passwordHash;
    private final String role;
    private final boolean active;
    public AccountPrincipal(UserAccount u) { id=u.id; email=u.normalizedEmail; passwordHash=u.passwordHash; role=u.role; active=u.active; }
    public long id() { return id; }
    @Override public String getUsername() { return email; }
    @Override public String getPassword() { return passwordHash; }
    @Override public boolean isEnabled() { return active; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() { return List.of(new SimpleGrantedAuthority("ROLE_"+role)); }
}
