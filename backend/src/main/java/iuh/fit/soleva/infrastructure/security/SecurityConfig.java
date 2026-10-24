package iuh.fit.soleva.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper mapper) throws Exception {
        http.cors(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/admin/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/products/*/reviews").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/categories", "/api/v1/categories/*",
                                "/api/v1/products", "/api/v1/products/*", "/api/v1/products/slug/*",
                                "/api/v1/products/*/variants", "/api/v1/variants/*", "/api/v1/catalog/attributes",
                                "/api/v1/products/*/detail", "/api/v1/products/slug/*/detail", "/api/v1/products/*/reviews",
                                "/api/v1/variants/*/quote", "/api/v1/media/*", "/api/v1/pages/*",
                                "/api/v1/auth/csrf", "/actuator/health").permitAll()
                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> {
                            response.setStatus(401);
                            response.setHeader("WWW-Authenticate", "Basic realm=\"SOLEVA\"");
                            response.setContentType("application/problem+json");
                            var problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Cần đăng nhập.");
                            problem.setProperty("code", "UNAUTHENTICATED");
                            mapper.writeValue(response.getOutputStream(), problem);
                        })
                        .accessDeniedHandler((request, response, exception) -> {
                            response.setStatus(403);
                            response.setContentType("application/problem+json");
                            var problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                                    "Không đủ quyền hoặc CSRF token không hợp lệ.");
                            problem.setProperty("code", "ACCESS_DENIED");
                            mapper.writeValue(response.getOutputStream(), problem);
                        }));
        // CSRF vẫn bật. Lấy token từ /api/v1/auth/csrf và giữ cookie Session.
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.allowed-origins:http://localhost:5173}") String origins) {
        var configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.stream(origins.split(",")).map(String::trim).toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-CSRF-TOKEN"));
        configuration.setAllowCredentials(true);

        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}
