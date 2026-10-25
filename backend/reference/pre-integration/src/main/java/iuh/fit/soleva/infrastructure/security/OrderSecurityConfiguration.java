package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Locale;

@Configuration
public class OrderSecurityConfiguration {
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    UserDetailsService databaseUserDetails(CheckoutDataRepository data) {
        return email -> {
            var row = data.one("""
                SELECT u.id,u.email,u.password_hash,u.status,u.security_version,r.code role_code
                FROM users u JOIN roles r ON r.id=u.role_id WHERE u.normalized_email=?
                """, email.trim().toLowerCase(Locale.ROOT));
            if (row == null || !"ACTIVE".equals(row.get("status")) || row.get("password_hash") == null)
                throw new UsernameNotFoundException("Thông tin đăng nhập không hợp lệ.");
            return new DatabasePrincipal(((Number)row.get("id")).longValue(),
                    (String)row.get("email"), (String)row.get("password_hash"),
                    (String)row.get("role_code"), ((Number)row.get("security_version")).longValue());
        };
    }

    @Bean
    SecurityFilterChain orderSecurity(HttpSecurity http, CheckoutDataRepository data) throws Exception {
        http.csrf(csrf -> csrf.csrfTokenRepository(new HttpSessionCsrfTokenRepository()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/csrf", "/api/v1/auth/login", "/actuator/health").permitAll()
                .requestMatchers("/api/v1/cart", "/api/v1/checkout/variants/**").permitAll()
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/**").authenticated()
                .anyRequest().denyAll())
            .formLogin(login -> login.loginProcessingUrl("/api/v1/auth/login").usernameParameter("email")
                .successHandler((request,response,auth) -> {
                    response.setContentType("application/json");
                    response.getWriter().write("{\"authenticated\":true}");
                })
                .failureHandler((request,response,error) -> error(response,401,"Email hoặc mật khẩu không hợp lệ.")))
            .logout(logout -> logout.logoutUrl("/api/v1/auth/logout")
                .logoutSuccessHandler((request,response,auth) -> response.setStatus(204)))
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((request,response,error) -> error(response,401,"Bạn cần đăng nhập."))
                .accessDeniedHandler((request,response,error) -> error(response,403,"Không đủ quyền hoặc CSRF token không hợp lệ.")))
            .addFilterBefore(new OncePerRequestFilter() {
                @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                        throws ServletException, IOException {
                    var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                    if (auth != null && auth.getPrincipal() instanceof DatabasePrincipal principal) {
                        var user = data.one("SELECT u.status,u.security_version,r.code role_code FROM users u JOIN roles r ON r.id=u.role_id WHERE u.id=?", principal.userId());
                        if (user == null || !"ACTIVE".equals(user.get("status"))
                                || ((Number)user.get("security_version")).longValue() != principal.securityVersion()
                                || !principal.role().equals(user.get("role_code"))) {
                            var session = request.getSession(false);
                            if (session != null) session.invalidate();
                            org.springframework.security.core.context.SecurityContextHolder.clearContext();
                            error(response,401,"Phiên đăng nhập đã bị thu hồi.");
                            return;
                        }
                    }
                    chain.doFilter(request,response);
                }
            }, AnonymousAuthenticationFilter.class);
        return http.build();
    }

    private static void error(HttpServletResponse response, int status, String detail) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json;charset=UTF-8");
        response.getWriter().write("{\"status\":" + status + ",\"detail\":\"" + detail + "\"}");
    }
}
