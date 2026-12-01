package iuh.fit.soleva.infrastructure.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.*;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.cors.*;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import java.util.Arrays;

@Configuration
public class SecurityConfig {
    @Bean FilterRegistrationBean<AccountSessionFilter> accountSessionFilterRegistration(
            AccountSessionFilter filter) {
        FilterRegistrationBean<AccountSessionFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean HttpSessionCsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean HttpSessionSecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean DaoAuthenticationProvider authenticationProvider(UserDetailsService users,
                                                            PasswordEncoder passwords) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(passwords);
        return provider;
    }

    @Bean AuthenticationManager authenticationManager(DaoAuthenticationProvider provider) {
        return new ProviderManager(provider);
    }

    @Bean CorsConfigurationSource corsConfigurationSource(
            @Value("${app.allowed-origins:}") String allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        if (!allowedOrigins.isBlank()) {
            config.setAllowedOrigins(Arrays.stream(allowedOrigins.split(","))
                    .map(String::trim).filter(value -> !value.isEmpty()).toList());
        }
        config.setAllowedMethods(java.util.List.of("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(java.util.List.of("Content-Type", "X-CSRF-TOKEN", "Idempotency-Key"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain filterChain(HttpSecurity http,
                                         HttpSessionCsrfTokenRepository csrf,
                                         HttpSessionSecurityContextRepository context,
                                         DaoAuthenticationProvider provider,
                                         AccountSessionFilter sessions,
                                         SecurityErrorWriter errors,
                                         ObjectProvider<ClientRegistrationRepository> socialRegistrations,
                                         ObjectProvider<SocialOAuthHandler> socialHandlers) throws Exception {
        http.cors(cors -> { })
                .csrf(config -> config.csrfTokenRepository(csrf)
                        .ignoringRequestMatchers("/api/v1/webhooks/bankhook"))
                .securityContext(config -> config.securityContextRepository(context))
                .authenticationProvider(provider)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/v1/webhooks/bankhook").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/auth/csrf", "/api/v1/auth/social-providers",
                                "/api/v1/categories/**",
                                "/api/v1/catalog/**", "/api/v1/products/**", "/api/v1/variants/**",
                                "/api/v1/store/**", "/api/v1/catalog-attributes/**", "/api/v1/media/**",
                                "/api/v1/checkout/variants/**", "/api/v1/checkout/csrf").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers("/actuator/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/register", "/api/v1/auth/register/verify",
                                "/api/v1/auth/register/resend", "/api/v1/auth/login",
                                "/api/v1/auth/forgot-password", "/api/v1/auth/reset-password").permitAll()
                        .requestMatchers("/api/v1/cart", "/api/v1/cart/**", "/api/v1/wishlist/**").permitAll()
                        .requestMatchers(HttpMethod.GET,"/api/v1/payments/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/reports/export/orders/*/pdf").hasAnyRole("ADMIN", "STAFF")
                        .requestMatchers("/api/v1/payments/**", "/api/v1/inventory/**", "/api/v1/reports/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/admin/orders", "/api/v1/admin/orders/**",
                                "/api/v1/admin/exchanges", "/api/v1/admin/exchanges/**",
                                "/api/v1/admin/after-sales", "/api/v1/admin/after-sales/**").hasAnyRole("ADMIN", "STAFF")
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/me/refunds/**", "/api/v1/me/exchanges", "/api/v1/me/exchanges/**",
                                "/api/v1/me/order-items/*/exchange-options", "/api/v1/me/after-sales", "/api/v1/me/after-sales/**",
                                "/api/v1/me/orders/*/after-sales-options", "/api/v1/me/orders/*/cancel",
                                "/api/v1/me/orders/*/shipping-info",
                                "/api/v1/me/orders/*/refresh-qr", "/api/v1/me/orders/*/switch-to-cod",
                                "/api/v1/me/orders/*/payment-claim").hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/assistant/**").hasAnyRole("CUSTOMER", "ADMIN")
                        .requestMatchers("/api/v1/interactions").hasAnyRole("CUSTOMER", "ADMIN")
                        .requestMatchers("/api/v1/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(config -> config
                        .authenticationEntryPoint((request, response, error) ->
                                errors.write(response, 401, "UNAUTHORIZED", "Vui lòng đăng nhập."))
                        .accessDeniedHandler((request, response, error) ->
                                errors.write(response, 403, "FORBIDDEN", "Bạn không có quyền thực hiện thao tác này.")))
                .logout(config -> config.disable())
                .addFilterAfter(sessions, SecurityContextHolderFilter.class);
        if (socialRegistrations.getIfAvailable() != null) {
            SocialOAuthHandler socialHandler = socialHandlers.getObject();
            http.oauth2Login(config -> config
                    .successHandler(socialHandler)
                    .failureHandler(socialHandler));
        }
        return http.build();
    }
}
