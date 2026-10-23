package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.core.repository.UserRepository;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import java.util.Locale;

@Service
public class AccountUserDetailsService implements UserDetailsService {
    private final UserRepository users;

    public AccountUserDetailsService(UserRepository users) { this.users = users; }

    @Override public UserDetails loadUserByUsername(String username) {
        return users.findByNormalizedEmail(username.trim().toLowerCase(Locale.ROOT))
                .map(AccountPrincipal::from)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
    }
}
