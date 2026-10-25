package iuh.fit.soleva.infrastructure.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.*;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class SocialOAuthConfig {
    @Bean
    @ConditionalOnProperty(name = "app.oauth.enabled", havingValue = "true")
    ClientRegistrationRepository clientRegistrationRepository(
            @Value("${app.oauth.public-url:}") String publicUrl,
            @Value("${app.frontend-url:}") String frontendUrl,
            @Value("${app.oauth.google.client-id:}") String googleId,
            @Value("${app.oauth.google.client-secret:}") String googleSecret) {
        if (!isWebUrl(publicUrl) || !isWebUrl(frontendUrl)) {
            throw new IllegalArgumentException("OAUTH_PUBLIC_URL and APP_FRONTEND_URL must be http(s) URLs");
        }
        List<ClientRegistration> registrations = new ArrayList<>();
        if (!googleId.isBlank() || !googleSecret.isBlank()) {
            requirePair("Google", googleId, googleSecret);
            registrations.add(CommonOAuth2Provider.GOOGLE.getBuilder("google")
                    .clientId(googleId).clientSecret(googleSecret)
                    .scope("openid", "profile", "email")
                    .redirectUri(redirectUri(publicUrl)).build());
        }
        if (registrations.isEmpty()) {
            throw new IllegalArgumentException("Configure a Google client before OAUTH_ENABLED=true");
        }
        return new InMemoryClientRegistrationRepository(registrations);
    }

    private static void requirePair(String provider, String id, String secret) {
        if (id.isBlank() || secret.isBlank()) {
            throw new IllegalArgumentException(provider + " client ID and secret must be configured together");
        }
    }

    private static String redirectUri(String publicUrl) {
        return publicUrl.replaceAll("/+$", "") + "/login/oauth2/code/{registrationId}";
    }

    private static boolean isWebUrl(String value) {
        return value.matches("https?://[^/\\s]+/?(?:[^\\s]*)?");
    }
}
