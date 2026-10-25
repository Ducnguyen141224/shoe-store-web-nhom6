package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.core.repository.UserRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

@Component
public class AccountSessionFilter extends OncePerRequestFilter {
    private final UserRepository users;
    private final SecurityErrorWriter errors;

    public AccountSessionFilter(UserRepository users, SecurityErrorWriter errors) {
        this.users = users;
        this.errors = errors;
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                                FilterChain chain) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AccountPrincipal principal) {
            boolean valid = users.findById(principal.id()).map(user ->
                    "ACTIVE".equals(user.getStatus()) &&
                    user.getSecurityVersion() == principal.securityVersion()).orElse(false);
            if (!valid) {
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) session.invalidate();
                errors.write(response, 401, "SESSION_REVOKED", "Phiên đăng nhập không còn hiệu lực.");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
