package iuh.fit.soleva.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.repository.UserAccountRepository;
import iuh.fit.soleva.core.service.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;
import java.util.*;

@Configuration
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    @Bean UserDetailsService userDetailsService(UserAccountRepository users) {
        return email -> users.findByNormalizedEmail(AccountService.normalizeEmail(email)).map(AccountPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
    }
    @Bean CorsConfigurationSource corsConfiguration(@Value("${soleva.allowed-origin}") String origin) {
        CorsConfiguration config=new CorsConfiguration(); config.setAllowedOrigins(List.of(origin));
        config.setAllowCredentials(true); config.setAllowedMethods(List.of("GET","POST","PUT","PATCH","DELETE","OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type","X-CSRF-TOKEN","Idempotency-Key"));
        UrlBasedCorsConfigurationSource source=new UrlBasedCorsConfigurationSource(); source.registerCorsConfiguration("/**",config); return source;
    }
    @Bean SecurityFilterChain securityFilterChain(HttpSecurity http,ObjectMapper mapper,AccountService accounts,
            CartSessionService sessions,WishlistService wishlist) throws Exception {
        http.cors(c -> { }).csrf(c -> { })
            .requestCache(c -> c.disable())
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/v1/admin/**","/api/v1/dev/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/auth/csrf","/api/v1/auth/register","/api/v1/auth/login","/api/v1/health").permitAll()
                .requestMatchers("/api/v1/cart/**","/api/v1/wishlist/**","/api/v1/newsletter/**","/error").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/v1/contact-messages").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/v1/products/**").permitAll()
                .anyRequest().authenticated())
            .sessionManagement(s -> s.sessionFixation(f -> f.changeSessionId()))
            .formLogin(f -> f.loginProcessingUrl("/api/v1/auth/login").usernameParameter("email")
                .successHandler((request,response,auth) -> {
                    AccountPrincipal principal=(AccountPrincipal)auth.getPrincipal();
                    synchronized(org.springframework.web.util.WebUtils.getSessionMutex(request.getSession())) {
                        wishlist.merge(principal.id(),sessions.guestWishlist(request.getSession()));
                        sessions.clearGuestWishlist(request.getSession());
                    }
                    response.setContentType("application/json;charset=UTF-8");
                    mapper.writeValue(response.getOutputStream(),accounts.me(principal.id()));
                })
                .failureHandler((request,response,ex) -> {
                    response.setStatus(401); response.setContentType("application/json;charset=UTF-8");
                    mapper.writeValue(response.getOutputStream(),Map.of("code","INVALID_CREDENTIALS","message","Email hoặc mật khẩu không đúng"));
                }))
            .logout(l -> l.logoutUrl("/api/v1/auth/logout").invalidateHttpSession(true).deleteCookies("JSESSIONID")
                .logoutSuccessHandler((request,response,auth) -> response.setStatus(204)))
            .exceptionHandling(e -> e
                .authenticationEntryPoint((request,response,ex) -> {
                    response.setStatus(401); response.setContentType("application/json;charset=UTF-8");
                    mapper.writeValue(response.getOutputStream(),Map.of("code","AUTH_REQUIRED","message","Vui lòng đăng nhập"));
                })
                .accessDeniedHandler((request,response,ex) -> {
                    response.setStatus(403); response.setContentType("application/json;charset=UTF-8");
                    mapper.writeValue(response.getOutputStream(),Map.of("code","ACCESS_DENIED","message","Không đủ quyền hoặc CSRF token thiếu/sai; hãy lấy token mới"));
                }));
        return http.build();
    }
}
